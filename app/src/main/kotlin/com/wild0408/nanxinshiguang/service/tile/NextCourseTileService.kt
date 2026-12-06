package com.wild0408.nanxinshiguang.service.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.widget.WidgetRepository
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 下拉控制中心磁贴：实时展示下一节课程（或当前正在上的课程）时间与教室，
 * 点击直接跳转至今日课表。兼容 HyperOS / ColorOS / OriginOS / HarmonyOS / AOSP。
 */
class NextCourseTileService : TileService(), KoinComponent {

    private val widgetRepository: WidgetRepository by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                REQUEST_CODE_OPEN_TODAY,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        serviceScope.launch {
            val today = LocalDate.now()
            val nowTime = LocalTime.now()
            val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val courses = runCatching {
                widgetRepository.getWidgetCoursesByDateRange(todayStr, todayStr).first()
                    .filter { !it.isSkipped && it.startTime.isNotBlank() && it.endTime.isNotBlank() }
                    .sortedBy { it.startTime }
            }.getOrDefault(emptyList())

            val activeOrNext = courses.firstOrNull { course ->
                val end = runCatching { LocalTime.parse(course.endTime) }.getOrNull() ?: return@firstOrNull false
                end.isAfter(nowTime)
            }

            if (activeOrNext != null) {
                val start = runCatching { LocalTime.parse(activeOrNext.startTime) }.getOrNull()
                val inClass = start != null && !nowTime.isBefore(start)
                tile.state = Tile.STATE_ACTIVE
                tile.label = activeOrNext.name
                val pos = activeOrNext.position.ifBlank { "查看教室" }
                val sub = if (inClass) {
                    "上课中 · $pos"
                } else {
                    "${activeOrNext.startTime} · $pos"
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = sub
                }
            } else {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "今日课程"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (courses.isEmpty()) "今日无课" else "今日已结课"
                }
            }
            tile.updateTile()
        }
    }

    private companion object {
        const val REQUEST_CODE_OPEN_TODAY = 62001
    }
}

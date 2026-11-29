package com.wild0408.nanxinshiguang

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.wild0408.nanxinshiguang.data.portal.DailyScheduleAutoSync
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.tool.AppStartupPreloader
import com.wild0408.nanxinshiguang.tool.WallpaperPreloader
import com.wild0408.nanxinshiguang.ui.NanxinApp
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {

    private val targetDestinationFlow = MutableStateFlow<Destination?>(null)
    private val dailyScheduleAutoSync: DailyScheduleAutoSync by inject()
    private val appStartupPreloader: AppStartupPreloader by inject()
    private val wallpaperPreloader: WallpaperPreloader by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        appStartupPreloader.startPreload()
        targetDestinationFlow.value = parseDestination(intent)

        setContent {
            NanxinApp(
                targetDestinationFlow = targetDestinationFlow
            )
        }

        // 最多短暂等待 350ms（通常 60-110ms 即就绪）让首屏课表与壁纸预热完成再放行首帧，实现秒开
        val contentView: View = findViewById(android.R.id.content)
        val deadlineMs = SystemClock.uptimeMillis() + 350L
        contentView.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val ready = (appStartupPreloader.isReady && wallpaperPreloader.state.value.initialCheckDone) ||
                        SystemClock.uptimeMillis() >= deadlineMs
                    if (ready) {
                        contentView.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    return ready
                }
            },
        )
    }

    override fun onStart() {
        super.onStart()
        dailyScheduleAutoSync.triggerIfDue()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDestination(intent)?.let { dest ->
            targetDestinationFlow.value = dest
        }
    }

    private fun parseDestination(intent: Intent?): Destination? {
        val safeIntent = intent ?: return null
        val extra = safeIntent.getStringExtra("extra_destination")
            ?: safeIntent.getStringExtra(ElectricityWidgetRenderer.EXTRA_DESTINATION)
            ?: return null
        return when (extra) {
            ElectricityWidgetRenderer.DESTINATION_ELECTRICITY -> Destination.ElectricityCenter
            BulletinNotificationScheduler.DESTINATION_BULLETIN -> Destination.Bulletin(initialSubscribedTab = true)
            BulletinNotificationScheduler.DESTINATION_BULLETIN_DETAIL -> {
                val url = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_URL)
                    ?: return Destination.Bulletin(true)
                val title = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_TITLE).orEmpty()
                val id = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_ID)
                    ?: url.hashCode().toString()
                Destination.BulletinDetail(
                    id = id,
                    title = title,
                    url = url,
                    publisher = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_PUBLISHER).orEmpty(),
                    publishDate = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_DATE).orEmpty(),
                    categoryLabel = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_CATEGORY).orEmpty(),
                )
            }
            else -> null
        }
    }
}

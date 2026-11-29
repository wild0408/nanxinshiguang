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
        val extra = intent?.getStringExtra("extra_destination")
            ?: intent?.getStringExtra(ElectricityWidgetRenderer.EXTRA_DESTINATION)
            ?: return null
        return when (extra) {
            ElectricityWidgetRenderer.DESTINATION_ELECTRICITY -> Destination.ElectricityCenter
            else -> null
        }
    }
}

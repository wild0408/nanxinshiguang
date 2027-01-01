package com.wild0408.nanxinshiguang

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.wild0408.nanxinshiguang.core.host.AndroidDeepLinkParser
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.NanxinApp
import com.wild0408.nanxinshiguang.core.platform.AppLocaleManager
import com.wild0408.nanxinshiguang.core.sync.RealtimeServiceRefreshCoordinator
import com.wild0408.nanxinshiguang.core.ui.platform.AndroidDocuments
import com.wild0408.nanxinshiguang.core.ui.platform.AndroidPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyScheduleAutoSync
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateCoordinator
import com.wild0408.nanxinshiguang.service.CourseAlarmReceiver
import com.wild0408.nanxinshiguang.widget.WidgetMidnightRefreshReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Android KMP 宿主唯一 Activity：
 * 注入 [AndroidPlatformUiHost] 并将全部 UI 渲染委托给共享 Compose 入口 [NanxinApp]。
 */
class MainActivity : ComponentActivity() {

    private val vpnRuntime: com.wild0408.nanxinshiguang.core.network.CampusVpnRuntimeBridge by inject()
    private val documents = AndroidDocuments(this)
    private val targetDestinationFlow = MutableStateFlow<Destination?>(null)
    private val dailyScheduleAutoSync: DailyScheduleAutoSync by inject()
    private val updateCoordinator: UpdateCoordinator by inject()
    private val realtimeServiceRefreshCoordinator: RealtimeServiceRefreshCoordinator by inject()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        targetDestinationFlow.value = AndroidDeepLinkParser.parse(this, intent)

        setContent {
            val platformHost = remember(this) { AndroidPlatformUiHost(applicationContext, documents) }
            CompositionLocalProvider(LocalPlatformUiHost provides platformHost) {
                NanxinApp(targetDestinationFlow = targetDestinationFlow)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vpnRuntime.setForeground(true)
        dailyScheduleAutoSync.triggerIfDue()
        lifecycleScope.launch(Dispatchers.IO) {
            realtimeServiceRefreshCoordinator.refreshOnAppStart()
        }
        updateCoordinator.triggerAutoCheckIfDue(BuildConfig.VERSION_NAME)
        CourseAlarmReceiver.reconcileActiveLiveNotification(this)
        WidgetMidnightRefreshReceiver.scheduleNextMidnight(this)
    }

    override fun onStop() {
        vpnRuntime.setForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AndroidDeepLinkParser.parse(this, intent)?.let { dest ->
            targetDestinationFlow.value = dest
        }
    }
}

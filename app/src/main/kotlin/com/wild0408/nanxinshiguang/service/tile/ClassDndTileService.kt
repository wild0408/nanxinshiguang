package com.wild0408.nanxinshiguang.service.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.feature.settings.data.AutoControlMode
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.service.DndSchedulerWorker
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * 下拉控制中心磁贴：一键切换「上课自动静音/勿扰」开关。
 * 若尚未授予勿扰权限，点击后直接拉起系统勿扰授权页。
 */
class ClassDndTileService : TileService(), KoinComponent {

    private val appSettingsRepository: AppSettingsRepository by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        serviceScope.launch {
            val current = runCatching { appSettingsRepository.getAppSettingsOnce() }.getOrNull() ?: return@launch
            val nextEnabled = !current.autoModeEnabled
            if (nextEnabled && !NotificationDeliveryGuard.hasDndPolicyAccess(this@ClassDndTileService)) {
                openNotificationSettings()
                return@launch
            }
            appSettingsRepository.insertOrUpdateAppSettings(current.copy(autoModeEnabled = nextEnabled))
            DndSchedulerWorker.enqueueWork(applicationContext)
            updateTileUi(enabled = nextEnabled, mode = current.autoControlMode)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun refreshTile() {
        serviceScope.launch {
            val current = runCatching { appSettingsRepository.getAppSettingsOnce() }.getOrNull() ?: return@launch
            val granted = NotificationDeliveryGuard.hasDndPolicyAccess(this@ClassDndTileService)
            updateTileUi(
                enabled = current.autoModeEnabled && granted,
                mode = current.autoControlMode,
                needsPermission = !granted,
            )
        }
    }

    private fun updateTileUi(
        enabled: Boolean,
        mode: AutoControlMode,
        needsPermission: Boolean = false,
    ) {
        val tile = qsTile ?: return
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (mode == AutoControlMode.DND) "上课勿扰" else "上课静音"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                needsPermission -> "需勿扰权限"
                enabled -> "已开启"
                else -> "已关闭"
            }
        }
        tile.updateTile()
    }

    private fun openNotificationSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", DESTINATION_NOTIFICATION_SETTINGS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                REQUEST_CODE_OPEN_NOTIF,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        const val DESTINATION_NOTIFICATION_SETTINGS = "notification_settings"
        private const val REQUEST_CODE_OPEN_NOTIF = 62002
    }
}

package com.wild0408.nanxinshiguang.service.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * 下拉控制中心磁贴：一键直达 7MA 扫码开锁（骑行中则高亮显示当前车辆状态并直达控车页）。
 */
class SevenMaScanTileService : TileService(), KoinComponent {

    private val sevenMaRepository: SevenMaRepository by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        serviceScope.launch {
            runCatching { sevenMaRepository.ensureLoaded() }
            val authority = sevenMaRepository.overviewState.value.authority
            val isRiding = authority?.isRiding == true
            val carNo = authority?.order?.carNumber.orEmpty()
            tile.state = if (isRiding) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = getString(R.string.tile_sevenma_scan_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isRiding && carNo.isNotBlank()) {
                    getString(R.string.tile_sevenma_riding_subtitle, carNo)
                } else {
                    getString(R.string.tile_sevenma_scan_subtitle)
                }
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val isRiding = sevenMaRepository.overviewState.value.authority?.isRiding == true
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(
                "extra_destination",
                if (isRiding) DESTINATION_SEVENMA else DESTINATION_SEVENMA_SCAN,
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                REQUEST_CODE_SEVENMA_TILE,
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

    companion object {
        const val DESTINATION_SEVENMA = "sevenma"
        const val DESTINATION_SEVENMA_SCAN = "sevenma_scan"
        private const val REQUEST_CODE_SEVENMA_TILE = 62011
    }
}

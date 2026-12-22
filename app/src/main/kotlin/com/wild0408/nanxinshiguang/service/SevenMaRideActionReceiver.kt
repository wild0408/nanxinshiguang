package com.wild0408.nanxinshiguang.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.feature.sevenma.ui.resolveGcj02Location
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * 7MA 骑行实况通知栏快捷按钮接收器（临时锁车/开锁、鸣笛寻车）。
 */
class SevenMaRideActionReceiver : BroadcastReceiver(), KoinComponent {

    private val sevenMaRepository: SevenMaRepository by inject()

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != ACTION_TEMP_LOCK && action != ACTION_RING_CAR) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                sevenMaRepository.ensureLoaded()
                val message = when (action) {
                    ACTION_TEMP_LOCK -> {
                        val isTempLocked = intent.getBooleanExtra(EXTRA_IS_TEMP_LOCKED, false)
                        val (lng, lat) = resolveGcj02Location(ctx)
                        sevenMaRepository.startRealtime()
                        when (val res = sevenMaRepository.tempLock(lng, lat, isTempLocked)) {
                            is SevenMaResult.Success -> {
                                sevenMaRepository.refreshCyclingOrder()
                                res.data.ifBlank { if (isTempLocked) "已发送开锁指令" else "已发送临时锁车指令" }
                            }
                            is SevenMaResult.Error -> res.message
                            is SevenMaResult.SessionKicked -> res.message
                        }
                    }

                    ACTION_RING_CAR -> {
                        val carNumber = intent.getStringExtra(EXTRA_CAR_NUMBER).orEmpty()
                        if (carNumber.isBlank()) {
                            "未找到当前车号"
                        } else {
                            when (val res = sevenMaRepository.ringCarVoice(carNumber)) {
                                is SevenMaResult.Success -> res.data.ifBlank { "已触发寻车鸣笛" }
                                is SevenMaResult.Error -> res.message
                                is SevenMaResult.SessionKicked -> res.message
                            }
                        }
                    }

                    else -> null
                }
                if (!message.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                AppLog.w(TAG, "7MA 通知栏快捷控车失败: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SevenMaRideAction"
        const val ACTION_TEMP_LOCK = "com.wild0408.nanxinshiguang.ACTION_SEVENMA_TEMP_LOCK"
        const val ACTION_RING_CAR = "com.wild0408.nanxinshiguang.ACTION_SEVENMA_RING_CAR"
        const val EXTRA_IS_TEMP_LOCKED = "extra_is_temp_locked"
        const val EXTRA_CAR_NUMBER = "extra_car_number"
    }
}

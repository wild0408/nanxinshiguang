package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.core.content.ContextCompat
import com.alipay.sdk.app.PayTask
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSigner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ALIPAY_LOG_TAG = "SevenMaAlipay"

sealed interface SevenMaAlipayOutcome {
    val shouldRefreshOverview: Boolean

    data object Success : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = true
    }

    data object PendingConfirmation : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = true
    }

    data object Cancelled : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }

    data object ExternalLaunched : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }

    data class Failed(
        val resultStatus: String = "",
        val memo: String = "",
    ) : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }
}

internal fun classifyAlipayPayV2Result(resultStatus: String?, memo: String?): SevenMaAlipayOutcome {
    val code = resultStatus.orEmpty().trim()
    val cleanMemo = memo.orEmpty().trim()
    return when (code) {
        "9000" -> SevenMaAlipayOutcome.Success
        "8000", "6004" -> SevenMaAlipayOutcome.PendingConfirmation
        "6001" -> SevenMaAlipayOutcome.Cancelled
        else -> SevenMaAlipayOutcome.Failed(resultStatus = code, memo = cleanMemo)
    }
}

internal fun isDirectAlipayRedirectUri(orderInfo: String): Boolean {
    val trimmed = orderInfo.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("alipays://", ignoreCase = true)
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * 使用支付宝官方 Android SDK（[PayTask.payV2]）发起 7MA App 支付；
 * 若服务端下发的是直跳 URL（`https://` / `alipays://`），则直接通过系统 Intent 打开。
 */
suspend fun launchAlipayOrder(context: Context, orderInfo: String): SevenMaAlipayOutcome {
    val trimmed = orderInfo.trim()
    if (trimmed.isEmpty()) {
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed()
    }

    if (isDirectAlipayRedirectUri(trimmed)) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            SevenMaAlipayOutcome.ExternalLaunched
        } catch (_: ActivityNotFoundException) {
            ToastManager.show(context.getString(R.string.sevenma_alipay_not_installed))
            SevenMaAlipayOutcome.Failed(resultStatus = "NOT_INSTALLED")
        } catch (_: Exception) {
            ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
            SevenMaAlipayOutcome.Failed()
        }
    }

    val activity = context.findHostActivity()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
        AppLog.w(ALIPAY_LOG_TAG, "Host Activity unavailable for PayTask")
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed(resultStatus = "NO_ACTIVITY")
    }

    val payResult = runCatching {
        withContext(Dispatchers.IO) {
            PayTask(activity).payV2(trimmed, true)
        }
    }.getOrElse { err ->
        AppLog.w(ALIPAY_LOG_TAG, "PayTask.payV2 threw: ${err.javaClass.simpleName}", err)
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed(memo = err.message.orEmpty())
    }

    val resultStatus = payResult["resultStatus"].orEmpty().trim()
    val memo = payResult["memo"].orEmpty().trim()
    AppLog.d(ALIPAY_LOG_TAG, "PayTask resultStatus=$resultStatus memo=$memo")

    return when (val outcome = classifyAlipayPayV2Result(resultStatus, memo)) {
        SevenMaAlipayOutcome.Success -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_success))
            outcome
        }
        SevenMaAlipayOutcome.PendingConfirmation -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_pending))
            outcome
        }
        SevenMaAlipayOutcome.Cancelled -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_cancelled))
            outcome
        }
        SevenMaAlipayOutcome.ExternalLaunched -> outcome
        is SevenMaAlipayOutcome.Failed -> {
            val message = when {
                outcome.memo.isNotBlank() -> outcome.memo
                outcome.resultStatus.isNotBlank() -> context.getString(
                    R.string.sevenma_alipay_failed_with_code,
                    outcome.resultStatus,
                )
                else -> context.getString(R.string.sevenma_alipay_launch_failed)
            }
            ToastManager.show(message)
            outcome
        }
    }
}

fun hasLocationPermission(context: Context): Boolean {
    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fineGranted || coarseGranted
}

/**
 * 主动请求一次实时定位并转换为 GCJ-02（并发监听 GPS + 网络定位取最快有效点）；
 * 超时或不可用时回退到 [resolveGcj02Location]。
 */
@SuppressLint("MissingPermission")
suspend fun resolveFreshGcj02Location(context: Context): Pair<Double, Double> {
    if (!hasLocationPermission(context)) {
        return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm != null) {
        val providers = buildList {
            if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        if (providers.isNotEmpty()) {
            val fresh = withTimeoutOrNull(2_500L) {
                coroutineScope {
                    val winner = CompletableDeferred<Location?>()
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if ((location.latitude != 0.0 || location.longitude != 0.0) && !winner.isCompleted) {
                                winner.complete(location)
                            }
                        }
                    }
                    try {
                        providers.forEach { provider ->
                            runCatching {
                                lm.requestLocationUpdates(
                                    provider,
                                    0L,
                                    0f,
                                    listener,
                                    Looper.getMainLooper(),
                                )
                            }
                        }
                        winner.await()
                    } finally {
                        runCatching { lm.removeUpdates(listener) }
                    }
                }
            }
            if (fresh != null) {
                return locationToGcj02(fresh)
            }
        }
    }
    return resolveGcj02Location(context)
}

@SuppressLint("MissingPermission")
fun resolveGcj02Location(context: Context): Pair<Double, Double> {
    if (!hasLocationPermission(context)) {
        return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var best: Location? = null
    for (provider in providers) {
        val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (loc.latitude == 0.0 && loc.longitude == 0.0) continue
        if (best == null || loc.elapsedRealtimeNanos > best.elapsedRealtimeNanos) {
            best = loc
        }
    }
    val target = best ?: return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    return locationToGcj02(target)
}

internal fun locationToGcj02(location: Location): Pair<Double, Double> =
    SevenMaSigner.wgs84ToGcj02(location.longitude, location.latitude)

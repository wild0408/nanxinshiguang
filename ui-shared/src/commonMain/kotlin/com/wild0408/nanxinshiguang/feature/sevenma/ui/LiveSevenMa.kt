package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaPoint
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal val LocalSevenMaReadOnly = staticCompositionLocalOf { false }

private fun SevenMaResult<*>.errorText() = when (this) {
    is SevenMaResult.Error -> message
    is SevenMaResult.SessionKicked -> message
    is SevenMaResult.Success -> null
}

@Composable
fun LiveSevenMa(
    runtime: MultiplatformRuntime,
    onBack: () -> Unit,
    autoOpenScan: Boolean = false,
) {
    val session = runtime.sevenSession
    val host = LocalPlatformUiHost.current
    val scope = rememberCoroutineScope()
    val auth by session.auth.collectAsState()
    val overview by session.overview.collectAsState()
    var ui by remember(session) { mutableStateOf(SevenMaUiState()) }
    var nearbyJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(session) { session.load() }
    LaunchedEffect(auth) {
        if (auth is SevenMaAuthState.LoggedIn) {
            session.refresh()
        } else {
            nearbyJob?.cancel()
            ui = SevenMaUiState()
        }
    }
    LaunchedEffect(ui.smsCountdownSec) {
        if (ui.smsCountdownSec > 0) {
            delay(1000)
            ui = ui.copy(smsCountdownSec = (ui.smsCountdownSec - 1).coerceAtLeast(0))
        }
    }

    fun sms(phone: String, points: List<SevenMaCaptchaPoint>? = null, duration: Long = 0L) {
        if (ui.isSendingSms || ui.isLoggingIn || ui.smsCountdownSec > 0) return
        if (phone.length != 11 || !phone.startsWith("1")) {
            ui = ui.copy(loginError = "请输入 11 位手机号")
            return
        }
        ui = ui.copy(isSendingSms = true, loginError = null)
        scope.launch {
            val challenge = if (points == null) {
                val result = session.captcha()
                if (result !is SevenMaResult.Success || !result.data.skipCaptcha) {
                    ui = ui.copy(
                        captchaChallenge = (result as? SevenMaResult.Success)?.data,
                        loginError = result.errorText(),
                        isSendingSms = false,
                    )
                    return@launch
                }
                result.data
            } else ui.captchaChallenge
            if (challenge == null) {
                ui = ui.copy(isSendingSms = false, loginError = "请重新获取验证码")
                return@launch
            }
            val sent = session.sendSms(phone, challenge, points.orEmpty(), duration)
            ui = ui.copy(
                isSendingSms = false, loginError = sent.errorText(),
                captchaChallenge = if (sent is SevenMaResult.Success) null else ui.captchaChallenge,
                smsCountdownSec = if (sent is SevenMaResult.Success) 60 else 0,
            )
            if (sent is SevenMaResult.Success) ToastManager.show(sent.data.ifBlank { "短信验证码已发送" })
        }
    }

    fun login(phone: String, code: String, done: () -> Unit) {
        if (ui.isSendingSms || ui.isLoggingIn) return
        if (phone.length != 11 || !phone.startsWith("1") || code.length < 4) {
            ui = ui.copy(loginError = "请填写有效手机号和短信验证码")
            return
        }
        ui = ui.copy(isLoggingIn = true, loginError = null)
        scope.launch {
            val result = session.login(phone, code)
            if (result is SevenMaResult.Success) {
                ui = SevenMaUiState()
                done()
            } else ui = ui.copy(isLoggingIn = false, loginError = result.errorText())
        }
    }

    fun nearby(lng: Double, lat: Double) {
        nearbyJob?.cancel()
        ui = ui.copy(
            showSurroundingSheet = true, isLoadingSurrounding = true,
            surroundingOriginLng = lng, surroundingOriginLat = lat, surroundingCars = emptyList(),
        )
        nearbyJob = scope.launch {
            val result = session.nearby(lng, lat)
            ui = ui.copy(
                isLoadingSurrounding = false,
                surroundingCars = (result as? SevenMaResult.Success)?.data.orEmpty(),
            )
            result.errorText()?.let { ToastManager.show(it) }
        }
    }

    val tiles = remember { linkedMapOf<String, ImageBitmap>() }
    val loading = remember { mutableSetOf<String>() }
    val permits = remember { Semaphore(6) }
    var revision by remember { mutableIntStateOf(0) }
    fun requestTiles(coords: List<TileCoord>) {
        for (coord in coords) {
            val key = coord.cacheKey
            if (key in tiles || !loading.add(key)) continue
            scope.launch {
                try {
                    val bytes = permits.withPermit { runtime.campusMapClient.fetchTileBytes(coord) }
                    val image = bytes?.let(::decodeImageBitmap) ?: return@launch
                    if (tiles.size >= 192) tiles.remove(tiles.keys.first())
                    tiles[key] = image
                    revision++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 地图瓦片不可用时保留车辆列表。
                } finally {
                    loading.remove(key)
                }
            }
        }
    }

    fun refresh() {
        if (!overview.isLoading) scope.launch { session.refresh(force = true) }
    }

    fun lookupCar(input: String, scan: Boolean) {
        if (!ui.isLookingUpCar) {
            nearbyJob?.cancel()
            ui = ui.copy(isLookingUpCar = true, showSurroundingSheet = false, isLoadingSurrounding = false)
            scope.launch {
                val result = session.detail(input)
                ui = ui.copy(
                    isLookingUpCar = false, lookedUpCarIsScan = scan,
                    lookedUpCar = (result as? SevenMaResult.Success)?.data,
                )
                result.errorText()?.let { ToastManager.show(it) }
            }
        }
    }

    fun scanQr() {
        val started = host.scanQrCode { raw ->
            if (raw.isNullOrBlank()) {
                ToastManager.show("扫码已取消或相机不可用")
            } else {
                lookupCar(raw.trim(), scan = true)
            }
        }
        if (!started) ToastManager.show("无法启动相机扫码")
    }

    LaunchedEffect(autoOpenScan, session) {
        if (autoOpenScan) {
            delay(300L)
            scanQr()
        }
    }

    CompositionLocalProvider(LocalSevenMaReadOnly provides true) {
        SevenMaContent(
            authState = auth,
            overviewState = overview,
            uiState = ui,
            mapTileRevision = revision,
            peekTileImage = { tiles[it.cacheKey] },
            actions = SevenMaActions(
                onBack = onBack,
                onRefreshOverview = ::refresh,
                onRefreshRideStatus = ::refresh,
                onVerify = {
                    val url = session.verificationUrl()
                    if (url != null) host.openUrl(url) else ToastManager.show("缺少验证链接，请重新刷新")
                },
                onVerificationRefresh = ::refresh,
                onSelectOrderType = { type -> scope.launch { session.selectOrderType(type) } },
                onLoadMoreOrders = { scope.launch { session.moreOrders() } },
                onUpdatePhoneInput = {
                    if (!ui.isSendingSms && !ui.isLoggingIn) ui = ui.copy(
                        phoneInput = it.filter(Char::isDigit).take(11), loginError = null,
                        smsCodeInput = "", captchaChallenge = null,
                    )
                },
                onUpdateSmsCodeInput = {
                    if (!ui.isLoggingIn) ui = ui.copy(smsCodeInput = it.filter(Char::isDigit).take(8), loginError = null)
                },
                onRequestCaptchaAndSendSms = { sms(it) },
                onSubmitCaptchaPoints = ::sms,
                onLoginWithSms = ::login,
                onLogout = { scope.launch { session.logout() } },
                onOpenNearby = { nearby(NUIST_CENTER_GCJ_LNG, NUIST_CENTER_GCJ_LAT) },
                onSearchSurroundingArea = ::nearby,
                onRefreshSurroundingCars = { nearby(ui.surroundingOriginLng, ui.surroundingOriginLat) },
                onRequestMapTiles = ::requestTiles,
                onDismissSurroundingCars = {
                    nearbyJob?.cancel()
                    ui = ui.copy(showSurroundingSheet = false, isLoadingSurrounding = false)
                },
                onLookupCar = ::lookupCar,
                onScanQr = { scanQr() },
                onDismissCarDetail = { ui = ui.copy(lookedUpCar = null) },
                onPayAlipay = { _, _ -> ToastManager.show("请在 7MA 手机端支付") },
            ),
        )
    }
}

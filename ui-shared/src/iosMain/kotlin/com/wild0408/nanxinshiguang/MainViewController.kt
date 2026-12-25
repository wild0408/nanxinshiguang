package com.wild0408.nanxinshiguang

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.app.MultiplatformHostInfo
import com.wild0408.nanxinshiguang.app.NanxinMultiplatformRoot
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.security.EcP256KeyPair
import com.wild0408.nanxinshiguang.core.security.IosSecurityBridge
import com.wild0408.nanxinshiguang.core.ui.platform.IosQrScannerHostBridge
import com.wild0408.nanxinshiguang.core.ui.platform.IosFilePreviewHostBridge
import com.wild0408.nanxinshiguang.core.ui.platform.IosLocationHostBridge
import com.wild0408.nanxinshiguang.core.ui.platform.IosPlatformUiHost
import com.wild0408.nanxinshiguang.core.vpn.IosVpnSocketBridge
import com.wild0408.nanxinshiguang.core.vpn.IosNetworkChangeBridge
import kotlinx.coroutines.delay
import platform.UIKit.UIViewController

/**
 * iOS 宿主进程级初始化（由 Swift `iOSApp.init()` 调用一次）。
 */
fun initializeIosPlatform(debugEnabled: Boolean = false) {
    AppLog.install(debugEnabled = debugEnabled) { level, tag, message, throwable ->
        println("[$level][$tag] $message")
        throwable?.printStackTrace()
    }
}

/** Only this transfer type crosses the Swift boundary. */
class IosKeyPairBytes(
    val publicX: ByteArray,
    val publicY: ByteArray,
    val privateKeyPkcs8Der: ByteArray,
)

/**
 * 由 iOS Swift 宿主（CryptoKit + Security）在 `iOSApp.init()` 中调用一次，安装 [IosSecurityBridge]
 * 的四个密码学 delegate（AES-GCM 加解密、P-256 密钥生成、SHA256withECDSA 签名）。
 *
 * 设计说明：
 * - 入口刻意放在 `MainViewController.kt` 中，使 Kotlin/Native 导出的 Swift 入口类名稳定为
 *   `MainViewControllerKt`（与既有 `initializeIosPlatform` 一致），避免猜测新增文件名对应的导出类名；
 * - Swift 闭包入参与返回值均为 `KotlinByteArray`（对应 Kotlin `ByteArray`）；失败时 Swift 返回空数组，
 *   由 `PlatformCrypto.ios.kt` 校验并抛出可捕获异常，避免 Swift 层未捕获错误导致 App 崩溃；
 * - 必须在 [initializeIosPlatform] 之前调用，确保共享 Compose 页面启动后即可使用安全能力。
 * - 注意：当前仓库在 Windows 环境开发，Kotlin/Native iOS 目标未在本地编译验证，
 *   需在 macOS 或 `.github/workflows/ios-shared-check.yml` 中验证。
 */
fun installIosSecurityHostBridge(
    aesGcmEncrypt: (key: ByteArray, iv: ByteArray, plaintext: ByteArray) -> ByteArray,
    aesGcmDecrypt: (key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray) -> ByteArray,
    generateEcP256: () -> IosKeyPairBytes,
    ecdsaSign: (privateKeyPkcs8Der: ByteArray, data: ByteArray) -> ByteArray,
) {
    IosSecurityBridge.aesGcmEncryptDelegate = aesGcmEncrypt
    IosSecurityBridge.aesGcmDecryptDelegate = aesGcmDecrypt
    IosSecurityBridge.generateEcP256Delegate = {
        val bytes = generateEcP256()
        EcP256KeyPair(bytes.publicX, bytes.publicY, bytes.privateKeyPkcs8Der)
    }
    IosSecurityBridge.ecdsaSignDelegate = ecdsaSign
}

/**
 * 由 iOS Swift 宿主（AVFoundation）在 `iOSApp.init()` 中调用一次，安装 [IosQrScannerHostBridge]。
 *
 * Swift 侧在主线程调用 [deliverIosQrScanResult] 恰好回调一次：取消/权限拒绝/相机不可用/
 * 扫码失败传 `null`，成功传二维码文本；无法发起时由 Swift 侧立即回传 `null`。
 * 入口放在本文件以确保导出到 Swift 的类名稳定为 `MainViewControllerKt`。
 */
fun installIosQrScannerHostBridge(
    startScan: () -> Unit,
) {
    IosQrScannerHostBridge.startScanDelegate = startScan
}

/**
 * 由 Swift 扫码控制器在平台主线程投递扫码结果；一次性消费 [IosQrScannerHostBridge.pendingResultCallback]。
 */
fun deliverIosQrScanResult(result: String?) {
    val callback = IosQrScannerHostBridge.pendingResultCallback ?: return
    IosQrScannerHostBridge.pendingResultCallback = null
    callback(result)
}

/**
 * 由 iOS Swift 宿主（QuickLook）在 `iOSApp.init()` 中调用一次，安装应用内附件预览桥接。
 * 入口放在本文件以确保导出到 Swift 的类名稳定为 `MainViewControllerKt`。
 */
fun installIosFilePreviewBridge(
    present: (fileName: String, path: String, mimeType: String) -> Unit,
) {
    IosFilePreviewHostBridge.presentDelegate = present
}

/**
 * 由 iOS Swift 宿主（CoreLocation）在 `iOSApp.init()` 中调用一次，安装定位桥接。
 * 入口放在本文件以确保导出到 Swift 的类名稳定为 `MainViewControllerKt`。
 */
fun installIosLocationHostBridge(
    start: () -> Unit,
    stop: () -> Unit,
) {
    IosLocationHostBridge.startDelegate = start
    IosLocationHostBridge.stopDelegate = stop
}

/** 由 Swift `CLLocationManagerDelegate` 在主线程投递定位结果；`accuracyMeters < 0` 表示精度未知。 */
fun deliverIosLocationUpdate(lng: Double, lat: Double, accuracyMeters: Int) {
    val callback = IosLocationHostBridge.pendingLocationCallback ?: return
    callback(lng, lat, accuracyMeters.takeIf { it >= 0 })
}

/** 由 Swift `CLLocationManagerDelegate` 投递定位权限拒绝或定位失败信息。 */
fun deliverIosLocationError(message: String) {
    val callback = IosLocationHostBridge.pendingErrorCallback ?: return
    callback(message)
}

/**
 * 由 iOS Swift 宿主（Network.framework + Darwin socket）在 `iOSApp.init()` 中调用一次，
 * 向共享端校园 VPN 隧道注入 TLS 流与本地回环代理底层网络桥接。
 */
fun installIosVpnSocketBridge(
    connectTls: (host: String, port: String, timeoutMs: String) -> String,
    tlsRead: (handle: String, maxBytes: String) -> ByteArray,
    tlsWrite: (handle: String, data: ByteArray) -> String,
    tlsClose: (handle: String) -> Unit,
    openListener: () -> String,
    listenerPort: (handle: String) -> String,
    accept: (handle: String) -> String,
    listenerClose: (handle: String) -> Unit,
    clientRead: (handle: String, maxBytes: String) -> ByteArray,
    clientWrite: (handle: String, data: ByteArray) -> String,
    clientClose: (handle: String) -> Unit,
    resolveIpv4: (host: String) -> String,
) {
    IosVpnSocketBridge.connectTlsDelegate = connectTls
    IosVpnSocketBridge.tlsReadDelegate = tlsRead
    IosVpnSocketBridge.tlsWriteDelegate = tlsWrite
    IosVpnSocketBridge.tlsCloseDelegate = tlsClose
    IosVpnSocketBridge.openListenerDelegate = openListener
    IosVpnSocketBridge.listenerPortDelegate = listenerPort
    IosVpnSocketBridge.acceptDelegate = accept
    IosVpnSocketBridge.listenerCloseDelegate = listenerClose
    IosVpnSocketBridge.clientReadDelegate = clientRead
    IosVpnSocketBridge.clientWriteDelegate = clientWrite
    IosVpnSocketBridge.clientCloseDelegate = clientClose
    IosVpnSocketBridge.resolveIpv4Delegate = resolveIpv4
}

/** 由 Swift `NWPathMonitor` 在系统网络路径变化时回调，触发共享端 VPN 重连。 */
fun notifyIosNetworkChanged() {
    IosNetworkChangeBridge.notifyChanged()
}

/** 由 Swift 在应用回到前台时回调，补查后台期间遗漏的网络切换并尝试恢复 VPN。 */
fun notifyIosAppBecameActive() {
    IosNetworkChangeBridge.notifyForeground()
}

/**
 * iOS SwiftUI `ContentView` 挂载的唯一 Compose Multiplatform 入口控制器。
 */
fun MainViewController(): UIViewController {
    var holderController: UIViewController? = null
    val controller = ComposeUIViewController {
        var toastBanner by remember { mutableStateOf<String?>(null) }
        val platformHost = remember {
            IosPlatformUiHost(
                rootViewControllerProvider = { holderController },
                onToast = { toastBanner = it },
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            NanxinMultiplatformRoot(
                platformHost = platformHost,
                hostInfo = MultiplatformHostInfo(
                    platformLabel = "iOS · Compose Multiplatform",
                ),
            )

            toastBanner?.let { msg ->
                LaunchedEffect(msg) {
                    delay(2_200L)
                    if (toastBanner == msg) toastBanner = null
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xD91A1C20))
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    NexioText(
                        text = msg,
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
    holderController = controller
    return controller
}

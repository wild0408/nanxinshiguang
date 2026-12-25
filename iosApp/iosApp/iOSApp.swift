import SwiftUI
import UserNotifications
import NanxinUiShared

private final class ForegroundNotificationDelegate: NSObject, UNUserNotificationCenterDelegate {
    static let shared = ForegroundNotificationDelegate()

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }
}

@main
struct iOSApp: App {
    init() {
        UNUserNotificationCenter.current().delegate = ForegroundNotificationDelegate.shared
        // 必须在 initializeIosPlatform(...) 之前注入 CryptoKit 安全桥接，
        // 确保共享 KMP 层启动后即可执行 AES-GCM、P-256 与 ECDSA 操作。
        IosSecurityBridgeRegistration.register()
        // 注入 AVFoundation 相机扫码桥接（真机需 Info.plist 提供 NSCameraUsageDescription）。
        IosQrScannerBridgeRegistration.register()
        // 注入校园 VPN 底层 TLS/回环代理桥接（Network.framework + Darwin socket）。
        IosVpnSocketBridgeRegistration.register()
        // 注入 QuickLook 应用内附件预览桥接。
        IosFilePreviewBridgeRegistration.register()
        // 注入 CoreLocation 定位桥接（真机需 Info.plist 提供 NSLocationWhenInUseUsageDescription）。
        IosLocationBridgeRegistration.register()
        #if DEBUG
        MainViewControllerKt.initializeIosPlatform(debugEnabled: true)
        #else
        MainViewControllerKt.initializeIosPlatform(debugEnabled: false)
        #endif
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

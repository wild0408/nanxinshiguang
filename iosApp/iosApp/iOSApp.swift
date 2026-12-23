import SwiftUI
import NanxinUiShared

@main
struct iOSApp: App {
    init() {
        // 必须在 initializeIosPlatform(...) 之前注入 CryptoKit 安全桥接，
        // 确保共享 KMP 层启动后即可执行 AES-GCM、P-256 与 ECDSA 操作。
        IosSecurityBridgeRegistration.register()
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

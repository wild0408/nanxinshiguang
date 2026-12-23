import SwiftUI
import NanxinUiShared

@main
struct iOSApp: App {
    init() {
        #if DEBUG
        MainViewControllerKt.initIosPlatform(debugEnabled: true)
        #else
        MainViewControllerKt.initIosPlatform(debugEnabled: false)
        #endif
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

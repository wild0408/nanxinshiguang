import Foundation
import QuickLook
import UIKit
import NanxinUiShared

/// QuickLook 应用内附件预览桥接（PDF / Office 等由系统渲染，无需第三方解析库）。
enum IosFilePreviewBridgeRegistration {
    static func register() {
        MainViewControllerKt.installIosFilePreviewBridge { fileName, path, _ in
            IosFilePreviewPresenter.shared.present(fileName: fileName, path: path)
        }
    }
}

private final class IosFilePreviewItem: NSObject, QLPreviewItem {
    let fileURL: URL
    let title: String

    init(fileURL: URL, title: String) {
        self.fileURL = fileURL
        self.title = title
    }

    var previewItemURL: URL? { fileURL }
    var previewItemTitle: String? { title }
}

private final class IosFilePreviewPresenter: NSObject, QLPreviewControllerDataSource {
    static let shared = IosFilePreviewPresenter()
    private var items: [QLPreviewItem] = []

    func present(fileName: String, path: String) {
        let url = URL(fileURLWithPath: path)
        DispatchQueue.main.async {
            guard let presenter = Self.topViewController() else { return }
            self.items = [IosFilePreviewItem(fileURL: url, title: fileName)]
            let controller = QLPreviewController()
            controller.dataSource = self
            presenter.present(controller, animated: true)
        }
    }

    func numberOfPreviewItems(in controller: QLPreviewController) -> Int {
        items.count
    }

    func previewController(_ controller: QLPreviewController, previewItemAt index: Int) -> QLPreviewItem {
        items[index]
    }

    private static func topViewController() -> UIViewController? {
        let window = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap { $0.windows }
            .first { $0.isKeyWindow }
        var top = window?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}

import AVFoundation
import UIKit
import NanxinUiShared

/// iOS 宿主相机扫码桥接注册入口。
///
/// 通过 `MainViewControllerKt.installIosQrScannerHostBridge(...)` 向共享 KMP 层
/// `IosQrScannerHostBridge` 注入真机/模拟器可用的 AVFoundation 扫码实现：
/// - 主线程回调且每次扫码流程恰好回调一次（取消/权限拒绝/无相机/失败传 nil）；
/// - 相机权限未授权时先调用 `AVCaptureDevice.requestAccess(for: .video)`，拒绝则回调 nil；
/// - 重复发起时返回 false，避免叠加多个扫码页面；
/// - 扫码成功使用移动端 `AVCaptureMetadataOutput` 识别二维码文本后自动关闭扫码页。
///
/// 注意：需要 `Info.plist` 配置 `NSCameraUsageDescription`，否则真机请求相机权限会崩溃。
enum IosQrScannerBridgeRegistration {
    /// 在 `iOSApp.init()` 中调用一次（位于 `initializeIosPlatform(...)` 之前或之后均安全）。
    static func register() {
        IosQrScannerHost.shared.installResultHandler { value in
            MainViewControllerKt.deliverIosQrScanResult(result: value)
        }
        MainViewControllerKt.installIosQrScannerHostBridge(
            startScan: {
                if !IosQrScannerHost.shared.scan() {
                    IosQrScannerHost.shared.deliver(nil)
                }
            }
        )
    }
}

/// 持有单次扫码流程的回调与扫码控制器，保证单次回调与主线程契约。
final class IosQrScannerHost: NSObject {
    static let shared = IosQrScannerHost()

    private var resultHandler: ((String?) -> Void)?
    private var activeScanner: QrScannerViewController?
    private var isRequestingPermission = false

    func installResultHandler(_ handler: @escaping (String?) -> Void) {
        resultHandler = handler
    }

    func scan() -> Bool {
        // Compose 事件与 UIKit 都在主线程；若被后台线程调用则投递到主线程并保持一次回调。
        if !Thread.isMainThread {
            DispatchQueue.main.async { [weak self] in
                guard let self = self else {
                    return
                }
                if !self.scan() {
                    self.deliver(nil)
                }
            }
            return true
        }
        if activeScanner != nil || isRequestingPermission {
            return false
        }
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            return presentScanner()
        case .notDetermined:
            isRequestingPermission = true
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                DispatchQueue.main.async {
                    guard let self = self else { return }
                    self.isRequestingPermission = false
                    if granted {
                        if !self.presentScanner() {
                            self.deliver(nil)
                        }
                    } else {
                        self.deliver(nil)
                    }
                }
            }
            return true
        case .denied, .restricted:
            deliver(nil)
            return true
        @unknown default:
            deliver(nil)
            return true
        }
    }

    private func presentScanner() -> Bool {
        guard activeScanner == nil, let presenter = Self.topViewController() else {
            return false
        }
        // 模拟器或无可用摄像头设备时无法配置采集会话，直接交由 Kotlin 侧提示相机不可用。
        guard AVCaptureDevice.default(for: .video) != nil else {
            return false
        }
        let scanner = QrScannerViewController()
        scanner.modalPresentationStyle = .fullScreen
        scanner.onFinish = { [weak self] text in
            self?.finish(text)
        }
        activeScanner = scanner
        presenter.present(scanner, animated: true) { [weak self] in
            guard let self = self else { return }
            if presenter.presentedViewController !== scanner, self.activeScanner === scanner {
                self.activeScanner = nil
                self.deliver(nil)
            }
        }
        return true
    }

    private func finish(_ text: String?) {
        let scanner = activeScanner
        guard scanner != nil else { return }
        activeScanner = nil
        if let scanner = scanner, scanner.presentingViewController != nil {
            scanner.dismiss(animated: true) {
                self.deliver(text)
            }
        } else {
            deliver(text)
        }
    }

    /// 投递结果到 Kotlin 侧（主线程），由 Kotlin 侧保证一次性消费。
    func deliver(_ text: String?) {
        if Thread.isMainThread {
            resultHandler?(text)
        } else {
            DispatchQueue.main.async {
                self.resultHandler?(text)
            }
        }
    }

    /// 从当前活跃窗口的根控制器沿 presentedViewController 链找到最顶层可用于 present 的锚点。
    private static func topViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let windows = scenes.flatMap { $0.windows }
        let window = windows.first(where: { $0.isKeyWindow }) ?? windows.first
        var top = window?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}

/// 相机预览视图：使用 `AVCaptureVideoPreviewLayer` 作为 layerClass。
final class QrPreviewView: UIView {
    override class var layerClass: AnyClass {
        AVCaptureVideoPreviewLayer.self
    }

    var previewLayer: AVCaptureVideoPreviewLayer {
        layer as! AVCaptureVideoPreviewLayer
    }
}

/// 全屏 AVFoundation 二维码扫码页面（iOS 16+）。
final class QrScannerViewController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    var onFinish: ((String?) -> Void)?

    private let session = AVCaptureSession()
    private let sessionQueue = DispatchQueue(label: "com.wild0408.nanxinshiguang.qr-scanner")
    private let previewView = QrPreviewView()
    private let titleLabel = UILabel()
    private let hintLabel = UILabel()
    private let cancelButton = UIButton(type: .system)
    private var isFinishing = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        setupViews()
        configureSession()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        stopSession()
    }

    private func setupViews() {
        previewView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(previewView)
        NSLayoutConstraint.activate([
            previewView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            previewView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            previewView.topAnchor.constraint(equalTo: view.topAnchor),
            previewView.bottomAnchor.constraint(equalTo: view.bottomAnchor),
        ])

        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = "扫码登录电脑端"
        titleLabel.textColor = .white
        titleLabel.font = .systemFont(ofSize: 17, weight: .semibold)
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 1
        view.addSubview(titleLabel)

        hintLabel.translatesAutoresizingMaskIntoConstraints = false
        hintLabel.text = "将电脑端统一身份认证登录二维码放入画面中"
        hintLabel.textColor = UIColor.white.withAlphaComponent(0.85)
        hintLabel.font = .systemFont(ofSize: 13, weight: .regular)
        hintLabel.textAlignment = .center
        hintLabel.numberOfLines = 2
        view.addSubview(hintLabel)

        cancelButton.translatesAutoresizingMaskIntoConstraints = false
        cancelButton.setTitle("取消", for: .normal)
        cancelButton.setTitleColor(.white, for: .normal)
        cancelButton.titleLabel?.font = .systemFont(ofSize: 15, weight: .semibold)
        cancelButton.addTarget(self, action: #selector(handleCancel), for: .touchUpInside)
        view.addSubview(cancelButton)

        let guide = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            titleLabel.topAnchor.constraint(equalTo: guide.topAnchor, constant: 16),
            titleLabel.leadingAnchor.constraint(equalTo: guide.leadingAnchor, constant: 64),
            titleLabel.trailingAnchor.constraint(equalTo: guide.trailingAnchor, constant: -64),

            cancelButton.centerYAnchor.constraint(equalTo: titleLabel.centerYAnchor),
            cancelButton.leadingAnchor.constraint(equalTo: guide.leadingAnchor, constant: 16),
            cancelButton.widthAnchor.constraint(greaterThanOrEqualToConstant: 56),
            cancelButton.heightAnchor.constraint(greaterThanOrEqualToConstant: 44),

            hintLabel.bottomAnchor.constraint(equalTo: guide.bottomAnchor, constant: -40),
            hintLabel.leadingAnchor.constraint(equalTo: guide.leadingAnchor, constant: 24),
            hintLabel.trailingAnchor.constraint(equalTo: guide.trailingAnchor, constant: -24),
        ])
    }

    private func configureSession() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            let backCamera = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back)
            guard let device = backCamera ?? AVCaptureDevice.default(for: .video),
                let input = try? AVCaptureDeviceInput(device: device) else {
                DispatchQueue.main.async { self.finishWith(nil) }
                return
            }
            self.session.beginConfiguration()
            self.session.sessionPreset = .high
            guard self.session.canAddInput(input) else {
                self.session.commitConfiguration()
                DispatchQueue.main.async { self.finishWith(nil) }
                return
            }
            self.session.addInput(input)

            let output = AVCaptureMetadataOutput()
            guard self.session.canAddOutput(output) else {
                self.session.commitConfiguration()
                DispatchQueue.main.async { self.finishWith(nil) }
                return
            }
            self.session.addOutput(output)
            output.setMetadataObjectsDelegate(self, queue: DispatchQueue.main)
            guard output.availableMetadataObjectTypes.contains(.qr) else {
                self.session.commitConfiguration()
                DispatchQueue.main.async { self.finishWith(nil) }
                return
            }
            output.metadataObjectTypes = [.qr]
            self.session.commitConfiguration()

            DispatchQueue.main.async {
                self.previewView.previewLayer.session = self.session
                self.previewView.previewLayer.videoGravity = .resizeAspectFill
            }
            if !self.session.isRunning {
                self.session.startRunning()
            }
        }
    }

    private func stopSession() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            if self.session.isRunning {
                self.session.stopRunning()
            }
        }
    }

    @objc private func handleCancel() {
        finishWith(nil)
    }

    private func finishWith(_ text: String?) {
        if !Thread.isMainThread {
            DispatchQueue.main.async { [weak self] in
                self?.finishWith(text)
            }
            return
        }
        guard !isFinishing else { return }
        isFinishing = true
        stopSession()
        let handler = onFinish
        onFinish = nil
        handler?(text)
    }

    func metadataOutput(
        _ output: AVCaptureMetadataOutput,
        didOutput metadataObjects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        guard !isFinishing else { return }
        for object in metadataObjects {
            guard let code = object as? AVMetadataMachineReadableCodeObject,
                  code.type == .qr,
                  let value = code.stringValue,
                  !value.isEmpty else {
                continue
            }
            finishWith(value)
            return
        }
    }
}

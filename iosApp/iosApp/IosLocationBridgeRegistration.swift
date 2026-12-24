import CoreLocation
import Foundation
import NanxinUiShared

/// iOS 宿主 CoreLocation 定位桥接注册入口。
/// 通过 `MainViewControllerKt.installIosLocationHostBridge(...)` 向共享 KMP 层注入定位实现。
enum IosLocationBridgeRegistration {
    static func register() {
        MainViewControllerKt.installIosLocationHostBridge(
            start: {
                IosLocationHost.shared.start()
            },
            stop: {
                IosLocationHost.shared.stop()
            }
        )
    }
}

/// 持有 CLLocationManager 并将定位结果回调到共享层，主线程契约由 DispatchQueue.main 保证。
final class IosLocationHost: NSObject, CLLocationManagerDelegate {
    static let shared = IosLocationHost()

    private let manager = CLLocationManager()
    private var started = false

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 2
    }

    func start() {
        if !Thread.isMainThread {
            DispatchQueue.main.async { [weak self] in
                self?.start()
            }
            return
        }
        started = true
        switch manager.authorizationStatus {
        case .notDetermined:
            manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways:
            manager.startUpdatingLocation()
        case .denied, .restricted:
            started = false
            MainViewControllerKt.deliverIosLocationError(message: "未授予定位权限")
        @unknown default:
            started = false
            MainViewControllerKt.deliverIosLocationError(message: "定位服务不可用")
        }
    }

    func stop() {
        if !Thread.isMainThread {
            DispatchQueue.main.async { [weak self] in
                self?.stop()
            }
            return
        }
        started = false
        manager.stopUpdatingLocation()
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard started else { return }
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways:
            manager.startUpdatingLocation()
        case .denied, .restricted:
            started = false
            MainViewControllerKt.deliverIosLocationError(message: "未授予定位权限")
        case .notDetermined:
            break
        @unknown default:
            break
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else { return }
        let accuracy = location.horizontalAccuracy >= 0 ? Int32(location.horizontalAccuracy.rounded()) : -1
        MainViewControllerKt.deliverIosLocationUpdate(
            lng: location.coordinate.longitude,
            lat: location.coordinate.latitude,
            accuracyMeters: accuracy
        )
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        let code = (error as? CLError)?.code
        if code == .denied {
            MainViewControllerKt.deliverIosLocationError(message: "未授予定位权限")
        } else if code != .locationUnknown {
            MainViewControllerKt.deliverIosLocationError(message: "定位失败，请检查系统定位服务")
        }
    }
}

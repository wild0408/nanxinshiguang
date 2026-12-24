import Foundation
import Network
import Darwin
import UIKit
import NanxinUiShared

/// iOS 宿主校园 VPN 底层网络桥接：
/// - TLS 流使用 `Network.framework` 的 `NWConnection`（系统 TLS 校验，自动 SNI）；
/// - 本地 HTTP CONNECT 代理监听与客户端连接使用 Darwin loopback socket。
///
/// 所有闭包均为阻塞语义（由 Kotlin/Native 隧道线程调用），内部通过信号量等待异步回调。
enum IosVpnSocketBridgeRegistration {
    private static var networkMonitorStarted = false
    private static var foregroundObserverStarted = false
    private static let networkMonitor = NWPathMonitor()

    static func register() {
        let bridge = IosVpnSocketTransport.shared
        MainViewControllerKt.installIosVpnSocketBridge(
            connectTls: { host, port, timeoutMs in
                String(bridge.connectTls(
                    host: host,
                    port: Int(port) ?? 443,
                    timeoutMs: Int(timeoutMs) ?? 15_000
                ))
            },
            tlsRead: { handle, maxBytes in
                KotlinByteArray.vpnFrom(data: bridge.tlsRead(
                    handle: Int64(handle) ?? 0,
                    maxBytes: Int(maxBytes) ?? 16_384
                ) ?? Data())
            },
            tlsWrite: { handle, data in
                bridge.tlsWrite(handle: Int64(handle) ?? 0, data: data.vpnToData()) ? "1" : "0"
            },
            tlsClose: { handle in
                bridge.tlsClose(handle: Int64(handle) ?? 0)
            },
            openListener: {
                String(bridge.openListener())
            },
            listenerPort: { handle in
                String(bridge.listenerPort(handle: Int64(handle) ?? 0))
            },
            accept: { handle in
                String(bridge.accept(handle: Int64(handle) ?? 0))
            },
            listenerClose: { handle in
                bridge.listenerClose(handle: Int64(handle) ?? 0)
            },
            clientRead: { handle, maxBytes in
                KotlinByteArray.vpnFrom(data: bridge.clientRead(
                    handle: Int64(handle) ?? 0,
                    maxBytes: Int(maxBytes) ?? 4096
                ) ?? Data())
            },
            clientWrite: { handle, data in
                bridge.clientWrite(handle: Int64(handle) ?? 0, data: data.vpnToData()) ? "1" : "0"
            },
            clientClose: { handle in
                bridge.clientClose(handle: Int64(handle) ?? 0)
            },
            resolveIpv4: { host in
                bridge.resolveIpv4(host: host) ?? ""
            }
        )
        startNetworkMonitor()
        startForegroundObserver()
    }

    private static func startNetworkMonitor() {
        guard !networkMonitorStarted else { return }
        networkMonitorStarted = true
        let queue = DispatchQueue(label: "com.wild0408.nanxinshiguang.network")
        var lastSignature: String?
        networkMonitor.pathUpdateHandler = { path in
            let signature = [
                "\(path.status)",
                "wifi=\(path.usesInterfaceType(.wifi))",
                "cell=\(path.usesInterfaceType(.cellular))",
                "wired=\(path.usesInterfaceType(.wiredEthernet))",
                "expensive=\(path.isExpensive)",
            ].joined(separator: "|")
            if signature == lastSignature { return }
            lastSignature = signature
            DispatchQueue.main.async {
                MainViewControllerKt.notifyIosNetworkChanged()
            }
        }
        networkMonitor.start(queue: queue)
    }

    private static func startForegroundObserver() {
        guard !foregroundObserverStarted else { return }
        foregroundObserverStarted = true
        _ = NotificationCenter.default.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil,
            queue: .main
        ) { _ in
            MainViewControllerKt.notifyIosAppBecameActive()
        }
    }
}

private extension KotlinByteArray {
    static func vpnFrom(data: Data) -> KotlinByteArray {
        let result = KotlinByteArray(size: Int32(data.count))
        guard !data.isEmpty else { return result }
        data.withUnsafeBytes { rawBuffer in
            for (offset, byte) in rawBuffer.enumerated() {
                result.set(index: Int32(offset), value: Int8(bitPattern: byte))
            }
        }
        return result
    }

    func vpnToData() -> Data {
        let count = Int(size)
        guard count > 0 else { return Data() }
        var bytes = [UInt8](repeating: 0, count: count)
        for index in 0..<count {
            bytes[index] = UInt8(bitPattern: get(index: Int32(index)))
        }
        return Data(bytes)
    }
}

/// 线程安全的 iOS VPN 底层句柄管理器。
final class IosVpnSocketTransport {
    static let shared = IosVpnSocketTransport()

    private final class TlsStream {
        let connection: NWConnection
        let lock = NSLock()
        var buffer = Data()
        var closed = false

        init(connection: NWConnection) {
            self.connection = connection
        }
    }

    private let lock = NSLock()
    private var nextHandle: Int64 = 1
    private var tlsConnections: [Int64: TlsStream] = [:]
    private var listeners: [Int64: Int32] = [:]
    private var clients: [Int64: Int32] = [:]
    private let tlsQueue = DispatchQueue(
        label: "com.wild0408.nanxinshiguang.vpn.tls",
        attributes: .concurrent
    )

    private func allocateHandle() -> Int64 {
        lock.lock()
        defer { lock.unlock() }
        let handle = nextHandle
        nextHandle += 1
        return handle
    }

    // MARK: - TLS stream (NWConnection)

    func connectTls(host: String, port: Int, timeoutMs: Int) -> Int64 {
        guard port > 0, port <= 65535,
              let nwPort = NWEndpoint.Port(rawValue: UInt16(port)) else {
            return 0
        }
        let connection = NWConnection(
            host: NWEndpoint.Host(host),
            port: nwPort,
            using: NWParameters.tls
        )
        let semaphore = DispatchSemaphore(value: 0)
        let stateLock = NSLock()
        var settled = false
        var ready = false
        connection.stateUpdateHandler = { state in
            stateLock.lock()
            defer { stateLock.unlock() }
            guard !settled else { return }
            switch state {
            case .ready:
                settled = true
                ready = true
                semaphore.signal()
            case .failed, .cancelled, .waiting:
                settled = true
                semaphore.signal()
            default:
                break
            }
        }
        connection.start(queue: tlsQueue)
        let timeout = DispatchTime.now() + .milliseconds(max(1_000, timeoutMs))
        if semaphore.wait(timeout: timeout) == .timedOut {
            connection.cancel()
            return 0
        }
        guard ready else {
            connection.cancel()
            return 0
        }
        let handle = allocateHandle()
        lock.lock()
        tlsConnections[handle] = TlsStream(connection: connection)
        lock.unlock()
        return handle
    }

    func tlsRead(handle: Int64, maxBytes: Int) -> Data? {
        guard maxBytes > 0 else { return Data() }
        lock.lock()
        let stream = tlsConnections[handle]
        lock.unlock()
        guard let stream else { return nil }

        stream.lock.lock()
        if stream.closed {
            stream.lock.unlock()
            return nil
        }
        if !stream.buffer.isEmpty {
            let count = min(maxBytes, stream.buffer.count)
            let chunk = stream.buffer.prefix(count)
            stream.buffer.removeFirst(count)
            stream.lock.unlock()
            return Data(chunk)
        }
        stream.lock.unlock()

        let deadline = DispatchTime.now() + .seconds(45)
        while true {
            if DispatchTime.now().uptimeNanoseconds >= deadline.uptimeNanoseconds { break }
            let semaphore = DispatchSemaphore(value: 0)
            let resultLock = NSLock()
            var received: Data?
            var completed = false
            stream.connection.receive(
                minimumIncompleteLength: 1,
                maximumLength: 64 * 1024
            ) { data, _, isComplete, error in
                resultLock.lock()
                if let data, !data.isEmpty {
                    received = data
                }
                if error != nil || isComplete {
                    completed = true
                }
                resultLock.unlock()
                semaphore.signal()
            }
            if semaphore.wait(timeout: deadline) == .timedOut {
                stream.connection.cancel()
                return nil
            }
            resultLock.lock()
            let data = received
            let isComplete = completed
            resultLock.unlock()

            stream.lock.lock()
            let closed = stream.closed
            if let data, !data.isEmpty {
                let count = min(maxBytes, data.count)
                let result = data.prefix(count)
                if data.count > count {
                    stream.buffer.append(data.dropFirst(count))
                }
                stream.lock.unlock()
                return Data(result)
            }
            stream.lock.unlock()
            if closed || isComplete {
                return nil
            }
        }
        stream.connection.cancel()
        return nil
    }

    func tlsWrite(handle: Int64, data: Data) -> Bool {
        lock.lock()
        let stream = tlsConnections[handle]
        lock.unlock()
        guard let stream else { return false }
        let semaphore = DispatchSemaphore(value: 0)
        let resultLock = NSLock()
        var success = false
        stream.connection.send(content: data, completion: .contentProcessed { error in
            resultLock.lock()
            success = error == nil
            resultLock.unlock()
            semaphore.signal()
        })
        if semaphore.wait(timeout: .now() + .seconds(20)) == .timedOut {
            return false
        }
        resultLock.lock()
        defer { resultLock.unlock() }
        return success
    }

    func tlsClose(handle: Int64) {
        lock.lock()
        let stream = tlsConnections.removeValue(forKey: handle)
        lock.unlock()
        guard let stream else { return }
        stream.lock.lock()
        stream.closed = true
        stream.lock.unlock()
        stream.connection.cancel()
    }

    // MARK: - Loopback listener / client sockets

    func openListener() -> Int64 {
        let fd = socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return 0 }
        var reuse: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &reuse, socklen_t(MemoryLayout<Int32>.size))

        var address = sockaddr_in()
        address.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        address.sin_family = sa_family_t(AF_INET)
        address.sin_port = 0
        address.sin_addr = in_addr(s_addr: inet_addr("127.0.0.1"))
        let bindResult = withUnsafePointer(to: &address) { pointer in
            pointer.withMemoryRebound(to: sockaddr.self, capacity: 1) { socketPointer in
                bind(fd, socketPointer, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        guard bindResult == 0, listen(fd, 16) == 0 else {
            close(fd)
            return 0
        }
        let handle = allocateHandle()
        lock.lock()
        listeners[handle] = fd
        lock.unlock()
        return handle
    }

    func listenerPort(handle: Int64) -> Int {
        lock.lock()
        let fd = listeners[handle]
        lock.unlock()
        guard let fd else { return 0 }
        var address = sockaddr_in()
        var length = socklen_t(MemoryLayout<sockaddr_in>.size)
        let result = withUnsafeMutablePointer(to: &address) { pointer in
            pointer.withMemoryRebound(to: sockaddr.self, capacity: 1) { socketPointer in
                getsockname(fd, socketPointer, &length)
            }
        }
        guard result == 0 else { return 0 }
        return Int(UInt16(bigEndian: address.sin_port))
    }

    func accept(handle: Int64) -> Int64 {
        lock.lock()
        let fd = listeners[handle]
        lock.unlock()
        guard let fd else { return 0 }
        while true {
            lock.lock()
            let stillOpen = listeners[handle] != nil
            lock.unlock()
            guard stillOpen else { return 0 }
            var descriptor = pollfd(fd: fd, events: Int16(POLLIN), revents: 0)
            let pollResult = poll(&descriptor, 1, 500)
            if pollResult < 0 {
                if errno == EINTR { continue }
                return 0
            }
            if pollResult == 0 { continue }
            let clientFd = Darwin.accept(fd, nil, nil)
            if clientFd < 0 {
                if errno == EINTR { continue }
                return 0
            }
            let clientHandle = allocateHandle()
            lock.lock()
            clients[clientHandle] = clientFd
            lock.unlock()
            return clientHandle
        }
    }

    func listenerClose(handle: Int64) {
        lock.lock()
        let fd = listeners.removeValue(forKey: handle)
        lock.unlock()
        guard let fd else { return }
        shutdown(fd, SHUT_RDWR)
        close(fd)
    }

    func clientRead(handle: Int64, maxBytes: Int) -> Data? {
        guard maxBytes > 0 else { return Data() }
        lock.lock()
        let fd = clients[handle]
        lock.unlock()
        guard let fd else { return nil }
        var buffer = [UInt8](repeating: 0, count: maxBytes)
        let readCount = buffer.withUnsafeMutableBytes { raw in
            Darwin.read(fd, raw.baseAddress, raw.count)
        }
        if readCount <= 0 { return nil }
        return Data(buffer[0..<readCount])
    }

    func clientWrite(handle: Int64, data: Data) -> Bool {
        lock.lock()
        let fd = clients[handle]
        lock.unlock()
        guard let fd else { return false }
        return data.withUnsafeBytes { raw -> Bool in
            guard let base = raw.bindMemory(to: UInt8.self).baseAddress else { return true }
            var offset = 0
            while offset < data.count {
                let written = Darwin.write(fd, base + offset, data.count - offset)
                if written <= 0 {
                    if errno == EINTR { continue }
                    return false
                }
                offset += written
            }
            return true
        }
    }

    func clientClose(handle: Int64) {
        lock.lock()
        let fd = clients.removeValue(forKey: handle)
        lock.unlock()
        guard let fd else { return }
        shutdown(fd, SHUT_RDWR)
        close(fd)
    }

    // MARK: - DNS

    func resolveIpv4(host: String) -> String? {
        var hints = addrinfo()
        hints.ai_family = AF_INET
        hints.ai_socktype = SOCK_STREAM
        var resultPointer: UnsafeMutablePointer<addrinfo>?
        let status = getaddrinfo(host, nil, &hints, &resultPointer)
        guard status == 0, let first = resultPointer else { return nil }
        defer { freeaddrinfo(first) }
        var current: UnsafeMutablePointer<addrinfo>? = first
        while let info = current {
            if let addr = info.pointee.ai_addr, addr.pointee.sa_family == sa_family_t(AF_INET) {
                let address = addr.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { $0.pointee }
                if let text = inet_ntoa(address.sin_addr) {
                    return String(cString: text)
                }
            }
            current = info.pointee.ai_next
        }
        return nil
    }
}

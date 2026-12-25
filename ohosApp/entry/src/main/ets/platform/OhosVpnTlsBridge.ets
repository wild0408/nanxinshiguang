import { connection, socket } from '@kit.NetworkKit';
import { hilog } from '@kit.PerformanceAnalysisKit';

const LOG_DOMAIN = 0x0408;
const LOG_TAG = 'OhosVpnTlsBridge';

/**
 * 鸿蒙原生校园 VPN TLS 隧道与网络变化监听桥接（`@kit.NetworkKit`）：
 * - TLS 套接字经 `socket.constructTLSSocketInstance()` 建立，使用系统 CA 校验；
 * - 网络切换经 `connection.createNetConnection()` 监听并回调共享层 `CampusVpnEngine`。
 */
export class OhosVpnTlsBridge {
  private static sockets: Map<number, socket.TLSSocket> = new Map();
  private static netCon: connection.NetConnection | null = null;

  static connect(
    handle: number,
    host: string,
    port: number,
    onConnected: (ok: boolean) => void,
    onData: (buf: ArrayBuffer) => void,
    onClosed: () => void,
  ): void {
    try {
      const tls = socket.constructTLSSocketInstance();
      OhosVpnTlsBridge.sockets.set(handle, tls);

      tls.on('message', (info: socket.SocketMessageInfo) => {
        if (info && info.message && info.message.byteLength > 0) {
          onData(info.message);
        }
      });
      tls.on('close', () => {
        OhosVpnTlsBridge.sockets.delete(handle);
        onClosed();
      });
      tls.on('error', (err) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls error handle=%{public}d err=%{public}s', handle, JSON.stringify(err));
        OhosVpnTlsBridge.sockets.delete(handle);
        onClosed();
      });

      tls.bind({ address: '0.0.0.0', port: 0, family: 1 }).then(() => {
        const options: socket.TLSConnectOptions = {
          address: {
            address: host,
            port,
            family: 1,
          },
          secureOptions: {},
        };
        return tls.connect(options);
      }).then(() => {
        onConnected(true);
      }).catch((e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls connect failed %{public}s:%{public}d err=%{public}s', host, port, String(e));
        OhosVpnTlsBridge.sockets.delete(handle);
        try {
          tls.close().catch(() => {});
        } catch (_ignored) {}
        onConnected(false);
        onClosed();
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls construct error: %{public}s', String(e));
      OhosVpnTlsBridge.sockets.delete(handle);
      onConnected(false);
      onClosed();
    }
  }

  static send(handle: number, data: ArrayBuffer, onDone: (ok: boolean) => void): void {
    const tls = OhosVpnTlsBridge.sockets.get(handle);
    if (!tls) {
      onDone(false);
      return;
    }
    try {
      tls.send(data).then(() => {
        onDone(true);
      }, (e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls send failed handle=%{public}d err=%{public}s', handle, String(e));
        onDone(false);
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls send error handle=%{public}d err=%{public}s', handle, String(e));
      onDone(false);
    }
  }

  static close(handle: number): void {
    const tls = OhosVpnTlsBridge.sockets.get(handle);
    OhosVpnTlsBridge.sockets.delete(handle);
    if (!tls) {
      return;
    }
    try {
      tls.off('message');
      tls.off('close');
      tls.off('error');
      tls.close().catch(() => {});
    } catch (_e) {}
  }

  static startNetworkMonitor(onChanged: () => void): void {
    if (OhosVpnTlsBridge.netCon) {
      return;
    }
    try {
      const con = connection.createNetConnection();
      OhosVpnTlsBridge.netCon = con;
      con.on('netAvailable', () => onChanged());
      con.on('netLost', () => onChanged());
      con.on('netCapabilitiesChange', () => onChanged());
      con.register((err) => {
        if (err) {
          hilog.warn(LOG_DOMAIN, LOG_TAG, 'netConnection register warn: %{public}s', JSON.stringify(err));
        }
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'startNetworkMonitor error: %{public}s', String(e));
    }
  }
}

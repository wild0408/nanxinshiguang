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
  private static lastNetId: number = -1;
  private static netMonitorInitialized: boolean = false;

  private static isIpv4(host: string): boolean {
    return /^(\d{1,3}\.){3}\d{1,3}$/.test(host.trim());
  }

  private static async resolveHostIpv4(host: string): Promise<string> {
    const trimmed = host.trim();
    if (OhosVpnTlsBridge.isIpv4(trimmed)) {
      return trimmed;
    }
    const list = await connection.getAddressesByName(trimmed);
    const v4 = list.find((item) => item.family === 1 && item.address && item.address.length > 0);
    if (v4) {
      return v4.address;
    }
    if (list.length > 0 && list[0].address) {
      return list[0].address;
    }
    return trimmed;
  }

  static connect(
    handle: number,
    host: string,
    port: number,
    onConnected: (ok: boolean) => void,
    onData: (buf: ArrayBuffer) => void,
    onClosed: () => void,
  ): void {
    let settled = false;
    const finishConnect = (ok: boolean) => {
      if (settled) return;
      settled = true;
      onConnected(ok);
    };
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
        finishConnect(false);
        onClosed();
      });
      tls.on('error', (err) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls error handle=%{public}d err=%{public}s', handle, JSON.stringify(err));
        OhosVpnTlsBridge.sockets.delete(handle);
        finishConnect(false);
        onClosed();
      });

      const connectFlow = async (): Promise<void> => {
        // HarmonyOS TLSSocket.connect(family=1) 要求传入解析后的 IPv4 地址，直接传域名易挂死或失败
        hilog.info(LOG_DOMAIN, LOG_TAG, 'tls connect start handle=%{public}d %{public}s:%{public}d', handle, host, port);
        const targetIp = await OhosVpnTlsBridge.resolveHostIpv4(host);
        hilog.info(LOG_DOMAIN, LOG_TAG, 'tls resolved handle=%{public}d targetIp=%{public}s:%{public}d', handle, targetIp, port);
        await tls.bind({ address: '0.0.0.0', port: 0, family: 1 });
        const options: socket.TLSConnectOptions = {
          address: {
            address: targetIp,
            port,
            family: 1,
          },
          secureOptions: {
            useRemoteCipherPrefer: true,
          },
        };
        await tls.connect(options);
      };

      const timeoutPromise = new Promise<void>((_resolve, reject) => {
        setTimeout(() => reject(new Error('tls connect timeout (12s)')), 12000);
      });

      Promise.race([connectFlow(), timeoutPromise]).then(() => {
        hilog.info(LOG_DOMAIN, LOG_TAG, 'tls connect ok handle=%{public}d %{public}s:%{public}d', handle, host, port);
        finishConnect(true);
      }).catch((e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls connect failed %{public}s:%{public}d err=%{public}s', host, port, String(e));
        OhosVpnTlsBridge.sockets.delete(handle);
        try {
          tls.close().catch(() => {});
        } catch (_ignored) {}
        finishConnect(false);
        onClosed();
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'tls construct error: %{public}s', String(e));
      OhosVpnTlsBridge.sockets.delete(handle);
      finishConnect(false);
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
      con.on('netAvailable', (handle: connection.NetHandle) => {
        const netId = handle ? handle.netId : -1;
        if (!OhosVpnTlsBridge.netMonitorInitialized) {
          OhosVpnTlsBridge.netMonitorInitialized = true;
          OhosVpnTlsBridge.lastNetId = netId;
          hilog.info(LOG_DOMAIN, LOG_TAG, 'net monitor init netId=%{public}d', netId);
          return;
        }
        if (netId !== OhosVpnTlsBridge.lastNetId) {
          hilog.info(LOG_DOMAIN, LOG_TAG, 'net switched %{public}d -> %{public}d', OhosVpnTlsBridge.lastNetId, netId);
          OhosVpnTlsBridge.lastNetId = netId;
          onChanged();
        }
      });
      con.on('netLost', (handle: connection.NetHandle) => {
        const netId = handle ? handle.netId : -1;
        hilog.info(LOG_DOMAIN, LOG_TAG, 'net lost netId=%{public}d', netId);
        if (OhosVpnTlsBridge.lastNetId === netId) {
          OhosVpnTlsBridge.lastNetId = -1;
        }
        onChanged();
      });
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

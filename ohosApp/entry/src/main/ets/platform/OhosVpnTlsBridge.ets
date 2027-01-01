import { connection } from '@kit.NetworkKit';
import { hilog } from '@kit.PerformanceAnalysisKit';

const LOG_DOMAIN = 0x0408;
const LOG_TAG = 'OhosVpnTlsBridge';

/**
 * 鸿蒙原生校园 VPN 网络切换监听桥接（`@kit.NetworkKit`）：
 * - 底层 TLS 隧道已迁移至 C++ 原生 POSIX + OpenSSL（见 `napi_init.cpp`）；
 * - 本类仅负责监听系统网络切换并通知共享层 `CampusVpnEngine`。
 */
export class OhosVpnTlsBridge {
  private static netCon: connection.NetConnection | null = null;
  private static lastNetId: number = -1;
  private static netMonitorInitialized: boolean = false;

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

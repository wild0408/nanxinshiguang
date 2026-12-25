import { ArkUIViewController, Compose } from '@cpf-kmp-cmp/compose';
import { hilog } from '@kit.PerformanceAnalysisKit';
import nativeApi from 'libentry.so';
import { OhosPlatformBridge } from '../platform/OhosPlatformBridge';
import { OhosVpnTlsBridge } from '../platform/OhosVpnTlsBridge';

const DOMAIN = 0x0408;

@Entry
@Component
struct Index {
  private controller: ArkUIViewController | undefined = undefined;

  @State errorMessage: string = 'Native module not ready';

  aboutToAppear() {
    if (nativeApi === undefined) {
      hilog.error(DOMAIN, 'NanxinCompose', 'nativeApi is undefined, cannot create controller');
      this.errorMessage = 'nativeApi is undefined: libentry.so 未能加载。请确认安装包包含当前设备 ABI（arm64-v8a / x86_64）的原生库，或查看 hilog 中 libentry 加载错误。';
      return;
    }
    try {
      this.controller = nativeApi.MainArkUIViewController();
      nativeApi.installBridge({
        openUrl: (url: string) => OhosPlatformBridge.openUrl(url),
        copyText: (label: string, text: string) => OhosPlatformBridge.copyText(label, text),
        shareText: (text: string, title: string) => OhosPlatformBridge.shareText(text, title),
        showToast: (message: string) => OhosPlatformBridge.showToast(message),
        performHaptic: (kind: string) => OhosPlatformBridge.performHaptic(kind as 'LIGHT_TAP' | 'CONFIRM' | 'LONG_PRESS' | 'WARNING'),
        fileDialog: (id: number, name: string, bytes: ArrayBuffer) =>
          OhosPlatformBridge.fileDialog(name, bytes, (result: ArrayBuffer | null) => nativeApi.deliverFileResult(id, result)),
        previewFile: (id: number, name: string, mimeType: string, bytes: ArrayBuffer) =>
          OhosPlatformBridge.previewFile(name, mimeType, bytes, (ok: boolean) => nativeApi.deliverPreviewResult(id, ok)),
        startLocation: () => OhosPlatformBridge.startLocation(
          (lng: number, lat: number, accuracy: number) => nativeApi.deliverLocationUpdate(lng, lat, accuracy),
          (message: string) => nativeApi.deliverLocationError(message),
        ),
        stopLocation: () => OhosPlatformBridge.stopLocation(),
        vpnTlsConnect: (handle: number, host: string, port: number) => OhosVpnTlsBridge.connect(
          handle,
          host,
          port,
          (ok: boolean) => nativeApi.deliverVpnTlsConnect(handle, ok),
          (buf: ArrayBuffer) => nativeApi.deliverVpnTlsData(handle, buf),
          () => nativeApi.deliverVpnTlsClose(handle),
        ),
        vpnTlsSend: (handle: number, data: ArrayBuffer) => OhosVpnTlsBridge.send(
          handle,
          data,
          (ok: boolean) => nativeApi.deliverVpnTlsWrite(handle, ok),
        ),
        vpnTlsClose: (handle: number) => OhosVpnTlsBridge.close(handle),
        checkNotificationPermission: (id: number) =>
          OhosPlatformBridge.checkNotificationPermission((granted: boolean) => nativeApi.deliverNotificationPermission(id, granted)),
        requestNotificationPermission: (id: number) =>
          OhosPlatformBridge.requestNotificationPermission((granted: boolean) => nativeApi.deliverNotificationPermission(id, granted)),
        openNotificationSettings: () => OhosPlatformBridge.openNotificationSettings(),
        sendLocalNotification: (title: string, body: string) => OhosPlatformBridge.sendLocalNotification(title, body),
        scanQrCode: () => OhosPlatformBridge.scanQrCode((text: string | null) => nativeApi.deliverQrResult(text)),
      });
      OhosPlatformBridge.attachSharedTextSink((text: string) => nativeApi.deliverSharedText(text));
      OhosVpnTlsBridge.startNetworkMonitor(() => nativeApi.notifyVpnNetworkChanged());
      const state = this.controller ? 'created' : 'not_created';
      hilog.info(DOMAIN, 'NanxinCompose', 'controller init state: %{public}s', state);
      if (!this.controller) {
        this.errorMessage = 'Controller creation failed (returned null)';
      }
    } catch (e) {
      hilog.error(DOMAIN, 'NanxinCompose', 'Exception creating controller: %{public}s', JSON.stringify(e));
      this.errorMessage = 'Exception creating controller: ' + JSON.stringify(e);
    }
  }

  build() {
    Column() {
      if (this.controller) {
        Compose({
          controller: this.controller,
          libraryName: 'entry',
          onBackPressed: () => false
        })
      } else {
        Text(this.errorMessage)
          .fontSize(15)
          .fontColor('#333333')
          .padding(24)
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#F7F8FA')
    .justifyContent(FlexAlign.Center)
  }

  onPageHide() {
    if (this.controller) {
      this.controller.onPageHide();
    }
  }

  onPageShow() {
    if (this.controller) {
      this.controller.onPageShow();
    }
    if (nativeApi !== undefined) {
      nativeApi.notifyVpnAppForeground();
    }
  }

  onBackPress(): boolean | void {
    return this.controller ? this.controller.onBackPress() : false;
  }
}

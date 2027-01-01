import { fileIo, fileUri, picker } from '@kit.CoreFileKit';
import { abilityAccessCtrl, common, Permissions, Want } from '@kit.AbilityKit';
import { pasteboard } from '@kit.BasicServicesKit';
import { promptAction } from '@kit.ArkUI';
import { vibrator } from '@kit.SensorServiceKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { scanBarcode, scanCore } from '@kit.ScanKit';
import { geoLocationManager } from '@kit.LocationKit';
import { filePreview } from '@kit.PreviewKit';
import { systemShare } from '@kit.ShareKit';
import { uniformTypeDescriptor } from '@kit.ArkData';
import { notificationManager } from '@kit.NotificationKit';

const LOG_DOMAIN = 0x0408;
const LOG_TAG = 'OhosPlatformBridge';

export type OhosHapticKind = 'LIGHT_TAP' | 'CONFIRM' | 'LONG_PRESS' | 'WARNING';

/**
 * ArkTS 侧系统能力实现，与 `:ui-shared` 的 `PlatformUiHost` 接口 1:1 对应。
 * 接入 Kotlin/Native N-API（libnanxin_ohos.so）后，可直接将以下静态方法注册为原生回调。
 *
 * 说明：
 * - 存储路径：`filesDir()` / `cacheDir()` 供 N-API 注入 Kotlin `OhosStorageBridge.filesDirPath`
 *   与 `cacheDirPath`（上下文未附着时返回空字符串，Kotlin 侧自动回落到默认沙箱路径）。
 * - 加密 / 安全能力（AES-GCM、PBKDF2、SHA-256/MD5、P-256/ECDSA、AES-128-CBC）统一由同目录
 *   `OhosCryptoBridge.ets` 提供，对应 Kotlin `OhosSecurityBridge` 与 `OhosCryptoBridge`，
 *   不在此类重复定义。
 */
export class OhosPlatformBridge {
  private static abilityContext: common.UIAbilityContext | null = null;
  private static locationActive: boolean = false;
  private static locationListener: ((loc: geoLocationManager.Location) => void) | null = null;
  private static nextNotificationId: number = 1001;
  private static pendingSharedTexts: string[] = [];
  private static sharedTextSink: ((text: string) => void) | null = null;

  static attachContext(context: common.UIAbilityContext): void {
    OhosPlatformBridge.abilityContext = context;
  }

  static detachContext(): void {
    OhosPlatformBridge.stopLocation();
    OhosPlatformBridge.abilityContext = null;
  }

  /**
   * 当前 Ability 沙箱 `filesDir` 绝对路径；未附着上下文时返回空字符串。
   * 对应 Kotlin `OhosStorageBridge.filesDirPath`（用于 `defaultPlatformDataDir()`）。
   */
  static filesDir(): string {
    const ctx = OhosPlatformBridge.abilityContext;
    return ctx ? ctx.filesDir : '';
  }

  /**
   * 当前 Ability 沙箱 `cacheDir` 绝对路径；未附着上下文时返回空字符串。
   * 对应 Kotlin `OhosStorageBridge.cacheDirPath`（用于 `defaultPlatformCacheDir()`）。
   */
  static cacheDir(): string {
    const ctx = OhosPlatformBridge.abilityContext;
    return ctx ? ctx.cacheDir : '';
  }

  static openUrl(url: string): void {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx || !url) {
      return;
    }
    const want: Want = {
      action: 'ohos.want.action.viewData',
      entities: ['entity.system.browsable'],
      uri: url,
    };
    ctx.startAbility(want).catch((e: Error) => {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'openUrl failed: %{public}s', e.message);
    });
  }

  static copyText(label: string, text: string): void {
    try {
      const data = pasteboard.createData(pasteboard.MIMETYPE_TEXT_PLAIN, text);
      pasteboard.getSystemPasteboard().setDataSync(data);
      OhosPlatformBridge.showToast(`已复制：${label}`);
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'copyText failed: %{public}s', String(e));
    }
  }

  static readClipboardText(): string | null {
    try {
      const data = pasteboard.getSystemPasteboard().getDataSync();
      return data.getPrimaryText() ?? null;
    } catch (_e) {
      return null;
    }
  }

  static shareText(text: string, title: string): void {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx || !text) {
      return;
    }
    try {
      const record: systemShare.SharedRecord = {
        utd: uniformTypeDescriptor.UniformDataType.PLAIN_TEXT,
        content: text,
        title: title.length > 0 ? title : undefined,
      };
      const data = new systemShare.SharedData(record);
      const controller = new systemShare.ShareController(data);
      controller.show(ctx, {
        selectionMode: systemShare.SelectionMode.SINGLE,
        previewMode: systemShare.SharePreviewMode.DEFAULT,
      }).catch((e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'shareText failed: %{public}s', String(e));
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'shareText error: %{public}s', String(e));
    }
  }

  static showToast(message: string): void {
    try {
      promptAction.showToast({
        message,
        duration: 2000,
      });
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'showToast failed: %{public}s', String(e));
    }
  }

  static performHaptic(kind: OhosHapticKind): void {
    const duration = kind === 'LIGHT_TAP' ? 10 : kind === 'LONG_PRESS' ? 28 : 18;
    try {
      vibrator.startVibration(
        { type: 'time', duration },
        { id: 0, usage: 'touch' },
      );
    } catch (_e) {
      // 模拟器或无马达设备静默降级
    }
  }

  static fileDialog(name: string, bytes: ArrayBuffer, done: (result: ArrayBuffer | null) => void): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx) return false;
    OhosPlatformBridge.transfer(ctx, name, bytes).then(done, () => done(null));
    return true;
  }

  private static async transfer(ctx: common.UIAbilityContext, name: string,
    bytes: ArrayBuffer): Promise<ArrayBuffer | null> {
    try {
      const dialog = new picker.DocumentViewPicker(ctx);
      if (name.length === 0) {
        const selected = await dialog.select({ maxSelectNumber: 1 });
        if (selected.length === 0) return null;
        const file = await fileIo.open(selected[0], fileIo.OpenMode.READ_ONLY);
        try {
          const length = (await fileIo.stat(file.fd)).size;
          if (length <= 0 || length > 16 * 1024 * 1024) return null;
          const out = new Uint8Array(length);
          let offset = 0;
          while (offset < length) {
            const part = new ArrayBuffer(Math.min(262144, length - offset));
            const count = await fileIo.read(file.fd, part);
            if (count <= 0) return null;
            out.set(new Uint8Array(part, 0, count), offset);
            offset += count;
          }
          return out.buffer;
        } finally {
          await fileIo.close(file);
        }
      }

      const saved = await dialog.save({ newFileNames: [name] });
      if (saved.length === 0) return null;
      const file = await fileIo.open(saved[0], fileIo.OpenMode.WRITE_ONLY | fileIo.OpenMode.TRUNC);
      try {
        let offset = 0;
        while (offset < bytes.byteLength) {
          const count = await fileIo.write(file.fd, bytes.slice(offset, offset + 262144));
          if (count <= 0) return null;
          offset += count;
        }
        return new ArrayBuffer(0);
      } finally {
        await fileIo.close(file);
      }
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'file transfer failed: %{public}s', String(e));
      return null;
    }
  }

  /**
   * 调起 HarmonyOS Scan Kit 系统扫码界面，扫码结果/取消通过 onResult 回调。
   * 返回 true 表示已成功发起系统扫码流程。
   */
  static scanQrCode(onResult: (text: string | null) => void): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (
      !ctx ||
      !canIUse('SystemCapability.Multimedia.Scan.Core') ||
      !canIUse('SystemCapability.Multimedia.Scan.ScanBarcode')
    ) {
      return false;
    }
    try {
      const options: scanBarcode.ScanOptions = {
        scanTypes: [scanCore.ScanType.QR_CODE],
        enableMultiMode: false,
        enableAlbum: true,
      };
      scanBarcode.startScanForResult(ctx, options).then((result: scanBarcode.ScanResult) => {
        const value = result && result.originalValue ? result.originalValue : null;
        onResult(value);
      }, (e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'scanQrCode canceled/failed: %{public}s', String(e));
        onResult(null);
      });
      return true;
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'scanQrCode error: %{public}s', String(e));
      return false;
    }
  }

  static previewFile(
    name: string,
    mimeType: string,
    bytes: ArrayBuffer,
    done: (ok: boolean) => void,
  ): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx || bytes.byteLength === 0) {
      return false;
    }
    OhosPlatformBridge.runPreview(ctx, name, mimeType, bytes).then(done, (e: Error) => {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'previewFile failed: %{public}s', String(e));
      done(false);
    });
    return true;
  }

  private static async runPreview(
    ctx: common.UIAbilityContext,
    name: string,
    mimeType: string,
    bytes: ArrayBuffer,
  ): Promise<boolean> {
    try {
      const safeName = name.replace(/[\\/:*?"<>|]/g, '_').trim() || 'preview';
      const dir = `${ctx.cacheDir}/nanxin_preview`;
      if (!fileIo.accessSync(dir)) {
        fileIo.mkdirSync(dir, true);
      }
      const targetPath = `${dir}/${safeName}`;
      const file = await fileIo.open(
        targetPath,
        fileIo.OpenMode.CREATE | fileIo.OpenMode.WRITE_ONLY | fileIo.OpenMode.TRUNC,
      );
      try {
        let offset = 0;
        while (offset < bytes.byteLength) {
          const count = await fileIo.write(file.fd, bytes.slice(offset, offset + 262144));
          if (count <= 0) return false;
          offset += count;
        }
      } finally {
        await fileIo.close(file);
      }
      const uri = fileUri.getUriFromPath(targetPath);
      const resolvedMime = mimeType.trim().length > 0
        ? mimeType.trim()
        : OhosPlatformBridge.guessMimeType(safeName);
      const canOpen = await filePreview.canPreview(ctx, uri);
      if (!canOpen) {
        return false;
      }
      await filePreview.openPreview(ctx, {
        title: safeName,
        uri,
        mimeType: resolvedMime,
      });
      return true;
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'runPreview error: %{public}s', String(e));
      return false;
    }
  }

  private static guessMimeType(name: string): string {
    const ext = name.includes('.') ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : '';
    switch (ext) {
      case 'pdf':
        return 'application/pdf';
      case 'doc':
        return 'application/msword';
      case 'docx':
        return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
      case 'xls':
        return 'application/vnd.ms-excel';
      case 'xlsx':
        return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
      case 'ppt':
        return 'application/vnd.ms-powerpoint';
      case 'pptx':
        return 'application/vnd.openxmlformats-officedocument.presentationml.presentation';
      case 'txt':
        return 'text/plain';
      case 'png':
        return 'image/png';
      case 'jpg':
      case 'jpeg':
        return 'image/jpeg';
      case 'webp':
        return 'image/webp';
      default:
        return 'application/octet-stream';
    }
  }

  static startLocation(
    onLocation: (lng: number, lat: number, accuracyMeters: number) => void,
    onError: (message: string) => void,
  ): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx) {
      return false;
    }
    OhosPlatformBridge.stopLocation();
    OhosPlatformBridge.locationActive = true;
    const permissions: Array<Permissions> = [
      'ohos.permission.APPROXIMATELY_LOCATION',
      'ohos.permission.LOCATION',
    ];
    const atManager = abilityAccessCtrl.createAtManager();
    try {
      atManager.requestPermissionsFromUser(ctx, permissions).then((grant) => {
      if (!OhosPlatformBridge.locationActive) {
        return;
      }
      const granted = grant.authResults.some((code: number) => code === 0);
      if (!granted) {
        OhosPlatformBridge.locationActive = false;
        onError('未授予定位权限');
        return;
      }
      try {
        if (!geoLocationManager.isLocationEnabled()) {
          OhosPlatformBridge.locationActive = false;
          onError('请先开启系统定位服务');
          return;
        }
        const listener = (loc: geoLocationManager.Location) => {
          if (!OhosPlatformBridge.locationActive) {
            return;
          }
          const acc = typeof loc.accuracy === 'number' && loc.accuracy >= 0 ? Math.round(loc.accuracy) : -1;
          onLocation(loc.longitude, loc.latitude, acc);
        };
        OhosPlatformBridge.locationListener = listener;
        const request: geoLocationManager.ContinuousLocationRequest = {
          interval: 2,
          locationScenario: geoLocationManager.UserActivityScenario.NAVIGATION,
        };
        geoLocationManager.on('locationChange', request, listener);
      } catch (e) {
        OhosPlatformBridge.locationActive = false;
        OhosPlatformBridge.locationListener = null;
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'startLocation failed: %{public}s', String(e));
        onError('定位失败，请检查系统定位服务');
      }
    }, (e: Error) => {
      if (!OhosPlatformBridge.locationActive) {
        return;
      }
      OhosPlatformBridge.locationActive = false;
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'requestPermissionsFromUser failed: %{public}s', String(e));
      onError('未授予定位权限');
    });
    } catch (e) {
      OhosPlatformBridge.locationActive = false;
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'requestPermissionsFromUser error: %{public}s', String(e));
      onError('定位权限请求失败');
      return false;
    }
    return true;
  }

  static stopLocation(): void {
    OhosPlatformBridge.locationActive = false;
    const listener = OhosPlatformBridge.locationListener;
    OhosPlatformBridge.locationListener = null;
    if (listener) {
      try {
        geoLocationManager.off('locationChange', listener);
      } catch (_e) {
        // 忽略已解绑或定位服务关闭状态
      }
    }
  }

  static checkNotificationPermission(onResult: (granted: boolean) => void): boolean {
    try {
      notificationManager.isNotificationEnabled().then((enabled: boolean) => {
        onResult(enabled);
      }, (e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'isNotificationEnabled failed: %{public}s', e.message);
        onResult(false);
      });
      return true;
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'checkNotificationPermission threw: %{public}s', String(e));
      return false;
    }
  }

  static requestNotificationPermission(onResult: (granted: boolean) => void): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx) {
      return false;
    }
    try {
      notificationManager.requestEnableNotification(ctx).then(() => {
        onResult(true);
      }, (e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'requestEnableNotification rejected: %{public}s', e.message);
        onResult(false);
      });
      return true;
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'requestNotificationPermission threw: %{public}s', String(e));
      return false;
    }
  }

  static openNotificationSettings(): void {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx) {
      return;
    }
    const want: Want = {
      bundleName: 'com.huawei.hmos.settings',
      abilityName: 'com.huawei.hmos.settings.MainAbility',
      uri: 'application_info_entry',
      parameters: {
        pushParams: ctx.abilityInfo.bundleName,
      },
    };
    ctx.startAbility(want).catch((e: Error) => {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'openNotificationSettings failed: %{public}s', e.message);
    });
  }

  static sendLocalNotification(title: string, body: string): boolean {
    try {
      const request: notificationManager.NotificationRequest = {
        id: OhosPlatformBridge.nextNotificationId++,
        content: {
          notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
          normal: {
            title: title || '南信拾光',
            text: body || '',
          },
        },
      };
      notificationManager.publish(request).catch((e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'notificationManager.publish failed: %{public}s', e.message);
      });
      return true;
    } catch (e) {
      hilog.warn(LOG_DOMAIN, LOG_TAG, 'sendLocalNotification threw: %{public}s', String(e));
      return false;
    }
  }

  static dispatchSharedText(rawText: string): void {
    const trimmed = rawText.trim();
    if (!trimmed) {
      return;
    }
    if (OhosPlatformBridge.sharedTextSink) {
      OhosPlatformBridge.sharedTextSink(trimmed);
    } else {
      OhosPlatformBridge.pendingSharedTexts.push(trimmed);
    }
  }

  static attachSharedTextSink(sink: (text: string) => void): void {
    OhosPlatformBridge.sharedTextSink = sink;
    if (OhosPlatformBridge.pendingSharedTexts.length > 0) {
      const queued = OhosPlatformBridge.pendingSharedTexts.slice();
      OhosPlatformBridge.pendingSharedTexts = [];
      for (const item of queued) {
        sink(item);
      }
    }
  }
}

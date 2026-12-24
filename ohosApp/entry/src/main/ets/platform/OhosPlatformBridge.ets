import { fileIo, picker } from '@kit.CoreFileKit';
import { common, Want } from '@kit.AbilityKit';
import { pasteboard } from '@kit.BasicServicesKit';
import { promptAction } from '@kit.ArkUI';
import { vibrator } from '@kit.SensorServiceKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { scanBarcode, scanCore } from '@kit.ScanKit';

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

  static attachContext(context: common.UIAbilityContext): void {
    OhosPlatformBridge.abilityContext = context;
  }

  static detachContext(): void {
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
  }

  /**
   * 调起 HarmonyOS Scan Kit 系统扫码界面，扫码结果/取消通过 onResult 回调。
   * 返回 true 表示已成功发起系统扫码流程。
   */
  static scanQrCode(onResult: (text: string | null) => void): boolean {
    const ctx = OhosPlatformBridge.abilityContext;
    if (!ctx) {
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
}

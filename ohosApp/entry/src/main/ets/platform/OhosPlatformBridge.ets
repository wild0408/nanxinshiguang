import { common, Want } from '@kit.AbilityKit';
import { pasteboard } from '@kit.BasicServicesKit';
import { promptAction } from '@kit.ArkUI';
import { vibrator } from '@kit.SensorServiceKit';
import { hilog } from '@kit.PerformanceAnalysisKit';

const LOG_DOMAIN = 0x0408;
const LOG_TAG = 'OhosPlatformBridge';

export type OhosHapticKind = 'LIGHT_TAP' | 'CONFIRM' | 'LONG_PRESS' | 'WARNING';

/**
 * ArkTS 侧系统能力实现，与 `:ui-shared` 的 `PlatformUiHost` 接口 1:1 对应。
 * 接入 Kotlin/Native N-API（libnanxin_ohos.so）后，可直接将以下静态方法注册为原生回调。
 */
export class OhosPlatformBridge {
  private static abilityContext: common.UIAbilityContext | null = null;

  static attachContext(context: common.UIAbilityContext): void {
    OhosPlatformBridge.abilityContext = context;
  }

  static detachContext(): void {
    OhosPlatformBridge.abilityContext = null;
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
}

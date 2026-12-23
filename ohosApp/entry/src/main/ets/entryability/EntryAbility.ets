import { AbilityConstant, Configuration, ConfigurationConstant, UIAbility, Want } from '@kit.AbilityKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { window } from '@kit.ArkUI';
import { OhosPlatformBridge } from '../platform/OhosPlatformBridge';

const LOG_DOMAIN = 0x0408;
const LOG_TAG = 'NanxinEntryAbility';

/**
 * 南信拾光 HarmonyOS NEXT Stage 模型唯一入口 Ability：
 * - 开启全屏沉浸式布局并向 AppStorage 同步状态栏/底部导航条避让区高度；
 * - 注册深浅色配置变更监听；
 * - 绑定 ArkTS 侧平台桥接 [OhosPlatformBridge] 供 Kotlin/Native Compose 共享层调用；
 * - 加密/安全桥接 [OhosCryptoBridge] 为纯静态同步 API，按需由 N-API 调用，无需额外初始化。
 */
export default class EntryAbility extends UIAbility {
  onCreate(_want: Want, _launchParam: AbilityConstant.LaunchParam): void {
    OhosPlatformBridge.attachContext(this.context);
    AppStorage.setOrCreate('ohosColorMode', this.context.config.colorMode ?? ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT);
    hilog.info(
      LOG_DOMAIN,
      LOG_TAG,
      'EntryAbility onCreate filesDir=%{public}s cacheDir=%{public}s',
      OhosPlatformBridge.filesDir(),
      OhosPlatformBridge.cacheDir(),
    );
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.getMainWindow((err, win) => {
      if (err.code !== 0 || !win) {
        hilog.error(LOG_DOMAIN, LOG_TAG, 'getMainWindow failed: %{public}d', err.code);
        return;
      }

      // 沉浸式 Edge-to-Edge（与 Android MainActivity.enableEdgeToEdge / iOS ignoresSafeArea 对齐）
      win.setWindowLayoutFullScreen(true).catch((e: Error) => {
        hilog.warn(LOG_DOMAIN, LOG_TAG, 'setWindowLayoutFullScreen warn: %{public}s', e.message);
      });

      this.syncAvoidAreas(win);
      win.on('avoidAreaChange', () => {
        this.syncAvoidAreas(win);
      });
    });

    windowStage.loadContent('pages/Index', (err) => {
      if (err.code !== 0) {
        hilog.error(LOG_DOMAIN, LOG_TAG, 'loadContent failed: %{public}d', err.code);
      }
    });
  }

  onConfigurationUpdate(newConfig: Configuration): void {
    if (newConfig.colorMode !== undefined) {
      AppStorage.setOrCreate('ohosColorMode', newConfig.colorMode);
    }
  }

  onDestroy(): void {
    OhosPlatformBridge.detachContext();
  }

  private syncAvoidAreas(win: window.Window): void {
    const sysArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_SYSTEM);
    const navArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_NAVIGATION_INDICATOR);
    AppStorage.setOrCreate('ohosStatusBarTopPx', sysArea.topRect.height);
    AppStorage.setOrCreate('ohosNavBarBottomPx', navArea.bottomRect.height);
  }
}

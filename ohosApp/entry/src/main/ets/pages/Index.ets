import { ConfigurationConstant } from '@kit.AbilityKit';
import { OhosPlatformBridge } from '../platform/OhosPlatformBridge';

/**
 * 南信拾光鸿蒙宿主页面：
 * - 当 `ohos/` Kotlin/Native 编译产出 `libnanxin_ohos.so` 并放入 `entry/libs/arm64-v8a/` 后，
 *   启用下方的 `XComponent` 即可全屏渲染 `:ui-shared` 的 Compose Multiplatform 界面；
 * - 未集成 `.so` 前展示宿主骨架就绪状态与原生桥接自检入口。
 */
@Entry
@Component
struct Index {
  @StorageProp('ohosStatusBarTopPx') statusBarTopPx: number = 0;
  @StorageProp('ohosNavBarBottomPx') navBarBottomPx: number = 0;
  @StorageProp('ohosColorMode') colorMode: number = ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT;

  // 集成 `ohos/` 产出的 libnanxin_ohos.so（Compose Multiplatform OHOS / ovCompose）后置为 true
  private readonly nativeComposeReady: boolean = false;

  private get isDark(): boolean {
    return this.colorMode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK;
  }

  build() {
    Stack() {
      if (this.nativeComposeReady) {
        XComponent({
          id: 'nanxin_compose_surface',
          type: XComponentType.SURFACE,
          libraryname: 'nanxin_ohos',
        })
          .width('100%')
          .height('100%')
      } else {
        Column({ space: 16 }) {
          Text('南信拾光 · HarmonyOS NEXT 宿主骨架')
            .fontSize(22)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isDark ? '#F5F7FA' : '#181A1F')

          Text('已对齐 KMP 共享层（:shared + :ui-shared），请先在 ohos/ 工程构建 libnanxin_ohos.so 并拷入 entry/libs/arm64-v8a/ 后开启 nativeComposeReady。')
            .fontSize(14)
            .lineHeight(22)
            .fontColor(this.isDark ? '#A6AFBC' : '#5B6472')
            .textAlign(TextAlign.Center)

          Button('测试鸿蒙原生 Toast & 触觉桥接')
            .type(ButtonType.Capsule)
            .onClick(() => {
              OhosPlatformBridge.performHaptic('CONFIRM');
              OhosPlatformBridge.showToast('南信拾光鸿蒙宿主桥接正常');
            })
        }
        .width('100%')
        .height('100%')
        .padding({
          top: px2vp(this.statusBarTopPx) + 48,
          bottom: px2vp(this.navBarBottomPx) + 32,
          left: 24,
          right: 24,
        })
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .backgroundColor(this.isDark ? '#101216' : '#F7F8FA')
      }
    }
    .width('100%')
    .height('100%')
  }
}

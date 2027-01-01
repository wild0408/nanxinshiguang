# 南信拾光

<img src="docs/images/icon.png" width="88" align="right" alt="南信拾光图标">

面向**南京信息工程大学（NUIST）**的跨平台课程表与校园信息工具。基于 **Kotlin Multiplatform + Compose Multiplatform** 与 **NexioUI + SoftGlass** 统一设计体系，以 Android 为原生主端，并通过 `:shared` + `:ui-shared` 共享层同步支持 **Desktop（Windows / macOS / Linux）、iOS 与 HarmonyOS NEXT** 四端同源体验。

本项目基于[拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule)二次开发。自 **v2.0.0** 起全面重构为 Kotlin + NexioUI + SoftGlass 体系，持续打磨冷启动、校园网 VPN、实时校园服务、跨端架构收敛与本地隐私体验。

> 本项目为社区维护的非官方项目，与南京信息工程大学及其官方信息系统没有隶属或授权关系。

[![最新版本](https://img.shields.io/github/v/release/wild0408/nanxinshiguang?label=release&color=3ddc84)](https://github.com/wild0408/nanxinshiguang/releases)
[![许可证](https://img.shields.io/github/license/wild0408/nanxinshiguang)](LICENSE)
![平台](https://img.shields.io/badge/platform-Android%20%7C%20Desktop%20%7C%20iOS%20%7C%20HarmonyOS%20NEXT-3ddc84)

---

## 核心亮点

- **NexioUI + SoftGlass 统一液态玻璃体验**：四端默认启用液态玻璃（Liquid）材质，提供 G2 连续圆角、悬浮渐进模糊顶栏、液态玻璃底栏、弹簧物理动效、`BlurBottomSheet`、服务页卡片真实图层形变转场（`MorphOverlayPage`），并针对 Android 12 及以下 / 鸿蒙 2·3·4 做了 G2 圆角与磨砂兼容降级。
- **一镜到底首次引导**：连续物理形变引导舞台（`KeynoteOneTakeStage`）配合可拖拽 SoftGlass 液态透镜，支持后台全量预同步与按引导版本号在重大更新后再次呈现。
- **高效课程表与每日自动同步**：今日课表与周课表、点击顶栏滚轮跳周、时间列显示结束时间与进行中课程高亮、按周自动展开有课周末、多课表与作息方案管理、壁纸压暗/高斯模糊实时预览、WCAG 深浅色高对比文字；四端默认开启**每日后台静默同步**，课表、考试安排或成绩有新增/变动时自动推送原生提醒。
- **本学期校园报告（高清长图生成器）**：位于「我的 → 学期报告」，采用 NexioUI 原生控制骨架与纯色瑞士杂志风无渐变排版，支持「待命封面 → 节律共振演算 → 错峰瀑布揭晓」三幕连续演出动画、曜石黑 / 宣纸白双主题切换、**一键隐藏个人信息（匿名模式）**（不展示余额/GPA 等敏感信息），并支持四端导出 `1080×1920` 高清 PNG 长图。
- **NUIST 统一门户与免密生态**：支持**账号密码 / 短信验证码（手机号或学号） / 扫码登录**三合一原生登录（含图形验证码、新设备短信多因素校验、CAS 设备指纹注册与 WebView 无缝兜底），登录后自动注册本机 Passkey 通行密钥；支持**用本机扫码登录电脑端或另一台设备**，以及口令加密导出/导入换机迁移。
- **完整校园服务套件**：
  - **校园天气与气象观测站**：直连 Open-Meteo 盘城校区精准坐标（32.205, 118.712）与 RainViewer 降水雷达，服务页置顶动态天幕天气卡，点击查看 48 小时预报、7 天温度条、可播放降水雷达回波、日出日落太阳弧线与气压/湿度/能见度/紫外线观测卡片；
  - **此刻行动智能卡**：按当前时间动态融合「课程 × 天气 × 7MA 出行 × 待取快递 × 宿舍电费」自动推荐当下最该执行的快捷动作；
  - **宿舍电费（低电量预警 + 剩余天数预测）**：实时余量查询、历史账单与用电趋势图，基于近 7 天净消耗（自动剔除充值跳涨）预测预计可用天数；支持自定义低电量预警阈值（`关闭 / 10 / 15 / 20 / 30 度`），低于阈值或预计不足 3 天时推送本地提醒（24 小时防重复冷却）并支持点击直达充值；
  - **校园一卡通**：卡余额与电子子账户、校园卡与宿舍电费原生充值、消费账单与分类占比统计、消费限额与挂失管理（与宿舍电费共享统一 `synjones-auth` 令牌，告别互踢重复登录）；
  - **图书馆**：免登录公开馆藏检索（关键词/书名/作者/ISBN），**检索列表批量并发加载真实图书封面缩略图**，详情页复用缓存秒开并展示各分馆架位与可借状态；绑定门户后可查看「我的借阅」与到期提醒；
  - **校园公交**：专属高可读性静态清爽校园底图（支持 `1x–4x` 缩放平移与双击重置），实时展示全部站点与在线/离线校车位置及校准后的实时车头航向箭头与八方位提示；
  - **校园地图**：纯 Compose 绘制的南信大官方 `z=1..5` 高清 2.5D 瓦片底图，支持地点分类与搜索联想、POI 详情、校内步行路线规划、多图层叠加（7MA 车辆 / 实时校园公交 / 待取快递驿站）及远距离顺路找车提示；
  - **快递取件**：本地解析快递短信与通知栏（免短信权限，支持菜鸟/微信/淘宝/拼多多及多品牌驿站/快递柜）、同驿站多件聚合与一键全部已取、校园地图定位驿站、桌面微件与下拉磁贴；
  - **7MA 校园出行**：原生登录/扫码开锁/实时控车/支付宝支付、2.5D 校园地图附近车辆标点与低电量（<30%）过滤、骑行中常驻实况通知（支持临时锁车与鸣笛寻车）；
  - **PU 第二课堂（PocketUni）**：独立加密会话（密码/短信/扫码登录），查看第二课堂学分总览与明细、活动详情与在线报名/取消；
  - **场馆与空间预约**：直连校园预约平台，球类场地与功能室按日期查余量、仅看可约筛选、在线提交预约与签到码展示；
  - **信息公告**：官方 16 分类浏览、分类订阅与关键词筛选、后台定时新公告提醒，附件支持 PDF / DOC / DOCX / XLSX / PPTX / ZIP / 图片就地预览；
  - **成绩中心 / 考试安排 / 空教室**：教务成绩明细、学业概览（GPA/平均绩点）、劳动积分与双创学分一站式汇总；排考倒计时与今日课表 7 天考前提示；按日期/教学楼/节次/楼层多维筛选实时空闲教室；
  - **校园网 VPN 直连**：自动识别校园网环境并按需建链，支持华为 / 安卓 / 纯血鸿蒙全端稳定建链与超时保护；校外访问教务系统等校园业务域直连超时时（`8s` 快速收敛）自动降级走校园 VPN 隧道重试并短暂记忆路由，公告、图书馆与双创学分无需手动连 VPN。
- **冷启动秒开与本地优先**：启动阶段并发预热设置、样式、壁纸与 Room 课表数据，首帧即完整课表；课表、成绩、考试、电费与双创数据均本地持久化（敏感凭据加密存储）。
- **开源协议**：GNU Affero General Public License v3.0（AGPL-3.0，见 [`LICENSE`](LICENSE)），上游归属与修改声明见 [`NOTICE`](NOTICE)。

当前版本 **2.21.0（versionCode 40）**，Android 要求 8.0（API 26）及以上，提供 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三个 ABI 的独立 APK（附 `SHA256SUMS.txt`），并同步支持 Desktop / iOS / HarmonyOS NEXT 多端构建。

---

## 近期更新重点

- **统一门户短信验证码 & 扫码登录（全端）**：登录弹窗顶部新增「账号密码 / 短信登录 / 扫码登录」平滑分段切换，支持手机号/学号接收短信动态码及企业微信或已登录「南信时光」扫码登录，通过后自动签发 Passkey 无感通行密钥。
- **Windows Inno Setup 简体中文安装器（双格式发布）**：Windows 桌面端新增默认简体中文现代向导的 Inno Setup `-setup.exe` 安装器（保留原有 `.msi` 双格式，包名保持英文 `NanxinShiguang`、桌面与开始菜单快捷方式显示中文「南信拾光」）。
- **服务页性能与动效修复**：优化 `LiveMirroredMorphBackdrop` 冻结单帧快照与非 RenderEffect 设备 GPU 快速路径消除卡片展开掉帧；保持 `NexioPullRefreshBox` 组合树稳定恢复编辑模式过渡动画；修复二级页面内弹窗与重温引导层级遮挡。
- **校外网络与 VPN 稳定性增强**：校外访问 `jwxt.nuist.edu.cn` 等校园业务域直连超时后自动降级走校园 VPN 隧道；修复华为/安卓/纯血鸿蒙 VPN 建链卡死及桌面端 `Dispatchers.Main` 缺失崩溃。
- **宿舍电费低电量预警与剩余天数预测**：本地统计近 7 日净日均耗电并预测预计可用天数，支持自定义低电量阈值与 24 小时冷却防打扰本地提醒。
- **本学期校园报告（三幕连续演出 + 高清长图导出）**：基于 NexioUI 原生组件与纯色瑞士杂志风无渐变海报，新增「生成学期报告」三幕连续动画与顶栏一键重播、一键隐藏个人信息开关，移除余额/GPA 等敏感字段，支持四端导出 `1080×1920` 长图。
- **图书馆封面与校园公交优化**：修复 OPAC 协议相对封面链接并支持检索列表批量并发加载封面；校园公交恢复高可读性专属静态清爽校园底图与实时校准航向箭头。
- **标准 KMP 多端架构收敛**：引入 `build-logic` 约定插件、`MultiplatformAppGraph`、`@Serializable SharedRoute` + `DestinationRouteBridge`，并完成 9 大核心业务 `Shared*ViewModel` 与控制器跨端收敛（附自动化架构边界守卫测试）。

[查看历史版本与发布说明](https://github.com/wild0408/nanxinshiguang/releases)

---

## 功能一览

### 课程表与样式定制

- **今日课表与周课表**：支持单双周/自定义周次、非本周弱化展示、重叠课程角标与详情弹窗、点击顶栏「第 X 周」滚轮快速跳周、时间列显示结束时间并高亮进行中课程、关闭显示周末时按周自动展开有课周末。
- **教务课表智能同步**：导入当前学期课表时自动保留自定义配色与备注，同步后弹窗展示新增 / 调整 / 移除变更摘要；支持每日打开应用自动静默检查课表、考试与成绩变动。
- **外观与壁纸自定义**：5 列真实比例实时课表预览、卡片透明度 / 圆角 / 节高 / 字体缩放、自定义壁纸压暗遮罩（`0%–75%`）与高斯模糊（`0–24 dp`）；卡片文字基于 WCAG 相对亮度自适应高对比可读。
- **提醒与桌面小组件**：上课前提醒、课中勿扰模式、系统日历同步（ICS 导出）以及 8 个 NexioUI 风格 Android 桌面小组件（紧凑/微缩/今明双日/竖向列表课表、双形态电费、信息公告 4×N 可滚动小组件、快递取件码 4×2 可交互小组件）。Android 16+ 支持原生 Live Update（Promoted Ongoing）与上课中 `ProgressStyle` 进度条，Android 15 及以下与兼容容器自动降级为标准高优先级提醒。

### 统一身份认证与安全

- **三合一原生登录 + Passkey 绑定**：支持**账号密码 / 短信验证码（手机号或学号） / 扫码登录**（本地按金智 IDS 规则加密直连，不落盘明文密码），支持图形验证码点击刷新、新设备 `/reAuthCheck` 短信二次校验、CAS 设备指纹注册及网页兜底。
- **扫码互登与换机迁移**：离线识别统一认证二维码，基于本机 Passkey 一键确认登录电脑端或其他设备；支持将通行密钥导出为口令加密 JSON 文件换机导入。

### 服务主页与自由布局

- **Bento 自由网格画布**：支持像桌面小组件一样自由拖动排序与 `1×1`～`4×3` 多比例变形（手机 4 列 / 平板 6～8 列），支持下拉刷新、4 套官方布局预设、`NXSG1:` 布局码分享/导入以及带点阵舞台实时预览的分类卡片库。

### 数据、备份与更新

- JSON 课表导入/导出、ICS 日历导出、WebDAV 云端备份与二次确认恢复。
- **应用内更新**：支持 Gitee / GitHub 双通道切换、24 小时节流自动检查、断点续传下载 APK、`SHA-256` 校验与 FileProvider 一键安装。

---

## 界面素材

<p>
  <img src="docs/images/icon.png" width="96" alt="应用图标">
  &nbsp;&nbsp;
  <img src="docs/images/icon-preview.png" width="420" alt="图标在遮罩下的效果">
</p>

图标设计稿为 [`docs/images/icon.svg`](docs/images/icon.svg)，全套启动图标由 [`tools/generate_launcher_icons.py`](tools/generate_launcher_icons.py) 生成。

---

## 下载与安装

前往 [GitHub Releases](https://github.com/wild0408/nanxinshiguang/releases) 或 [Gitee Releases（国内镜像）](https://gitee.com/anonymous-001/nanxinshiguang/releases) 下载对应平台安装包：

- **Android**：按设备 ABI 选择安装包（主流手机优先选 `arm64-v8a`，附 `SHA256SUMS.txt`）；
- **Windows**：推荐下载 Inno Setup 简体中文安装器（`*-windows-x64-setup.exe`），同时提供 `.msi` 安装包；
- **macOS / Linux**：分别提供 Apple Silicon `*-macos-arm64.dmg` 与 `*-linux-x64.deb`；
- **HarmonyOS NEXT / iOS**：分别提供已签名 `*-harmonyos-arm64-release-signed.hap`（及 AGC 提审包）与未签名 `*-ios-arm64-unsigned.ipa`。

```powershell
adb install -r nanxinshiguang-v2.21.0-arm64-v8a-release.apk
```

- `-r` 仅适用于同包名且签名兼容的已安装版本。Debug 与 Release 使用不同证书，不能互相覆盖；如需切换签名，请先导出备份课表与通行密钥，**不要为了安装而直接卸载现有应用**。
- 本项目 Release 使用的证书 SHA-256 指纹：

```text
C6:23:57:85:44:DF:D6:12:2E:8C:37:1E:D4:55:5A:CF:90:41:1A:FD:C0:4B:92:67:CC:D7:91:6B:76:3B:AA:3D
```

---

## 构建与测试

需要 **JDK 21** 与 **Android SDK**（compileSdk 37.1 / minSdk 26）。

```powershell
# 全量核心单测与桌面端编译验证
./gradlew.bat :shared:jvmTest :ui-shared:jvmTest :desktopApp:compileKotlinJvm :app:testDebugUnitTest --console=plain

# Android Debug 构建与安装
./gradlew.bat :app:assembleDebug --console=plain
./gradlew.bat :app:installDebug --console=plain

# 启动桌面端（Desktop）
./gradlew.bat :desktopApp:run --console=plain

# Android Release 构建（需配置签名环境变量，否则回退 debug 签名）
./gradlew.bat :app:assembleRelease --no-configuration-cache --console=plain
```

APK 按 ABI 分别输出到 `app/build/outputs/apk/debug/` 与 `app/build/outputs/apk/release/`。

### Release 签名环境变量

| 环境变量 | 内容 |
|---|---|
| `NANXINSHIGUANG_KEYSTORE_FILE` | 密钥库文件的绝对路径 |
| `NANXINSHIGUANG_KEYSTORE_PASSWORD` | 密钥库密码 |
| `NANXINSHIGUANG_KEY_ALIAS` | `nanxinshiguang` |
| `NANXINSHIGUANG_KEY_PASSWORD` | 私钥密码 |

---

## 技术栈与多端架构

| 方面 | 选型 |
|---|---|
| 语言与构建 | Kotlin 2.5.0、AGP 9.5.3、Gradle 9.9.3、`build-logic` 约定插件、版本目录（`gradle/libs.versions.toml`） |
| 跨端与 UI | Kotlin Multiplatform + Compose Multiplatform、NexioUI、SoftGlass（Apache-2.0） |
| 状态与路由 | 官方 KMP `androidx.lifecycle.ViewModel` + `StateFlow`、`MultiplatformAppGraph`、`@Serializable SharedRoute` + `DestinationRouteBridge` |
| 依赖注入 | Koin 4.2.2（Annotations + Compiler Plugin） |
| 持久化 | Room 3（Android）、DataStore、Wire Proto、跨端 `JsonFileStore`（Okio）、`app/schemas/` 迁移文件 |
| 网络与扫码 | Ktor 3.5.2（CIO）、kotlinx.serialization、CameraX 1.4.2 + ZXing Core 3.5.3 |
| 校园网隧道 | 自实现用户态 TCP/IP 栈与 TLS 探测，隧道状态机（单飞建链 + 指数退避 + 校外快速直连回退） |
| 文档与渲染 | 系统 `PdfRenderer`、`ZipFile` 解析 OOXML、纯 Compose 瓦片地图渲染、跨端高清 PNG 长图渲染（Android Canvas / Skia Surface） |
| 系统集成 | WorkManager、精确闹钟、AppWidget 桌面小组件、AboutLibraries 离线许可证 |

工程模块结构（架构规范详见 [`docs/architecture.md`](docs/architecture.md)，校园服务与认证接口参考详见 [`docs/api-reference.md`](docs/api-reference.md)）：

- `build-logic/`：KMP 库与 Compose 约定插件
- `shared/`：纯 KMP 领域层与数据层（客户端、解析器、加密凭据、课表/电费预测/学期报告引擎、跨端持久化仓库）
- `ui-shared/`：跨平台共享 Compose UI、9 大收敛 `Shared*ViewModel` 与控制器、`SharedRoute` 路由宿主、资源与 Skiko/Android 渲染实现
- `app/`：Android 原生壳（Room、WorkManager、8 个桌面小组件、通知渠道、扫码与系统集成）
- `desktopApp/`：JVM 桌面端入口（Windows / macOS / Linux）
- `iosApp/`：iOS 原生宿主工程
- `ohos/`：HarmonyOS NEXT 原生宿主工程（直接挂载 `:shared` 与 `:ui-shared` `commonMain`）
- `third_party/nexioui` & `third_party/softglass`：本地集成的 NexioUI 与 SoftGlass 玻璃渲染库
- 自动化测试：覆盖 `:shared:jvmTest`、`:ui-shared:jvmTest` 与 `:app:testDebugUnitTest`（包含架构边界守卫、文件体量守卫、KMP 目录对齐守卫、路由序列化双向一致性测试以及各业务模块核心单测）

---

## 隐私与安全

- 账号凭据仅用于访问用户主动使用的学校服务，登录密码仅在本地内存即时加密直连校方认证服务，绝不落盘或上传第三方。
- 课表、成绩、考试、电费与双创等数据均保存在本地设备；「学期报告」完全在本地汇总与渲染，不采集余额与 GPA，并支持一键匿名。
- 请勿在 Issue 或 PR 中提交真实账号、密码、通行密钥、Cookie、Token 或个人隐私数据。

---

## 开源来源与许可证

本项目是[拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule)（Apache License 2.0）的独立衍生项目，整体采用 **GNU Affero General Public License v3.0（AGPL-3.0）** 许可协议分发（见 [`LICENSE`](LICENSE) 与 [`NOTICE`](NOTICE)）；源自上游的既有部分依 Apache-2.0 保留其原版权声明与协议全文（见 [`LICENSES/Apache-2.0.txt`](LICENSES/Apache-2.0.txt)）。

- **UI 与玻璃渲染依赖**：[NexioUI](https://github.com/HaoZai000/NexioUI) 与 [SoftGlass](https://github.com/HaoZai000/SoftGlass)（Apache-2.0）。
- **接口参考边界**：NUIST 学业概览、成绩、电费、劳动积分、考试安排、空教室、双创学分与图书馆的请求协议参考了公开项目 [DuoHuo/nuist-sta-app](https://github.com/DuoHuo/nuist-sta-app)（AGPL-3.0，仅作公开协议核对参考，未复制其源码，所有代码均为独立编写）。

---

## 免责声明

本项目按现状提供，不保证学校接口持续可用，也不保证教务系统、统一门户、图书馆或电费系统的响应格式长期不变。使用本项目产生的账号、数据和系统风险由使用者自行承担。

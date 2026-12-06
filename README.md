# 南信拾光

<img src="docs/images/icon.png" width="88" align="right" alt="南信拾光图标">

面向**南京信息工程大学（NUIST）**的纯 Android 原生课程表与校园信息工具。

本项目基于[拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule)二次开发。自 **v2.0.0** 起，工程全面重构为**纯 Android + NexioUI + SoftGlass** 统一设计体系，聚焦 NUIST 教务与校园服务深度集成，并持续优化冷启动、校园网 VPN、通知和本地数据体验。`v2.12.0` 重构设置页与关于页信息架构、新增 3D 桌面小组件陈列馆与「龙王山气象台」彩蛋，并完成资源瘦身与 Compose 稳定性优化。

> 本项目为社区维护的非官方项目，与南京信息工程大学及其官方信息系统没有隶属或授权关系。

[![最新版本](https://img.shields.io/github/v/release/wild0408/nanxinshiguang?label=release&color=3ddc84)](https://github.com/wild0408/nanxinshiguang/releases)
[![许可证](https://img.shields.io/github/license/wild0408/nanxinshiguang)](LICENSE)
![平台](https://img.shields.io/badge/platform-Android%208.0%2B-3ddc84)

---

## 简介

- **纯 Android + NexioUI / SoftGlass 统一视觉**：原生液态玻璃底栏、悬浮渐进模糊顶栏、弹簧物理动效、原生滚轮弹窗、`BlurBottomSheet` 与连续式 SoftGlass 首次启动引导流（支持后台全量预同步与「更多选项」随时重温）；支持自定义主题色、深浅色模式与材质等级。
- **高效课程表与个性化**：今日课表与周课表、点击顶栏滚轮跳周、时间列显示结束时间与进行中课程高亮、按周自动展开有课周末、多课表与作息方案管理、课程增删改与自定义配色、壁纸背景压暗/高斯模糊实时预览、WCAG 深浅色自适应高对比课程文字、Live Update 课程提醒、勿扰模式与 Android 桌面小组件。
- **NUIST 统一门户与免密生态**：支持原生表单登录（含图形验证码、新设备短信多因素校验、CAS 设备指纹注册与 WebView 无缝兜底）并自动注册本机 Passkey 通行密钥；支持**扫码登录电脑端统一身份认证**（离线 CameraX + ZXing 扫码弹窗，扫码后免密一键确认电脑登录）；通行密钥支持口令加密导入导出换机复用。
- **完整校园服务套件**：
  - **校园一卡通**：卡余额与电子子账户、校园卡与宿舍电费原生充值、消费账单与分类占比统计、消费限额与挂失安全管理；
  - **PU 第二课堂**：独立加密会话（密码/短信/扫码登录），第二课堂学分总览与明细、校园活动详情与报名/取消、我的活动；
  - **场馆与空间预约**：直连校园预约平台，球类场地与功能室按日期查余量、仅看可约筛选、在线提交预约与签到码展示；
  - **校园地图**：纯 Compose 绘制的多级瓦片底图，地点分类筛选与关键词搜索、POI 详情、校内步行路线规划与实时定位跟随；
  - **校园网 VPN 直连**：自动识别校园网环境，应用内隧道按需建立并对失败做指数退避重试，公告、图书馆与双创学分等校内服务无需手动连 VPN；
  - **信息公告**：公告列表与详情、分类订阅与关键词筛选、后台新公告定时提醒，附件支持 PDF / DOC / DOCX / XLSX / PPTX / ZIP / 图片在线预览；
  - **成绩中心**：教务成绩明细、学业概览（GPA/平均绩点）、劳动积分与**双创学分**一站式汇总与联动刷新；
  - **考试安排**：教务排考时间/地点查询与今日课表 7 天内考前倒计时条；
  - **空教室查询**：按日期、教学楼、节次与楼层多维筛选实时空闲教室；
  - **图书馆**：免登录公开馆藏检索（关键词/书名/作者/ISBN）、书目封面与各分馆架位分布详情、统一门户免密查看「我的借阅」及到期提醒；
  - **宿舍电费**：实时余量查询、历史账单与电费趋势图表、桌面电费小组件；
  - **校园公交**：校园底图、站点与公交车辆实时位置。
- **冷启动秒开与本地优先**：应用启动阶段并发预热设置、样式、壁纸与 Room 课表数据，首帧即完整课表；课表、成绩、考试、电费与双创数据均本地持久化（敏感数据加密存储）。
- **开源协议**：GNU Affero General Public License v3.0（AGPL-3.0，见 [`LICENSE`](LICENSE)），上游归属与修改声明见 [`NOTICE`](NOTICE)。

当前版本 **2.12.0（versionCode 29）**，要求 Android 8.0（API 26）及以上，提供 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三个 ABI 的独立 APK（附 `SHA256SUMS.txt`）。

## v2.12.0 更新重点

- **设置页与「关于」页焕新重构**：将统一门户通行卡迁移至设置页顶部（集成实时网络/VPN 状态与扫码登录入口），重组 4 大功能分组并解锁作息与快捷工具；重构「关于」页与仓库选择体验，并新增全屏沉浸式「龙王山气象台 · 拾光传送门」彩蛋。
- **3D 小组件陈列馆与 2×2 方正适配**：新增独立桌面小组件 3D 视觉陈列馆与 1:1 原生预览，支持 2×2 桌面小组件在不同桌面网格下自动保持方正比例。
- **课表与交互细节修复**：默认开启课表内考试叠加显示，修复底栏重复点击触发重复触感反馈的问题，并修复服务页长考试标题换行撑高卡片行高的问题。
- **资源瘦身与 Compose 稳定性**：清理 549 个未用资源与重复翻译、预览图转 WebP、Lint 警告减少 76%（0 错误）；引入 Compose 稳定性配置与 `@Immutable` 标记，拆分剩余 7 个超大文件并新增第 13 条架构守卫。

[查看 v2.12.0 发布说明与下载](https://github.com/wild0408/nanxinshiguang/releases/tag/v2.12.0)

---

## 功能一览

### 课程表与样式定制

- **今日课表与周课表**：支持单双周/自定义周次、非本周弱化展示、重叠课程角标与详情弹窗、点击顶栏「第 X 周」滚轮快速跳周、时间列显示结束时间并高亮进行中课程、关闭显示周末时按周自动展开有课周末。
- **教务课表智能同步**：导入当前学期课表时自动保留用户自定义的课程配色与备注，并在同步完成后以变更摘要弹窗展示新增 / 调整 / 移除课程。
- **外观与壁纸自定义**：5 列真实比例实时课表预览、卡片透明度 / 圆角 / 节高 / 字体缩放、自定义壁纸压暗遮罩（`0%–75%`）与高斯模糊（`0–24 dp`）；课程卡片文字基于 WCAG 相对亮度在深浅色与半透明背景下自动保持高对比可读。
- **提醒与小组件**：上课前提醒、课中勿扰模式、系统日历同步（ICS 导出）以及全套 7 个 NexioUI 风格 Android 桌面小组件（紧凑/微缩/今明双日/竖向列表课表、双形态电费、**信息公告 4×N 可滚动小组件**；其中今明双日、紧凑课表、竖向列表与信息公告均支持原生可滚动列表，信息公告支持桌面切换「我的订阅 / 全部」）。Android 16+ 支持原生 Live Update（Promoted Ongoing）与上课中 `ProgressStyle` 进度条，分钟级静默原地刷新、下课自动撤销；Android 15 及以下与穿戴兼容模式走原生 `BigTextStyle` + NexioUI 主色强调。监听设备重启、覆盖安装、时间/时区修改与精确闹钟权限变化自动恢复调度；通知设置页提供通知、精确闹钟、勿扰、后台电池优化无限制与开机自启动引导及测试通知。

### 统一身份认证与安全

- **原生表单登录 + Passkey 绑定**：本地按金智 IDS 规则加密后直连南信大统一认证（不保存明文密码），支持图形验证码点击刷新、二次身份校验原生化（自动复用内存密码）及一键切换网页 / 微信扫码兜底。
- **新设备多因素校验**：非常用设备登录时完整还原学校 `/reAuthCheck` 短信二次校验流程——自动注册并持久化 CAS 浏览器设备指纹、按路径隔离 Cookie、展示脱敏手机号与倒计时，校验通过后自动衔接信任设备确认与个人中心会话，全程在应用内完成。
- **扫码登录电脑端**：在「统一门户」页右上角拉起底部扫码弹窗，离线识别电脑端统一认证二维码，自动以本机 Passkey 完成核验并一键确认电脑端登录，支持手电筒与相册选图。
- **换机迁移**：支持将本机 Passkey 凭据导出为口令加密 JSON 文件并在新设备一键导入。

### 教务与校园服务

- **成绩中心**：整合学期成绩明细、学业概览（平均绩点、GPA、平均分）、劳动积分（官方核算与活动页实时累计分源标注）与**双创学分**（总学分、达标状态与认定明细）。
- **考试安排**：拉取教务排考数据，展示最近一场考试倒计时主卡与即将考试 / 已结束分组，并在今日课表顶部自动提示未来 7 天内的考前倒计时。
- **空教室查询**：支持今天 / 明天与滚轮日期选择、教学楼切换、五大节与楼层组合筛选及空/占矩阵展示。
- **图书馆**：支持公开馆藏分页检索、查看书目编目详情 / 封面 / 各分馆阅览室架位与可借状态，以及绑定门户后的「我的借阅」与逾期/即将到期状态提醒。
- **宿舍电费与校园公交**：宿舍电费余额、按时间正序整理的历史账单与趋势图；校园公交实时位置与站点地图。
- **校园地图**：多级瓦片底图与父瓦片回退渲染，顶部连续弹簧动效搜索胶囊与软玻璃悬浮工具、地点分类筛选与搜索联想、POI 详情面板（照片、导航、全景与空教室入口）、校内步行路线规划、我的位置与朝向光束跟随；底部非模态面板对齐官方 `BlurBottomSheet` 边缘高光、顶部随滚渐隐遮罩及跟手拖拽/甩动手势，支持半屏 ⇄ 全屏切换。
- **信息公告与附件预览**：支持官方 16 分类浏览、「我的订阅」分类/关键词聚合及后台定时新公告通知（单条 `BigTextStyle` 直达详情、多条 `InboxStyle` 直达订阅列表，发送前校验权限与渠道状态）；详情页内嵌网页渲染与一键分享；附件就地预览支持 PDF 逐页渲染、旧版 DOC 与 DOCX 段落/表格、XLSX 单元格网格、PPTX 文字大纲、ZIP 条目清单及图片，另支持系统打开与分享。
- **校园网 VPN**：路由策略统一收敛至 `CampusRoutePolicy`（覆盖公告、图书馆与双创学分，认证域与 VPN 控制器始终直连），仅在识别到校园网环境时按需建立隧道，并发请求共享同一次建链、隧道失效快速失败并按指数退避（2s → 30s 上限）重建，用户主动请求可立即重试；未就绪时自动回退直连。
- **校园一卡通**：实时余额、电子子账户、校园卡充值与宿舍电费代充、交易账单与单笔详情、消费分类占比统计，以及消费限额与校园卡挂失。
- **PU 第二课堂（PocketUni）**：独立加密会话与 AES-128-CBC 签名，支持密码/短信/扫码登录，查看学分明细、校园活动列表与详情、在线报名/取消及管理「我的活动」。
- **场馆与空间预约**：通过统一身份认证直连校园预约平台，查询开放日期与球类场地/功能室余量、仅看可约筛选、在线预约与查看签到码。
- **服务主页**：顶部实时校园网状态徽章、校园一卡通与宿舍电费双资产卡片，以及「学业与教务」「校园与出行」2×2 紧凑分组入口。

### 数据、备份与更新

- JSON 课表导入（支持弹窗内联新建课表）与导出、ICS 日历导出、WebDAV 云端配置 / 备份与二次确认恢复。
- 课表与成绩写入本地 Room 数据库，门户凭据、学业概览、劳动积分、考试安排、双创学分与电费历史使用本地加密存储，断网或学校接口波动时优先保留本地缓存。
- **应用内更新**：支持 Gitee / GitHub 双通道切换、24 小时节流自动检查、跨冷启动红点角标提醒与忽略版本；支持流式断点续传下载 APK、`SHA-256` 校验与 FileProvider 一键安装。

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

前往 [GitHub Releases](https://github.com/wild0408/nanxinshiguang/releases) 或 [Gitee Releases（国内镜像）](https://gitee.com/anonymous-001/nanxinshiguang/releases) 下载与设备 ABI 对应的 APK（主流安卓手机优先选 `arm64-v8a`）。

```powershell
adb install -r nanxinshiguang-v2.12.0-arm64-v8a-release.apk
```

- `-r` 仅适用于同包名且签名兼容的已安装版本。Debug 与 Release 使用不同证书，不能互相覆盖；如需切换签名，请先导出备份课表与通行密钥，**不要为了安装而直接卸载现有应用**。
- 本项目 Release 使用的证书 SHA-256 指纹：

```text
C6:23:57:85:44:DF:D6:12:2E:8C:37:1E:D4:55:5A:CF:90:41:1A:FD:C0:4B:92:67:CC:D7:91:6B:76:3B:AA:3D
```

---

## 构建与测试

需要 **JDK 21** 与 **Android SDK**（compileSdk 37 / minSdk 26）。

```powershell
# 调试构建
./gradlew.bat :app:assembleDebug --no-daemon --console=plain

# 单元测试
./gradlew.bat :app:testDebugUnitTest --no-daemon --console=plain

# Release 构建（需配置签名环境变量，否则回退 debug 签名）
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

## 技术栈与架构

| 方面 | 选型 |
|---|---|
| 语言与构建 | Kotlin 2.4.0、AGP 9.3.1、Gradle 版本目录（`gradle/libs.versions.toml`） |
| UI 与动效 | Jetpack Compose（Android 原生）、NexioUI、SoftGlass（Apache-2.0） |
| 架构 | 纯 Android 单模块 MVVM（ViewModel + StateFlow + `AppStartupPreloader` 并发预热） |
| 依赖注入 | Koin 4.2.2（Annotations + Compiler Plugin） |
| 持久化 | Room 3、DataStore、Wire Proto、`app/schemas/` 迁移文件 |
| 网络与扫码 | Ktor 3.5.2（CIO）、kotlinx.serialization、CameraX 1.4.2 + ZXing Core 3.5.3 |
| 校园网隧道 | 自实现 LwIP 风格用户态 TCP/IP 栈与 TLS 探测，隧道状态机（单飞建链 + 指数退避），校园网网段自动识别 |
| 文档与地图 | 系统 `PdfRenderer`、`ZipFile` 解析 OOXML、纯 Compose 瓦片渲染（多级父瓦片回退） |
| 系统集成 | WorkManager、精确闹钟、AppWidget 桌面小组件、AboutLibraries 离线许可证 |

工程目录结构（架构规范详见 [`docs/architecture.md`](docs/architecture.md)）：

- `app/src/main/kotlin/.../core/`：通用基础设施、账号会话协调、网络/校园网 VPN 隧道、本地存储、导航与公共设计系统组件
- `app/src/main/kotlin/.../feature/`：16 个按业务域划分的功能模块（`data` / `ui` / `viewmodel` 分层）
- `app/src/main/proto/`：Wire Protobuf 协议定义
- `app/src/main/res/` & `assets/`：Android 原生资源、`portal_passkey.js` 与精简版离线许可证元数据
- `app/src/test/`：239 个 JVM 单元测试（覆盖 13 条架构边界规则、账号会话、原子存储、小组件方正缩放、课表洞察、课表考试映射、校园地图教室匹配、课表/成绩/考试/空教室/双创/图书馆/一卡通/PU 第二课堂/场馆预约/公告与附件/校园地图/VPN 隧道与通知逻辑）
- `app/schemas/`：Room schema 迁移文件

---

## 隐私与安全

- 账号凭据仅用于访问用户主动使用的学校服务，登录密码仅在本地内存即时加密直连校方认证服务，绝不落盘或上传第三方。
- 课表、成绩、考试、电费与双创等数据主要保存在本地设备。
- 请勿在 Issue 或 PR 中提交真实账号、密码、通行密钥、Cookie、Token 或个人隐私数据。

---

## 开源来源与许可证

本项目是[拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule)（Apache License 2.0）的独立衍生项目，整体采用 **GNU Affero General Public License v3.0（AGPL-3.0）** 许可协议分发（见 [`LICENSE`](LICENSE) 与 [`NOTICE`](NOTICE)）；源自上游的既有部分依 Apache-2.0 保留其原版权声明与协议全文（见 [`LICENSES/Apache-2.0.txt`](LICENSES/Apache-2.0.txt)）。

- **UI 与玻璃渲染依赖**：[NexioUI](https://github.com/HaoZai000/NexioUI) 与 [SoftGlass](https://github.com/HaoZai000/SoftGlass)（Apache-2.0），已移除旧版 Material 3 / Miuix 双 UI 层及 vendored `com.kyant` 源码。
- **接口参考边界**：NUIST 学业概览、成绩、电费、劳动积分、考试安排、空教室、双创学分与图书馆的请求协议参考了公开项目 [DuoHuo/nuist-sta-app](https://github.com/DuoHuo/nuist-sta-app)（AGPL-3.0，仅作公开协议核对参考，未复制其源码，所有代码均为独立编写）。

---

## 免责声明

本项目按现状提供，不保证学校接口持续可用，也不保证教务系统、统一门户、图书馆或电费系统的响应格式长期不变。使用本项目产生的账号、数据和系统风险由使用者自行承担。

# 南信拾光

<img src="docs/images/icon.png" width="88" align="right" alt="南信拾光图标">

面向**南京信息工程大学（NUIST）**的课程表与校园信息工具；Android 为原生主端，并通过 `:shared` + `:ui-shared` 共享层提供 Desktop / iOS / HarmonyOS NEXT 同源界面。

本项目基于[拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule)二次开发。自 **v2.0.0** 起，工程全面重构为**Kotlin + NexioUI + SoftGlass** 统一设计体系，聚焦 NUIST 教务与校园服务深度集成，并持续优化冷启动、校园网 VPN、通知和本地数据体验。`v2.17.0` 围绕南信大气象特色推出服务页置顶**校园天气 Bento 小组件与专业气象观测站**（实时动态天幕 + RainViewer 降水雷达回波动画 + 日出日落太阳弧线 + 气压/湿度/能见度/紫外线/风向观测卡片），新增跨模块联动的**此刻行动智能卡**（课程 × 天气 × 出行 × 快递），全面升级**可视卡片库与布局预设/分享码**，并根治高 DPI 设备开关弹簧死循环与多 Tab 离屏毛玻璃重绘掉帧问题。

> 本项目为社区维护的非官方项目，与南京信息工程大学及其官方信息系统没有隶属或授权关系。

[![最新版本](https://img.shields.io/github/v/release/wild0408/nanxinshiguang?label=release&color=3ddc84)](https://github.com/wild0408/nanxinshiguang/releases)
[![许可证](https://img.shields.io/github/license/wild0408/nanxinshiguang)](LICENSE)
![平台](https://img.shields.io/badge/platform-Android%208.0%2B-3ddc84)

---

## 简介

- **Kotlin + NexioUI / SoftGlass 统一视觉**：原生液态玻璃底栏、悬浮渐进模糊顶栏、弹簧物理动效、原生滚轮弹窗、`BlurBottomSheet` 与连续式 SoftGlass 首次启动引导流（支持后台全量预同步与「更多选项」随时重温）；支持自定义主题色、深浅色模式与材质等级。
- **高效课程表与个性化**：今日课表与周课表、点击顶栏滚轮跳周、时间列显示结束时间与进行中课程高亮、按周自动展开有课周末、多课表与作息方案管理、课程增删改与自定义配色、壁纸背景压暗/高斯模糊实时预览、WCAG 深浅色自适应高对比课程文字、Live Update 课程提醒、勿扰模式与 Android 桌面小组件。
- **NUIST 统一门户与免密生态**：支持原生表单登录（含图形验证码、新设备短信多因素校验、CAS 设备指纹注册与 WebView 无缝兜底）并自动注册本机 Passkey 通行密钥；支持**扫码登录电脑端统一身份认证**（离线 CameraX + ZXing 扫码弹窗，扫码后免密一键确认电脑登录）；通行密钥支持口令加密导入导出换机复用。
- **完整校园服务套件**：
  - **校园天气与气象观测站**：直连 Open-Meteo 盘城校区精准坐标（32.205, 118.712）与 RainViewer 降水雷达，支持 `1×1`～`4×2` 五档服务页默认置顶天气卡与晴/夜/云/雾/雨/雪/雷暴实时动态 Canvas 天幕；点击弹出专业气象观测面板（48 小时温度/降水预报、7 天温度条、高德底图叠加可播放/暂停降水雷达回波、日出日落太阳弧线与紫外线/气压/能见度/湿度 2×2 观测卡）；
  - **此刻行动智能卡**：按当前时间实时融合「今日/明日课程 × 校园天气 × 7MA 骑行/待支付 × 待取快递 × 宿舍电费」自动推荐当下最该执行的一键快捷动作；
  - **校园一卡通**：卡余额与电子子账户、校园卡与宿舍电费原生充值、消费账单与分类占比统计、消费限额与挂失安全管理；
  - **PU 第二课堂**：独立加密会话（密码/短信/扫码登录），第二课堂学分总览与明细、校园活动详情与报名/取消、我的活动；
  - **场馆与空间预约**：直连校园预约平台，球类场地与功能室按日期查余量、仅看可约筛选、在线提交预约与签到码展示；
  - **快递取件**：本地解析快递短信与通知栏（免短信权限，支持菜鸟/微信/淘宝/拼多多/多品牌驿站与快递柜）、多厂商通知类短信权限引导、同驿站多件聚合与一键全部已取、校园地图定位驿站、桌面快递取件码微件与下拉磁贴；
  - **7MA 校园出行**：原生登录/扫码开锁/实时控车/支付宝支付、基于南信大 2.5D 高清校园地图的附近车辆标点与低电量（<30%）过滤、骑行中常驻实况通知（含临时锁车与鸣笛寻车快捷操作）、长按图标与下拉控制中心一键扫码；
  - **校园地图**：纯 Compose 绘制的南信大官方 z=1..5 高清 2.5D 瓦片底图，支持地点分类与搜索、POI 详情、校内步行路线规划、多图层叠加（7MA 车辆/实时校园公交/待取快递驿站）及远距离路线顺路找车提示；
  - **校园公交**：升级为南信大 2.5D 高清校园底图，实时展示站点与在线/离线校车位置；
  - **校园网 VPN 直连**：自动识别校园网环境，应用内隧道按需建立并对失败做指数退避重试，公告、图书馆与双创学分等校内服务无需手动连 VPN；
  - **信息公告**：公告列表与详情、分类订阅与关键词筛选、后台新公告定时提醒，附件支持 PDF / DOC / DOCX / XLSX / PPTX / ZIP / 图片在线预览；
  - **成绩中心**：教务成绩明细、学业概览（GPA/平均绩点）、劳动积分与**双创学分**一站式汇总与联动刷新；
  - **考试安排**：教务排考时间/地点查询与今日课表 7 天内考前倒计时条；
  - **空教室查询**：按日期、教学楼、节次与楼层多维筛选实时空闲教室；
  - **图书馆**：免登录公开馆藏检索（关键词/书名/作者/ISBN）、书目封面与各分馆架位分布详情、统一门户免密查看「我的借阅」及到期提醒；
  - **宿舍电费**：实时余量查询、历史账单与电费趋势图表、桌面电费小组件。
- **冷启动秒开与本地优先**：应用启动阶段并发预热设置、样式、壁纸与 Room 课表数据，首帧即完整课表；课表、成绩、考试、电费与双创数据均本地持久化（敏感数据加密存储）。
- **开源协议**：GNU Affero General Public License v3.0（AGPL-3.0，见 [`LICENSE`](LICENSE)），上游归属与修改声明见 [`NOTICE`](NOTICE)。

当前版本 **2.18.0（versionCode 36）**，要求 Android 8.0（API 26）及以上，提供 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三个 ABI 的独立 APK（附 `SHA256SUMS.txt`），并同步提供 HarmonyOS NEXT、iOS 与桌面端多平台产物。

## v2.18.0 更新重点

- **HarmonyOS NEXT 原生能力全面打通**：接入鸿蒙校园网 VPN 隧道（POSIX 回环代理 + `@kit.NetworkKit` TLS）、Share Kit 系统短信分享自动识别取件码、`@kit.PreviewKit` 应用内附件预览、`@kit.NotificationKit` 通知权限与提醒，以及 ArkUI `onBackPress` + 跨端 `BackHandler` 返回栈修复。
- **ColorOS 后台通知根治与四端课程提醒对齐**：修复 ColorOS 冷启动后台不弹通知的 4 项根因（公告 Worker 冷启动 `ensureLoaded`、ColorOS `setAlarmClock` 白名单通道、广播 `PARTIAL_WAKE_LOCK`、厂商省电/自启动 `<queries>`），并为 iOS / 鸿蒙 / 桌面端补齐未来 7 天课程与考试提醒排程及对齐版通知设置页。
- **跨端体验补齐与细节打磨**：四端统一支持自定义课表壁纸（选图/模糊/压暗）、多套/组合作息管理、WebDAV 云端备份恢复、公告内嵌网页（Android/iOS）与桌面端附件预览；服务页右上角统一改为一键进入编辑态；修复安卓课程提醒页底部悬浮按钮残缺与桌面端窗口缩放回弹异常。

[查看 v2.18.0 发布说明与下载](https://github.com/wild0408/nanxinshiguang/releases/tag/v2.18.0)

---

## 功能一览

### 课程表与样式定制

- **今日课表与周课表**：支持单双周/自定义周次、非本周弱化展示、重叠课程角标与详情弹窗、点击顶栏「第 X 周」滚轮快速跳周、时间列显示结束时间并高亮进行中课程、关闭显示周末时按周自动展开有课周末。
- **教务课表智能同步**：导入当前学期课表时自动保留用户自定义的课程配色与备注，并在同步完成后以变更摘要弹窗展示新增 / 调整 / 移除课程。
- **外观与壁纸自定义**：5 列真实比例实时课表预览、卡片透明度 / 圆角 / 节高 / 字体缩放、自定义壁纸压暗遮罩（`0%–75%`）与高斯模糊（`0–24 dp`）；课程卡片文字基于 WCAG 相对亮度在深浅色与半透明背景下自动保持高对比可读。
- **提醒与小组件**：上课前提醒、课中勿扰模式、系统日历同步（ICS 导出）以及全套 8 个 NexioUI 风格 Android 桌面小组件（紧凑/微缩/今明双日/竖向列表课表、双形态电费、**信息公告 4×N 可滚动小组件**、**快递取件码 4×2 可交互小组件**；其中今明双日、紧凑课表、竖向列表与信息公告均支持原生可滚动列表，快递小组件支持桌面一键标记已取）。Android 16+ 支持原生 Live Update（Promoted Ongoing）与上课中 `ProgressStyle` 进度条，分钟级静默原地刷新、下课自动撤销；Android 15 及以下、穿戴兼容模式与鸿蒙卓易通兼容容器自动切换标准可滑除高优先级提醒并支持非精确闹钟兜底。监听设备重启、覆盖安装、时间/时区修改与精确闹钟权限变化自动恢复调度；通知设置页提供通知、精确闹钟、勿扰、后台电池优化无限制与开机自启动引导及直发测试通知。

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
- **宿舍电费与校园公交**：宿舍电费余额、按时间正序整理的历史账单与趋势图；校园公交全面升级为南信大 2.5D 高清校园底图，实时展示站点与在线/离线校车。
- **快递取件与 7MA 出行**：快递取件支持本地短信/通知栏免短信解析、同驿站多件聚合与批量已取、桌面微件与下拉磁贴；7MA 校园出行在附近车辆弹窗集成高清 2.5D 校园地图标点、低电量（<30%）过滤、拖动搜索区域车辆与骑行中通知栏常驻实况控车。
- **校园地图**：多级瓦片底图与父瓦片回退渲染，顶部连续弹簧动效搜索胶囊与软玻璃悬浮工具、地点分类筛选与搜索联想、多图层叠加（7MA 车辆 / 实时校园公交 / 待取快递驿站）、POI 详情面板（照片、导航、全景与空教室入口）、校内步行路线规划（≥500m 自动提示顺路找车）、我的位置与朝向光束跟随；底部非模态面板对齐官方 `BlurBottomSheet` 边缘高光、顶部随滚渐隐遮罩及跟手拖拽/甩动手势，支持半屏 ⇄ 全屏切换。
- **信息公告与附件预览**：支持官方 16 分类浏览、「我的订阅」分类/关键词聚合及后台定时新公告通知（单条 `BigTextStyle` 直达详情、多条 `InboxStyle` 直达订阅列表，发送前校验权限与渠道状态）；详情页内嵌网页渲染与一键分享；附件就地预览支持 PDF 逐页渲染、旧版 DOC 与 DOCX 段落/表格、XLSX 单元格网格、PPTX 文字大纲、ZIP 条目清单及图片，另支持系统打开与分享。
- **校园网 VPN**：路由策略统一收敛至 `CampusRoutePolicy`（覆盖公告、图书馆与双创学分，认证域与 VPN 控制器始终直连），仅在识别到校园网环境时按需建立隧道，并发请求共享同一次建链、隧道失效快速失败并按指数退避（2s → 30s 上限）重建，用户主动请求可立即重试；未就绪时自动回退直连。
- **校园一卡通**：实时余额、电子子账户、校园卡充值与宿舍电费代充、交易账单与单笔详情、消费分类占比统计，以及消费限额与校园卡挂失。
- **PU 第二课堂（PocketUni）**：独立加密会话与 AES-128-CBC 签名，支持密码/短信/扫码登录，查看学分明细、校园活动列表与详情、在线报名/取消及管理「我的活动」。
- **场馆与空间预约**：通过统一身份认证直连校园预约平台，查询开放日期与球类场地/功能室余量、仅看可约筛选、在线预约与查看签到码。
- **服务主页**：支持像桌面小组件一样自由拖动排序与多比例变形的 **Bento 自由网格画布**（手机 4 列 / 平板 6～8 列），默认置顶**校园天气**与**此刻行动**智能卡，支持 `1×1`、`2×1`、`2×2`、`4×1`、`4×2`、`4×3` 自适应信息排版、可选/自定义分区标题条、4 套官方布局预设、`NXSG1:` 布局码分享/导入以及带点阵桌面舞台实时预览的分类卡片库。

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
adb install -r nanxinshiguang-v2.18.0-arm64-v8a-release.apk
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
| 语言与构建 | Kotlin 2.5.0、AGP 9.5.3、Gradle 9.9.3、版本目录（`gradle/libs.versions.toml`） |
| UI 与动效 | Jetpack Compose（Android 原生）、NexioUI、SoftGlass（Apache-2.0） |
| 架构 | KMP + Compose Multiplatform，Android 使用 MVVM（ViewModel + StateFlow + `AppStartupPreloader` 并发预热） |
| 依赖注入 | Koin 4.2.2（Annotations + Compiler Plugin） |
| 持久化 | Room 3、DataStore、Wire Proto、`app/schemas/` 迁移文件 |
| 网络与扫码 | Ktor 3.5.2（CIO）、kotlinx.serialization、CameraX 1.4.2 + ZXing Core 3.5.3 |
| 校园网隧道 | 自实现 LwIP 风格用户态 TCP/IP 栈与 TLS 探测，隧道状态机（单飞建链 + 指数退避），校园网网段自动识别 |
| 文档与地图 | 系统 `PdfRenderer`、`ZipFile` 解析 OOXML、纯 Compose 瓦片渲染（多级父瓦片回退） |
| 系统集成 | WorkManager、精确闹钟、AppWidget 桌面小组件、AboutLibraries 离线许可证 |

工程目录结构（架构规范详见 [`docs/architecture.md`](docs/architecture.md)）：

- `app/src/main/kotlin/.../core/`：通用基础设施、账号会话协调、网络/校园网 VPN 隧道、本地存储、导航与公共设计系统组件
- `app/src/main/kotlin/.../feature/`：18 个按业务域划分的功能模块（`data` / `ui` / `viewmodel` 分层）
- `app/src/main/proto/`：Wire Protobuf 协议定义
- `app/src/main/res/` & `assets/`：Android 原生资源、`portal_passkey.js` 与精简版离线许可证元数据
- `app/src/test/`：325 个 JVM 单元测试（覆盖 14 条架构边界规则、校园天气与降水雷达仓库、此刻行动规则引擎与 `NXSG1:` 布局编解码、服务页 2D Bento 布局引擎与持久化、账号会话、原子存储、小组件方正缩放、课表洞察、课表考试映射、校园地图投影与教室匹配、快递短信/通知解析与仓库、7MA 协议/地图投影/低电量过滤、课表/成绩/考试/空教室/双创/图书馆/一卡通/PU 第二课堂/场馆预约/公告与附件/校园公交/VPN 隧道与 ROM/通知逻辑）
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

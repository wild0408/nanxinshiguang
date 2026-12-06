# 服务页面与校园服务接入规范

> 适用工程：南信拾光（`com.wild0408.nanxinshiguang`，纯 Android 单模块 `:app`）  
> 上级主规范：[工程架构规范（`docs/architecture.md`）](architecture.md) —— 本文所有规则服从主规范，冲突时以主规范为准。  
> 规范用词：**必须 / 严禁** = CI 门禁或强制合入红线；**应该** = 默认要求，偏离需说明；**可以** = 可选策略。

本文规范服务聚合首页（`feature/servicehub/`）的信息架构与数据流，以及新增或维护校园服务时的标准目录、网络/VPN 接入、账号隔离缓存、状态管理、页面脚手架、代码模板与合入验收标准。

---

## 1. 标准 Feature 目录结构与 16 个业务域清单

### 1.1 统一目录布局（`feature/<service>/`）

所有校园服务**必须**按 Feature-First 垂直切片组织在 `app/src/main/kotlin/com/wild0408/nanxinshiguang/feature/<service>/` 下，顶层包目录受 `ArchitectureBoundaryTest.noLegacyTopLevelPackages` 强约束，严禁在顶层回退新建旧式 `data/`、`ui/`、`tool/` 包：

```text
app/src/main/kotlin/com/wild0408/nanxinshiguang/feature/<service>/
├── data/
│   ├── <Service>Models.kt         # 稳定业务/展示模型与协议 DTO（明确分离）
│   ├── <Service>Parser.kt         # 纯函数 HTML/JSON 解析器（纯 JVM 可测，零 IO/Context）
│   ├── <Service>Api.kt            # 或 <Service>Client.kt（走 HttpClientFactory / CampusRequest / PortalSession）
│   └── <Service>Repository.kt     # 唯一业务数据入口（涉账号数据实现 AccountScopedStore，管理缓存与错误归一化）
└── ui/
    ├── <Service>UiState.kt        # 不可变 UiState 与 sealed UiEffect（体量小可与 VM 同文件）
    ├── <Service>ViewModel.kt      # @KoinViewModel，一文件一 VM（≤300 行目标 / 450 行上限）
    ├── <Service>Screen.kt         # 二级页主壳（DocumentPageScaffold，≤400 行目标 / 600 行上限）
    └── <Service>*Components.kt    # 卡片、列表项、筛选栏、底部弹层拆分文件
```

### 1.2 全仓 16 个 `feature/<domain>/` 业务域映射

#### 服务首页露出域（服务聚合壳 + 12 个校园服务域，共 13 个域）

| 首页分组 | 服务名称 | 实际 Feature 包 | 身份认证类型 | 默认网络路由 |
|---|---|---|---|---|
| 首页聚合壳 | 服务首页 | `feature/servicehub/`（`ui/`） | 聚合门户 + 各服务本地缓存 | 仅订阅缓存 + 校园网探测 |
| 身份入口 | 统一门户 | `feature/portal/` | 统一身份认证（CAS / Passkey / 扫码） | `PortalSession` 直连（认证域严禁走隧道） |
| 资产 | 校园一卡通 | `feature/campuscard/` | 统一门户（接入 `AccountScopedStore`） | `HttpClientFactory` 直连 + 门户会话 |
| 资产 | 宿舍电费 | `feature/electricity/` | 统一门户 / 房间绑定 | `HttpClientFactory` 直连 |
| 学业与教务 | 成绩中心（含学业概览、劳动积分、双创学分） | `feature/grade/` | 统一门户（均接入 `AccountScopedStore`） | 成绩/劳动分直连；双创 `cxxf`/`cxcyjy` 走 `CampusRoutePolicy` 隧道 |
| 学业与教务 | 考试安排 | `feature/exam/` | 统一门户（接入 `AccountScopedStore`） | 门户会话直连 |
| 学业与教务 | 空教室 | `feature/classroom/` | 统一门户 | 门户会话直连 |
| 学业与教务 | PU 第二课堂 | `feature/pocketuni/` | 独立账号体系（`PocketUniRepository`） | 公网直连（独立签名 `PocketUniSigner`） |
| 校园与出行 | 校园地图 | `feature/campusmap/` | 免登录 | 公网/校内直连 + `JsonFileStore` 缓存 |
| 校园与出行 | 校园公交 | `feature/bus/` | 免登录 | 公网 Ktor CIO 直连 |
| 校园与出行 | 场馆预约 | `feature/booking/` | 统一门户 | 门户换 ticket + Ktor CIO 通信 |
| 校园与出行 | 图书馆 | `feature/library/` | 公开检索免登录 / 借阅需门户 | `elib.nuist.edu.cn` 走 `CampusRequest` 按需隧道 |
| 信息流 | 信息公告 | `feature/bulletin/` | 免登录 | `bulletin.nuist.edu.cn` 走 `CampusRequest` 按需隧道 + `JsonFileStore` 缓存 |

#### 非服务首页基础域（3 个）

| 业务域 | 实际 Feature 包 | 职责范围 |
|---|---|---|
| 课表核心 | `feature/schedule/` | 今日课表、周课表、作息管理、课程导入导出、每日一言、课表自动同步 |
| 首次引导 | `feature/onboarding/` | 首次引导流程与后台预同步（`OnboardingBackgroundSyncer`） |
| 设置与工具 | `feature/settings/` | 应用设置、外观、主题、语言、通知、课程/作息编辑、备份与 WebDAV、应用内更新、系统诊断、开源协议 |

---

## 2. 服务聚合首页（`feature/servicehub/`）规范

### 2.1 单一聚合器铁律（零 `koinInject`）

```mermaid
flowchart TD
    MAIN["MainActivity (应用回前台触发)"]
    COORD["RealtimeServiceRefreshCoordinator (core/sync/, 5分钟TTL + accountEpoch)"]
    SCREEN["ServiceScreen (feature/servicehub/ui/, 零 koinInject)"]
    OVM["ServiceOverviewViewModel (资产/学业/考试/PU/网络状态聚合)"]
    PVM["PortalAccountViewModel & BulletinViewModel (门户状态 & 公告预览)"]
    REPOS["各服务 Repository 本地缓存流"]
    NET["CampusNetworkDetector & CampusVpnGateway"]

    MAIN --> COORD
    COORD --> REPOS
    SCREEN --> OVM
    SCREEN --> PVM
    OVM --> REPOS
    OVM --> NET
```

- **`ServiceScreen` 零 `koinInject`**：`feature/servicehub/ui/ServiceScreen.kt` 仅通过 `koinViewModel()` 持有 `ServiceOverviewViewModel`、`PortalAccountViewModel` 与 `BulletinViewModel`，并通过 `collectAsStateWithLifecycle()` 收集状态。**严禁**在 `ServiceScreen`、`ServiceHubCards` 或任何子 Composable 中 `koinInject` Repository、ApiClient、VPN Gateway 或网络探测器（由 `uiLayerMustNotInjectDataOrInfraDirectly` 强约束）。
- **本地缓存优先（Local-Cache-First）**：`ServiceOverviewViewModel` 订阅 `PocketUniRepository`、`CampusCardRepository`、`ElectricityRepository`、`AcademicSummaryRepository`、`ExamScheduleRepository` 的本地缓存状态流以及 `CampusNetworkDetector` / `CampusVpnGateway` 状态流，合并输出不可变 `ServiceOverviewUiState`。`loadLocalCaches()` 仅触发本地缓存加载，首帧渲染**严禁**为填满首页磁贴而并发发起全量远程业务请求；系统网络变化时按 450ms 防抖自动重探校园网状态。
- **统一 TTL + `accountEpoch` 静默刷新（`RealtimeServiceRefreshCoordinator`）**：应用回到前台时由 `MainActivity` 调度 `core/sync/RealtimeServiceRefreshCoordinator.refreshOnAppStart()`：
  - 默认 5 分钟冷却窗口（`DEFAULT_MIN_REFRESH_INTERVAL_MS = 5 * 60 * 1000L`），配合 `refreshMutex.tryLock()` 防止重复并发刷新；
  - 顺序独立刷新校园一卡通、宿舍电费、成绩与考试安排，单源失败仅记 `AppLog.w` 并保留本地快照，绝不清空卡片；
  - 绑定 `AccountSessionCoordinator.accountEpoch`：账号切换或解绑导致 `accountEpoch` 变化时自动放弃旧账号写回并重置冷却窗口。

### 2.2 信息架构与视觉基线

服务首页（`ServiceScreen.kt` + `ServiceHubCards.kt`）遵循「**高频概览 → 可执行服务 → 信息流**」顺序组织：

1. **统一门户身份护照条（`PortalPassportCard`）**：姓名/学号/学院、绑定态、校园网与 VPN 链路状态胶囊（`CampusNetworkState.Unknown` 必须呈现中性态并提供点击重探入口，**严禁**将 `Unknown` 误标为绿色「校内直连」）；顶栏右上角在已绑定状态下提供电脑端扫码登录入口（`PortalQrScanBottomSheet`）。
2. **高频校园资产双栏卡（`CampusAssetsRow`）**：校园一卡通余额、宿舍电费余额。
3. **「学业与教务」2×2 紧凑卡（`CompactServiceGrid`）**：成绩中心、考试安排、空教室查询、PU 第二课堂。
4. **「校园与出行」2×2 紧凑卡（`CompactServiceGrid`）**：校园地图、校园公交、场馆预约、图书馆。
5. **信息公告实时预览（`BulletinPreviewCard`）**：最多展示 3 条摘要，附「全部」与「已订阅」直达入口。

布局与视觉硬要求：
- 必须使用 `core/ui/components/MainTabScaffold`，内部使用单个 `LazyColumn`，每个 `item` 提供稳定 `key`；禁止自行套用第二层 `LayerBackdrop`。
- 100% 使用 NexioUI（`Card`、`NexioText`、`SmallTitle`、`IconButton`、`NexioIcon`、主题语义色），**严禁**引入任何 `androidx.compose.material3` 组件（由 `noMaterial3ImportsInUi` 强约束）。
- 两列网格统一等宽 `Modifier.weight(1f)`，行列间距一致；奇数项末尾补等宽 `Spacer`，严禁最后一张卡片拉伸占满整行。
- 2×2 紧凑卡高度保持 88–100dp 基线一致；所有金额/学分/GPA 等摘要数值启用等宽数字（`fontFeatureSettings = "tnum"`）并限制行数。
- 首页每块摘要应覆盖完整状态分支：已配置有缓存、已配置无缓存、未配置/未登录、刷新中（保旧值）、刷新失败（保旧值+提示）、明确空数据。

---

## 3. 新服务接入八步协议

新增或重构任何校园服务时，必须按以下顺序逐项推进，**严禁**跳过契约与网络分类直接从页面写起。

### Step 1：登记服务契约（Contract）

在编码前明确并在 PR 描述或特性文档中记录：

| 契约项 | 必须明确的内容 |
|---|---|
| 业务场景 | 入口归属哪个首页分组？首页是否需要摘要、展示哪几个字段？ |
| 认证分类 | 免登录 / 统一门户（接入 `AccountScopedStore` + `DefaultAccountSessionCoordinator`）/ 独立账号？ |
| 网络与主机路由 | 公网直连 / 校内公开直连 / 校外必须走 VPN 隧道？精确 host 列表与重定向终点？ |
| 缓存与持久化 | 使用 Room 3、DataStore 还是 `JsonFileStore<T>`？是否含敏感数据需 `SecureCrypto` 加密？ |
| 错误态矩阵 | 未绑定、会话失效、空结果、业务码拒绝、校外未连隧道、断网超时各如何展示？ |
| 路由与参数 | `core/navigation/Destination` 名称、非敏感参数字段、稳定 `routeId` 与返回路径？ |
| 验证范围 | Parser fixture、Repository 账号隔离、路由单测、ViewModel/逻辑单测及真机场景清单。 |

### Step 2：定义模型与纯函数解析器（Models & Pure Parser）

- 在 `feature/<service>/data/<Service>Models.kt` 中分离协议 DTO（`@Serializable`）与面向 UI 的稳定业务快照模型。
- 在 `feature/<service>/data/<Service>Parser.kt` 中编写纯 Kotlin/JVM 解析函数：
  - 输入原始文本/JSON，输出强类型结果（`sealed interface ParseResult`），明确区分字段缺失、登录页 HTML 劫持、业务错误码与合法空数据；
  - 无法解析的金额、学分、时间**严禁**伪造成 `0.00` 或当前时间；
  - **严禁**在 Parser 内访问网络、文件、`Context` 或输出敏感日志。

### Step 3：实现协议客户端（`HttpClientFactory` / `CampusRequest` / `PortalSession`）

- **按路由分类选型**：
  - 公网或校内外均可直连的接口：通过 `core/network/HttpClientFactory.createDirectClient(...)` 创建 Ktor CIO 客户端（并在 `core/di/SharedModule.kt` 中以 `@Single` 装配复用）；
  - 经验证校外被拦截、必须按需走校园 VPN 隧道的接口：使用纯 `suspend` 的 `core/network/CampusRequest.executeWithConnection(...)`（或 `openConnection(...)`），统一消费 `CampusRoutePolicy`、`CampusNetworkDetector` 与 `CampusVpnGateway`；
  - 统一门户业务接口：复用 `feature/portal/data/PortalSession`，**严禁**在业务域自行复制 CAS 登录或抓 Cookie。
- **硬红线（全部受 `ArchitectureBoundaryTest` 强约束）**：
  - 严禁在 `core/` 或 `feature/*/data/` 中出现 `runBlocking`；
  - 严禁出现自定义 `X509TrustManager`（零 `trustAll`）；
  - 若需新增隧道 host，必须先提交校内外对比证据，按精确主机名加入 `CampusRoutePolicy.TUNNEL_HOSTS`（绝不加 `*.nuist.edu.cn` 通配，确保 `client.vpn.nuist.edu.cn` 与认证域直连），并补齐 `core/network/CampusRoutePolicyTest.kt`；
  - **严禁**向 `app/src/main/res/xml/network_security_config.xml` 添加 `<domain-config>`（否则破坏 Ktor CIO 全局 HTTPS 校验证书握手）。

### Step 4：实现仓库与账号隔离（`Repository` + `JsonFileStore<T>` + `AccountScopedStore`）

- Repository 为该业务域的**唯一数据出口**，标注 `@Single` 并通过构造器注入 `Api`/`Client`、`AppDispatchers`、`AppCoroutineScope`（及需要时的 `SecureCrypto` / `@Named("FilesDir")` / Room DAO / DataStore）。
- 整块 JSON 文档缓存使用 `core/storage/JsonFileStore<T>`（`readOrNull()` / `write()` / `delete()`）；严禁新增 `SharedPreferences`，严禁在构造器或 `init {}` 中同步读盘。
- 涉及统一门户账号数据的 Repository **必须实现 `core/account/AccountScopedStore`**，并在 `core/account/AccountSessionCoordinator.kt` 的 `DefaultAccountSessionCoordinator` 构造参数中显式登记：
  - 在 `onAccountSwitched(previousAccountId, newAccountId)` 中：同账号重绑（`previousAccountId == newAccountId`）保留缓存，跨账号切换时清理旧账号内存态与磁盘缓存并递增内部代际号；
  - 在 `onAccountUnbound()` 中：清理敏感/内存状态并递增内部代际号；
  - 刷新前记录本地代际号（或由 `RealtimeServiceRefreshCoordinator` 校验 `accountEpoch`），回写前核对未变化，防止旧请求覆盖新账号；
  - 刷新失败时保留有效本地快照，仅返回/更新错误态。
  - **注意防循环依赖**：实现 `AccountScopedStore` 的 Repository 被 `DefaultAccountSessionCoordinator` 构造注入，因此 Repository 本身不要反向注入 `AccountSessionCoordinator`。

### Step 5：编写状态机与视图模型（ViewModel + UiState + UiEffect）

- 在 `feature/<service>/ui/` 下创建 `<Service>UiState.kt` 与 `<Service>ViewModel.kt`（一文件一 VM，文件名与类名 1:1 对应，标注 `@KoinViewModel`）。
- 对外暴露只读 `val uiState: StateFlow<XxxUiState>` 与一次性副作用 `val uiEffect: Flow<XxxUiEffect>`（底层使用 `Channel(Channel.BUFFERED)`）。
- 刷新操作做好并发防重（`Mutex` 或取消旧 `Job`），搜索/筛选做 `debounce`，所有异常捕获必须放行 `CancellationException`。

### Step 6：构建 Compose 页面与子组件拆分（Screen + Sub-Components）

- 页面主壳 `<Service>Screen.kt` 必须基于 `core/ui/components/DocumentPageScaffold`，遵循 100% NexioUI + SoftGlass 规范（零 Material3，图标使用 `core/ui/components/NexioIcon`）。
- 通过 `koinViewModel()` 获取 ViewModel，使用 `collectAsStateWithLifecycle()` 收集状态，通过 `LaunchedEffect(viewModel)` 收集 `uiEffect` 处理一次性导航或 Toast。
- 严格区分 `initialLoading`、已有数据且 `refreshing`（行内轻量指示器，不盖全屏）、`requiresBinding`、`empty`、`error`（含重试按钮）状态分支。
- 文件行数接近 400 行时，按视觉区域拆分到同包组件文件，保证主 Screen 始终 ≤ 600 行硬上限。

### Step 7：接入导航与服务聚合首页

1. 在 `core/navigation/Destination.kt` 的 `Destination` 密封接口中新增目的地；带参数目的地必须重写稳定 `routeId`，且参数中**严禁**携带密码、Token、Cookie 或敏感学号。
2. 在 `core/navigation/SecondaryScreenHost.kt` 的 `when (destination)` 中显式挂载 `<Service>Screen`。
3. 若需在服务首页露出入口或摘要：
   - 在 `feature/servicehub/ui/ServiceOverviewViewModel.kt` 中订阅该 Repository 的只读缓存流；
   - 若需要应用回前台按 TTL 自动静默刷新，在 `core/sync/RealtimeServiceRefreshCoordinator.kt` 的 `DefaultRealtimeServiceRefreshCoordinator` 中追加一个 `RealtimeRefreshSource`；
   - 在 `feature/servicehub/ui/ServiceScreen.kt` 对应分组添加卡片与跳转事件，禁止内嵌业务表单或直接发起网络调用。

### Step 8：自动化测试与真机验证

- 编写四类单元测试：`Parser`（正常/缺失/登录页 HTML/空列表/错误码）、`CampusRoutePolicyTest`（若涉及 host 变更）、`Repository`（缓存优先、失败保旧、账号切换防串号）、`ViewModel`（状态机、防重、副作用）。
- 执行门禁命令并通过全部检查（含 `ArchitectureBoundaryTest` 全部 12 条强约束规则）：
  - `:app:testDebugUnitTest`
  - `:app:assembleDebug`
  - `git diff --check`
- 涉及认证、VPN 或复杂交互的服务，必须在真机验证校内 Wi-Fi、校外蜂窝、网络切换、账号切换解绑、深色模式与大字号。

---

## 4. 标准 Kotlin 接入模板（与当前仓库 API 100% 对齐）

以下模板直接对齐仓库实际包名与签名；接入时将 `Foo` / `foo` 替换为实际业务标识。

### 4.1 纯解析器模板（`feature/foo/data/FooParser.kt`）

```kotlin
package com.wild0408.nanxinshiguang.feature.foo.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface FooParseResult {
    data class Success(val snapshot: FooSnapshot) : FooParseResult
    data object SessionExpired : FooParseResult
    data class BusinessError(val code: String, val message: String) : FooParseResult
    data class Malformed(val reason: String) : FooParseResult
}

internal object FooParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** 纯函数解析：零网络、零文件、零 Android Context、零敏感日志。 */
    fun parse(raw: String, fetchedAtMillis: Long): FooParseResult {
        if (raw.isBlank()) return FooParseResult.Malformed("empty_body")
        if (raw.contains("authserver", ignoreCase = true) && raw.contains("<form", ignoreCase = true)) {
            return FooParseResult.SessionExpired
        }
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return FooParseResult.Malformed("invalid_json")

        val code = root["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (code != "0" && code != "200") {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            return FooParseResult.BusinessError(code = code, message = msg)
        }

        val items = root["data"]?.jsonArray?.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            FooItem(id = id, title = title)
        } ?: return FooParseResult.Malformed("missing_data_array")

        return FooParseResult.Success(
            FooSnapshot(items = items, updatedAtMillis = fetchedAtMillis),
        )
    }
}
```

### 4.2 仓库模板（`feature/foo/data/FooRepository.kt`，实现 `AccountScopedStore` + `JsonFileStore<T>`）

> 说明：新建的统一门户作用域仓库同步在 `core/account/AccountSessionCoordinator.kt` 的 `DefaultAccountSessionCoordinator` 构造参数中注册，无需反向注入 `AccountSessionCoordinator`，保证 DI 依赖图为严格 DAG。

```kotlin
package com.wild0408.nanxinshiguang.feature.foo.data

import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Path
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import java.io.File
import java.util.concurrent.atomic.AtomicLong

sealed interface FooRefreshResult {
    data class Success(val snapshot: FooSnapshot) : FooRefreshResult
    data object RequiresBinding : FooRefreshResult
    data class Failure(val errorCode: String, val userMessage: String) : FooRefreshResult
}

@Single
class FooRepository(
    private val api: FooApi,
    @Named("FilesDir") private val filesDir: Path,
    private val dispatchers: AppDispatchers,
    appScope: AppCoroutineScope,
) : AccountScopedStore {

    override val storeName: String = "FooRepository"

    private val cacheStore = JsonFileStore(
        fileProvider = { File(filesDir.toFile(), "foo_cache_v1.json") },
        serializer = FooSnapshot.serializer(),
        dispatchers = dispatchers,
        logTag = TAG,
    )

    private val refreshMutex = Mutex()
    private val sessionGeneration = AtomicLong(0L)
    private val _cachedSnapshot = MutableStateFlow<FooSnapshot?>(null)

    /** 供详情页 VM 与 ServiceOverviewViewModel 只读订阅（零构造器同步 I/O）。 */
    val cachedSnapshot: StateFlow<FooSnapshot?> = _cachedSnapshot.asStateFlow()

    init {
        appScope.launch(dispatchers.io) {
            val startGen = sessionGeneration.get()
            val cached = cacheStore.readOrNull()
            if (sessionGeneration.get() == startGen && _cachedSnapshot.value == null) {
                _cachedSnapshot.value = cached
            }
        }
    }

    suspend fun refresh(): FooRefreshResult = refreshMutex.withLock {
        val startGen = sessionGeneration.get()
        withContext(dispatchers.io) {
            try {
                val raw = api.fetchRaw()
                when (val parsed = FooParser.parse(raw, System.currentTimeMillis())) {
                    is FooParseResult.Success -> {
                        // 防止账号切换/解绑后旧请求回写覆盖新会话状态
                        if (sessionGeneration.get() != startGen) {
                            return@withContext FooRefreshResult.RequiresBinding
                        }
                        cacheStore.write(parsed.snapshot)
                        _cachedSnapshot.value = parsed.snapshot
                        FooRefreshResult.Success(parsed.snapshot)
                    }
                    FooParseResult.SessionExpired -> FooRefreshResult.RequiresBinding
                    is FooParseResult.BusinessError -> {
                        AppLog.w(TAG, "refresh business_error code=${parsed.code}")
                        FooRefreshResult.Failure(parsed.code, parsed.message.ifBlank { "服务暂时不可用" })
                    }
                    is FooParseResult.Malformed -> {
                        AppLog.w(TAG, "refresh malformed reason=${parsed.reason}")
                        FooRefreshResult.Failure("malformed", "数据格式异常，请稍后重试")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "refresh network_error type=${e::class.simpleName}")
                FooRefreshResult.Failure("network", "网络连接失败，已保留本地缓存")
            }
        }
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        sessionGeneration.incrementAndGet()
        refreshMutex.withLock {
            _cachedSnapshot.value = null
            cacheStore.delete()
        }
    }

    override suspend fun onAccountUnbound() {
        sessionGeneration.incrementAndGet()
        refreshMutex.withLock {
            _cachedSnapshot.value = null
            cacheStore.delete()
        }
    }

    private companion object {
        const val TAG = "FooRepository"
    }
}
```

### 4.3 状态与 ViewModel 模板（`feature/foo/ui/FooUiState.kt` + `FooViewModel.kt`）

```kotlin
package com.wild0408.nanxinshiguang.feature.foo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.foo.data.FooRefreshResult
import com.wild0408.nanxinshiguang.feature.foo.data.FooRepository
import com.wild0408.nanxinshiguang.feature.foo.data.FooSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

data class FooUiState(
    val snapshot: FooSnapshot? = null,
    val initialLoading: Boolean = true,
    val refreshing: Boolean = false,
    val requiresBinding: Boolean = false,
    val errorMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = !initialLoading && !requiresBinding && errorMessage == null && snapshot?.items.isNullOrEmpty()
}

sealed interface FooUiEffect {
    data class ShowMessage(val message: String) : FooUiEffect
    data object NavigateToPortalBind : FooUiEffect
}

@KoinViewModel
class FooViewModel(
    private val repository: FooRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FooUiState())
    val uiState: StateFlow<FooUiState> = _uiState.asStateFlow()

    private val _uiEffect = Channel<FooUiEffect>(Channel.BUFFERED)
    val uiEffect: Flow<FooUiEffect> = _uiEffect.receiveAsFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            repository.cachedSnapshot.collect { cached ->
                _uiState.update { state ->
                    state.copy(
                        snapshot = cached,
                        initialLoading = if (cached != null) false else state.initialLoading,
                    )
                }
            }
        }
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val hasCache = _uiState.value.snapshot != null
            _uiState.update {
                it.copy(
                    initialLoading = !hasCache,
                    refreshing = hasCache,
                    requiresBinding = false,
                    errorMessage = null,
                )
            }
            when (val result = repository.refresh()) {
                is FooRefreshResult.Success -> {
                    _uiState.update {
                        it.copy(
                            snapshot = result.snapshot,
                            initialLoading = false,
                            refreshing = false,
                            errorMessage = null,
                        )
                    }
                }
                FooRefreshResult.RequiresBinding -> {
                    _uiState.update {
                        it.copy(initialLoading = false, refreshing = false, requiresBinding = true)
                    }
                }
                is FooRefreshResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            initialLoading = false,
                            refreshing = false,
                            errorMessage = if (it.snapshot == null) result.userMessage else null,
                        )
                    }
                    if (_uiState.value.snapshot != null) {
                        _uiEffect.trySend(FooUiEffect.ShowMessage(result.userMessage))
                    }
                }
            }
        }
    }

    fun onBindClick() {
        _uiEffect.trySend(FooUiEffect.NavigateToPortalBind)
    }
}
```

### 4.4 Compose 二级页模板（`feature/foo/ui/FooScreen.kt`，100% NexioUI + `DocumentPageScaffold`）

```kotlin
package com.wild0408.nanxinshiguang.feature.foo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FooScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: FooViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is FooUiEffect.ShowMessage -> onShowToast(effect.message)
                FooUiEffect.NavigateToPortalBind -> onNavigate(Destination.PortalBind)
            }
        }
    }

    DocumentPageScaffold(
        title = "服务名称",
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = paddingValues,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                state.initialLoading -> item(key = "loading") {
                    // 展示骨架或加载卡片
                }
                state.requiresBinding -> item(key = "requires_binding") {
                    // 展示未绑定引导卡，点击触发 viewModel.onBindClick()
                }
                state.errorMessage != null && state.snapshot == null -> item(key = "error") {
                    // 展示错误原因与重试按钮，点击触发 viewModel.refresh()
                }
                state.isEmpty -> item(key = "empty") {
                    // 展示明确空态（严禁与错误态混淆）
                }
                else -> {
                    if (state.refreshing) {
                        item(key = "inline_refresh") {
                            // 行内轻量刷新提示，不遮挡已有缓存内容
                        }
                    }
                    items(
                        items = state.snapshot?.items.orEmpty(),
                        key = { it.id },
                    ) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            NexioText(
                                text = item.title,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
```

---

## 5. 安全、隐私、TLS/VPN 与 PR 合入验收清单

### 5.1 安全与隐私硬红线

1. **TLS 零降级**：严禁出现 `X509TrustManager`（`noTrustAllX509TrustManager`）、宽松 `HostnameVerifier` 或在 `network_security_config.xml` 新增 `<domain-config>`（`networkSecurityConfigMustNotHaveDomainConfig`）。
2. **VPN 路由防死锁**：新增校内服务必须以精确 host 登记到 `CampusRoutePolicy.TUNNEL_HOSTS`，绝不通配 `*.nuist.edu.cn`；VPN 控制器 `client.vpn.nuist.edu.cn` 与所有认证域始终直连。
3. **日志零脱敏泄漏**：全量使用 `core/common/AppLog`，严禁 `android.util.Log`（`noDirectAndroidUtilLogOutsideAppLog`）；严禁打印真实学号、密码、Cookie、Token、Passkey、完整跳转 URL、完整响应体及个人成绩/账单明细。
4. **凭据与缓存隔离**：高敏凭据必须经 `core/storage/SecureCrypto` 加密落盘；所有统一门户作用域 Repository 必须实现 `AccountScopedStore` 并在 `DefaultAccountSessionCoordinator` 注册，刷新链路通过 `accountEpoch` 或会话代际防止串号。

### 5.2 PR 合入前 Checklist（对齐 `ArchitectureBoundaryTest` 12 条强约束）

**自动化门禁（由 `ArchitectureBoundaryTest` 12 条零违例规则与 CI 强制校验）：**
- [ ] 新服务完整归档在 `feature/<service>/{data,ui}` 下，顶层包目录保持严格四分（`core`/`feature`/`service`/`widget`），无 `*.android.kt` 后缀文件。
- [ ] `ServiceScreen` 及所有 `*Screen.kt` 零 `koinInject` 数据/基础设施类型、零 `androidx.compose.material3.*` 导入，图标统一使用 `NexioIcon` / NexioUI 图标。
- [ ] `core/` 与 `feature/*/data/` 零 `GlobalContext.get()` / `KoinPlatform.getKoin()`、零 Compose/`widget.*`/`ui.*` 依赖、核心非 UI 层零 `ViewModel` 依赖。
- [ ] 网络与核心数据层零 `runBlocking`、全仓零 `X509TrustManager`、`network_security_config.xml` 无 `<domain-config>`。
- [ ] 持久化零构造器同步磁盘 I/O、`core/` 与 `feature/*/data/` 零 `SharedPreferences`、全仓除 `AppLog` 外零 `android.util.Log`。
- [ ] 一文件一 ViewModel 且文件名匹配类名；Screen ≤ 600 行（目标 ≤ 400 行），ViewModel ≤ 450 行（目标 ≤ 300 行）。
- [ ] `:app:testDebugUnitTest`、`:app:assembleDebug`、`git diff --check` 全部通过。

**人工评审与体验验收：**
- [ ] `ServiceOverviewViewModel` 仅订阅本地缓存流，首帧无并发远程 fan-out；前台静默刷新统一经 `core/sync/RealtimeServiceRefreshCoordinator`（5 分钟 TTL + `accountEpoch`）节流治理。
- [ ] 页面清晰区分首载、带旧值刷新、未登录/未绑定、空数据与错误态；刷新失败不丢弃有效本地缓存。
- [ ] 账号切换/解绑后 `AccountScopedStore.onAccountSwitched` / `onAccountUnbound` 与 `accountEpoch` 生效，同账号重绑保留缓存、跨账号切换零残留。
- [ ] 已补齐 Parser、Repository、ViewModel 及（如涉及）`CampusRoutePolicyTest` 自动化测试；真机已验证校内/校外切换、深色模式、大字号与 TalkBack 语义。

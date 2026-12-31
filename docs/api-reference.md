# 南信拾光接口与协议参考文档

> 本文档整理自南信拾光（`v2.20.1`）跨平台共享层（`:shared`）与 Android 宿主层（`:app`）的实际网络客户端实现，涵盖统一身份认证、校园 VPN 隧道、教务、一卡通/电费、图书馆、场馆预约、公告、地图、公交及第三方独立服务。
>
> **声明**：本文档仅供本项目开发、调试与多端协议对齐使用，不代表南京信息工程大学官方接口文档；接口行为可能随学校系统升级而变化。

---

## 1. 网络路由与 VPN 隧道策略

所有校园域名均由统一策略模块控制（Android：`CampusRoutePolicy` / `CampusRequest`；跨平台：`CampusVpnRoutePolicy` / `CampusVpnHttpRoute` / `CampusVpnEngine`）：

```mermaid
flowchart TD
    Req["发起校园请求"] --> CheckBoot{"authserver 或 client.vpn?"}
    CheckBoot -- 是 --> DirectAlways["强制直连（防止 CAS 与 VPN 建链死锁）"]
    CheckBoot -- 否 --> CheckWL{"白名单内网域?<br/>bulletin / elib / cxxf / cxcyjy"}
    CheckWL -- 是 --> Probe{"校园网探测<br/>BulletinDetailCampusProbe"}
    Probe -- 校内 --> DirectFast["直连（失败则刷新探测并切隧道）"]
    Probe -- 校外 --> Tunnel["走本地 HTTP CONNECT 代理 → 校园 VPN 隧道"]
    CheckWL -- 否 --> BizDirect["普通校园业务域（如 jwxt / i / icard）<br/>优先直连（connectTimeout = 8s）"]
    BizDirect -- 成功 --> Done["返回响应"]
    BizDirect -- 超时/连不上 --> Fallback["校外自动降级走校园 VPN 隧道重试<br/>并记忆该域名 10 分钟"]
```

### 路由域名分类

| 分类 | 域名 | 路由策略 |
|---|---|---|
| **强制直连（引导域）** | `authserver.nuist.edu.cn`、`client.vpn.nuist.edu.cn` | 始终直连，禁止走隧道（避免死锁） |
| **内网白名单域** | `bulletin.nuist.edu.cn`、`elib.nuist.edu.cn`、`cxxf.nuist.edu.cn`、`cxcyjy.nuist.edu.cn` | 校内直连；校外默认走 VPN 隧道 |
| **业务兜底域** | `jwxt.nuist.edu.cn`、`i.nuist.edu.cn`、`icard.nuist.edu.cn`、`labor.nuist.edu.cn`、`meeting.nuist.edu.cn` 等 `*.nuist.edu.cn` | 优先直连（8s 建链超时）；校外直连失败自动降级走 VPN 隧道并缓存 10 分钟 |
| **公网独立服务** | `apis.pocketuni.net`、`newmapi.7mate.cn`、`www.ns-res.cn:8080`、`map.nuist.edu.cn`、`api.open-meteo.com`、`api.rainviewer.com`、`v1.hitokoto.cn` | 始终直连 |

### 校内外网络探测机制

- 源码：`BulletinDetailCampusProbe.kt` / `CampusNetworkDetector.kt`
- 流程：
  1. 请求列表页 `GET https://bulletin.nuist.edu.cn/jxks.htm` 提取一条真实公告详情链接（不硬编码文章 ID）。
  2. 以 `followRedirects = false` 请求该详情链接：
     - `Location` 包含 `/system/resource/code/auth/auth.htm` → **校外网（OffCampus）**
     - 返回 `200..399` 且未跳转认证页 → **校内网（OnCampus）**
     - 其余异常或 404 → **未知（Unknown）**

---

## 2. 统一身份认证（CAS / 金智 IDS & Passkey）

- **基础地址**：`https://authserver.nuist.edu.cn`
- **源码**：`shared/.../feature/portal/data/KtorPortalNativeBinder.kt`、`KtorPortalSession.kt`、`PortalAuthCrypto.kt`、`PortalQrHelper.kt`

### 2.1 原生登录初始化与验证码

| 接口 | 方法 | 说明与关键参数 |
|---|---|---|
| `/authserver/login` | `GET` | 拉取登录页 HTML，解析表单隐藏字段 `execution`、`lt`、`pwdEncryptSalt` |
| `/authserver/bfp/info?bfp={md5}&_={ts}` | `GET` | 注册 32 位大写 MD5 设备指纹，获取服务端 `MULTIFACTOR_BROWSER_FINGERPRINT` Cookie |
| `/authserver/checkNeedCaptcha.htl?username={u}&_={ts}` | `GET` | 返回 JSON `{"isNeed": true/false}` |
| `/authserver/getCaptcha.htl?{ts}` | `GET` | 返回图形验证码图片字节流 |

### 2.2 三合一原生登录提交（`POST /authserver/login`）

所有登录方式统一提交至 `/authserver/login`（`application/x-www-form-urlencoded`），均携带 `lt`、`execution`、`dllt=generalLogin`、`_eventId=submit`、`rmShown=1`：

| 登录方式 | `cllt` 值 | 特有表单字段 | 辅助前置接口 |
|---|---|---|---|
| **账号密码登录** | `userNameLogin` | `username`、`password`（AES-128-CBC 加密）、`captcha` | 密码加密：`random64 + rawPwd`，PKCS7 填充，Key=`pwdEncryptSalt`，IV=`random16`，Base64 编码 |
| **短信验证码登录** | `dynamicLogin` | `username`（手机号或学号）、`dynamicCode`、`captcha` | `POST /authserver/dynamicCode/getDynamicCode.htl`（表单：`mobile`, `captcha`） |
| **扫码登录** | `qrLogin` | `uuid`（URL 附 `?display=qrLogin`） | 1. `GET /authserver/qrCode/getToken?ts={ts}` 获取 `uuid`<br>2. `GET /authserver/qrCode/getCode?uuid={uuid}` 拉取二维码图片<br>3. 轮询 `GET /authserver/qrCode/getStatus.htl?ts={ts}&uuid={uuid}`：`0`=等待、`2`=已扫待确认、`1`=已确认、`3`=已过期 |

### 2.3 新设备多因素校验（`/authserver/reAuthCheck/`）

登录命中 `/authserver/reAuthCheck/` 跳转时进入多因素流程：

| 接口 | 方法 | 说明 |
|---|---|---|
| `/authserver/dynamicCode/getDynamicCodeByReauth.do` | `POST` | 下发多因素短信，参数：`userName`、`authCodeTypeName` |
| `/authserver/reAuthCheck/reAuthSubmit.do` | `POST` | 提交短信动态码，参数：`isMultifactor=true`、`service`、`reAuthType`、`userName`、`dynamicCode`、`skipTmpReAuth`（是否信任设备）；返回 `code == "reAuth_success"` |

### 2.4 Passkey（FIDO2 / WebAuthn）注册与无感登录

登录拿到 `CASTGC` 后进入个人中心自动注册本机 ECDSA P-256 Passkey（不持久化明文密码）：

| 接口 | 方法 | 说明 |
|---|---|---|
| `/personalInfo/common/isUserRecheckNecessary` | `GET` | 检查安全页是否要求二次图形验证（`code == "0"` 表示免二次验证） |
| `/personalInfo/captcha/checkCode?data={ts}` | `GET` | 二次验证图形动态码图片 |
| `/personalInfo/common/recheckUserInfo` | `POST` | 提交二次验证（JSON：`reauthType="password"`, `password` 用 `WIS_PER_ENC` Cookie 加密, `captcha`, `n`） |
| `/personalInfo/accountSecurity/startRegister` | `POST` | 获取 WebAuthn `requestId`、`rp.id`、`challenge` |
| `/personalInfo/accountSecurity/finishRegister` | `POST` | 提交本地签发的 `attestationObject` + `clientDataJSON`，返回 `userId` 与 `anonbiometricsd` |
| `/authserver/startAssertion` | `POST` | 日常无感登录：发起 FIDO2 断言挑战，随后用 `cllt=fidoLogin` 提交签名至 `/authserver/login` |

### 2.5 本机扫码确认电脑端登录

| 接口 | 方法 | 说明 |
|---|---|---|
| `/authserver/qrCode/qrCodeLogin.do?uuid={uuid}` | `GET` | 解析待确认页上下文与确认 Action |
| `/authserver/qrCode/qrCodeConfirmLogin.do` | `POST` | 携带当前有效 CAS 会话确认登录，返回 JSON `res == "1"` 表示成功 |

### 2.6 各校园业务子系统 CAS Service 换票入口

登录 `authserver` 时附加 `?service={urlencode(target)}` 完成免密单点登录：

| 业务模块 | CAS Service URL |
|---|---|
| 教务系统（JWXT） | `https://jwxt.nuist.edu.cn/jwapp/sys/emaphome/portal/index.do` |
| 统一信息门户（i.nuist） | `https://i.nuist.edu.cn/login` |
| 校园一卡通 & 宿舍电费 | `https://icard.nuist.edu.cn/berserker-auth/cas/callback/wisedu?redirectUrl=https%3A%2F%2Ficard.nuist.edu.cn%2Fplat-pc%2F%3Fname%3DloginTransit` |
| 图书馆 OPAC | `https://elib.nuist.edu.cn:443/meta-local/opac/cas/rosetta` |
| 劳动教育系统 | `https://Labor.nuist.edu.cn/UnifiedAuth/CASLogin` |
| 双创平台（换票跳板） | `https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin` |
| 场馆与空间预约 | `http://meeting.nuist.edu.cn/wechat/bookingPortal/portal.html`（严禁访问 `/`） |
| 校园网 VPN 控制器 | `https://client.vpn.nuist.edu.cn/enlink/api/client/callback/cas` |

---

## 3. 校园网 VPN 隧道（EnLink）

- **控制器地址**：`https://client.vpn.nuist.edu.cn`
- **源码**：`shared/.../core/vpn/VpnAuthClient.kt`、`VpnTunnel.kt`、`CampusVpnGateway.kt`

| 接口 | 方法 | 说明 |
|---|---|---|
| `/enlink/api/client/callback/cas` | `GET` | 经 CAS 换票获取控制器会话 Cookie（`clientInfo`、`ENSSESSIONID`） |
| `/enlink/api/client/user/terminal/rules/{uid}` | `GET` | 拉取服务端分配的接入节点 IP/端口与内网路由规则 |

建链保护机制：
- TLS 握手期间强制启用 `soTimeout`（3–15s），握手成功后恢复流式超时；对 IP 字面量禁用 `SNIHostName`；
- HarmonyOS NEXT 侧（`OhosVpnTlsBridge.ets`）建链前先通过 `connection.getAddressesByName(host)` 解析 IPv4 并附加 12s 连接超时；
- `CampusVpnGateway.ensureReady()` 统一包裹 18s `withTimeout` 防止永久锁死在 `Connecting` 状态。

---

## 4. 教务系统（`jwxt.nuist.edu.cn`）

- **基础地址**：`https://jwxt.nuist.edu.cn`
- **鉴权**：CAS 换票后的 Cookie 会话（需先访问对应模块的 `*default/index.do` 初始化子应用会话）
- **源码**：`shared/.../feature/portal/data/KtorPortalSession.kt`、`app/.../feature/portal/data/PortalAcademicFetcher.kt`

| 功能 | 入口初始化（GET） | 数据接口（POST Form） |
|---|---|---|
| 当前学年学期 | `/jwapp/sys/wdkb/*default/index.do?EMAP_LANG=zh` | `/jwapp/sys/wdkb/modules/jshkcb/dqxnxq.do` |
| 个人课表查询 | 同上 | `/jwapp/sys/wdkb/modules/xskcb/cxxszhxqkb.do`（参数：`XNXQDM`） |
| 作息节次时间 | 同上 | `/jwapp/sys/wdkb/modules/jshkcb/jc.do`、`/jwapp/sys/wdkb/modules/jshkcb/cxjcs.do` |
| 成绩查询 | `/jwapp/sys/cjcx/*default/index.do?EMAP_LANG=zh` | `/jwapp/sys/cjcx/modules/cjcx/xscjcx.do`（支持分页与 `*order=-XNXQDM`） |
| 考试安排 | `/jwapp/sys/studentWdksapApp/*default/index.do` | `/jwapp/sys/studentWdksapApp/WdksapController/cxxsksap.do` |
| 空闲教室 | `/jwapp/sys/kxjas/*default/index.do?EMAP_LANG=zh` | `/jwapp/sys/kxjas/modules/kxjas/{action}.do`（教学楼、日期、节次筛选） |

---

## 5. 个人门户、劳动积分与双创学分

| 服务 | 接口 | 方法 | 说明 |
|---|---|---|---|
| 统一信息门户 | `https://i.nuist.edu.cn/getLoginUserAndGuest?_t={rand}` | `GET` | 获取当前登录用户姓名、学号、学院等资料 |
| 统一信息门户 | `https://i.nuist.edu.cn/cus/jxmh/czjl?xh=` | `GET` | 学业概览 / 成绩统计摘要 |
| 劳动教育 | `https://labor.nuist.edu.cn/{path}` | `GET` | 劳动积分与实践明细（CAS 登录后直取） |
| 双创平台 | `https://cxcyjy.nuist.edu.cn/pt/...` → `https://cxxf.nuist.edu.cn/XueFen` | `GET`/`POST` | 经 `cxcyjy` 换票跳转至 `cxxf` 获取双创学分（校外需走 VPN 隧道） |

---

## 6. 校园一卡通 & 宿舍电费（`icard.nuist.edu.cn`）

- **基础地址**：`https://icard.nuist.edu.cn`
- **鉴权**：一卡通与宿舍电费**共享统一 `synjones-auth` Bearer 令牌**（CAS 回调获取 `synjones-auth` JWT，或经 `/berserker-auth/oauth/token` 换取）；若 302 跳转泄漏内网明文地址（如 `http://172.16.x.x:60021/cas/callback/wisedu`），传输层自动重写为 `https://icard.nuist.edu.cn/berserker-auth/...`。
- **源码**：`shared/.../feature/campuscard/data/CampusCardApi.kt`、`shared/.../feature/electricity/data/ElectricityApi.kt`

### 6.1 校园一卡通

| 接口 | 方法 | 说明 |
|---|---|---|
| `/berserker-app/ykt/tsm/getCampusCards` | `GET` | 获取校园卡基础信息、余额、电子子账户与卡状态 |
| `/berserker-app/ykt/tsm/queryCard` | `GET` | 查询卡片详情与消费限额 |
| `/berserker-search/search/turnoverType` | `GET` | 消费流水分类字典 |
| `/berserker-search/search/personal/turnover` | `GET` | 分页查询消费账单流水 |
| `/berserker-search/statistics/turnover/count` | `GET` | 账单统计次数 |
| `/berserker-search/statistics/turnover/sum/user` | `GET` | 用户消费总额统计 |
| `/berserker-search/statistics/turnover` | `GET` | 按分类占比统计 |
| `/berserker-secure/keyboard?type=Number&order=1` | `GET` | 获取安全数字键盘映射（用于挂失/解挂/改限额密码加密） |
| `/berserker-app/ykt/tsm/lostCard` | `POST` | 校园卡挂失 |
| `/berserker-app/ykt/tsm/unlostCard` | `POST` | 校园卡解挂 |
| `/berserker-app/ykt/tsm/payLimiteModify` | `POST` | 修改单笔/日累计消费限额 |

### 6.2 宿舍电费

| 接口 | 方法 | 说明 |
|---|---|---|
| `/berserker-auth/oauth/token` | `POST` | 令牌校验/刷新 |
| `/charge/feeitem/getThirdData` | `POST` | 查询宿舍实时剩余电量、余额及楼栋/房间配置数据 |

---

## 7. 图书馆 OPAC（`elib.nuist.edu.cn`）

- **基础地址**：`https://elib.nuist.edu.cn/meta-local/opac`（校外需走 VPN 隧道）
- **源码**：`shared/.../feature/library/data/KtorLibraryClient.kt`、`KtorPortalSession.kt`

| 接口 | 方法 | 鉴权 | 说明 |
|---|---|---|---|
| `/meta-local/opac/search/` | `POST` | 公开免登录 | 馆藏检索（JSON Body：关键词、检索字段、页码、每页条数） |
| `/meta-local/opac/search/extend3?coversOnly=true` | `POST` | 公开免登录 | 批量并发查询图书封面 URL（协议相对链接 `//...` 自动补全为 `https://`） |
| `/meta-local/opac/bibs/{bibId}/{section}` | `GET` | 公开免登录 | 获取书目详情与各分馆馆藏架位、在馆可借状态 |
| `/meta-local/opac/users/loans?page={p}&pageSize=20` | `GET` | CAS 登录 | 查询「我的借阅」与应还日期 |

---

## 8. 场馆与空间预约（`meeting.nuist.edu.cn`）

- **CAS 入口**：`http://meeting.nuist.edu.cn/wechat/bookingPortal/portal.html`（固定入口换票获取会话 Cookie）
- **API 基础地址**：`http://meeting.nuist.edu.cn/api/v2/appBookGeneral`
- **源码**：`shared/.../feature/booking/data/CampusBookingClient.kt`

| 接口（相对 `API_BASE_URL`） | 方法 | 说明 |
|---|---|---|
| `/user/getLoginUser` | `GET` | 获取当前预约用户信息 |
| `/event/detail` | `POST` | 获取场馆/活动预约详情（`{"id": eventId}`） |
| `/rule/instances/list` | `POST` | 查询预约规则（`categoryCode`, `eventId`） |
| `/date/visible/searchByEvent` | `POST` | 获取可预约日期列表（`eventId`） |
| `/date/slot/searchByDate` | `POST` | 查询球类场地按日期的时段余量（`eventId`, `date`） |
| `/resource/list` | `POST` | 分页查询功能室/空间资源余量（`eventId`, `bookDate`, `pager`） |
| `/book/afterConfirm` | `POST` | 提交场馆/空间预约订单 |
| `/book/mine` 等个人记录接口 | `POST` | 查询「我的预约」、签到码与取消预约 |

---

## 9. 信息公告（`bulletin.nuist.edu.cn`）

- **基础地址**：`https://bulletin.nuist.edu.cn/`（详情页校外需走 VPN 隧道）
- **源码**：`shared/.../feature/bulletin/data/BulletinPublicClient.kt`、`BulletinDetailParser.kt`
- **方式**：纯 Kotlin HTML 解析（无 JSON API），覆盖官方 16 个公开分类（如教学考试 `jxks.htm` 等），自动将内联 `http://` 链接规范化为 `https://`，支持 PDF / Office / ZIP / 图片附件直链下载与就地预览。

---

## 10. 校园地图与实时校园公交

### 10.1 官方 2.5D 校园地图（`map.nuist.edu.cn`）

- **源码**：`shared/.../feature/campusmap/data/CampusMapClient.kt`、`CampusMapModels.kt`
- **说明**：公开免登录，请求需携带 `Referer: https://map.nuist.edu.cn/`。

| 接口 | 方法 | 说明 |
|---|---|---|
| `/apis/gis_poi_list` | `GET` | 获取全校 POI 分类与地标坐标列表 |
| `/GetRoute?type=walk&...` | `GET` | 校内两点步行路径规划 |
| `/langlat2xy?lng={lng}&lat={lat}` | `GET` | 经纬度转校园 2.5D 平面坐标 |
| 瓦片地址（`z=1..5`） | `GET` | 2.5D 高清校园瓦片底图 |

### 10.2 实时校园公交（`www.ns-res.cn:8080`）

- **主备地址**：`http://www.ns-res.cn:8080`（备选 IP：`http://47.96.16.23:8080`）
- **源码**：`shared/.../feature/bus/data/BusRepository.kt`

| 接口 | 方法 | 说明 |
|---|---|---|
| `/StandardApiAction_login.action` | `GET` | 获取车辆定位平台会话 `jsession` |
| `/StandardApiAction_getDeviceStatus.action` | `GET` | 轮询全部校车实时经纬度、在线状态、车速与航向角（`hx`） |

---

## 11. 第三方独立生态服务

### 11.1 PU 第二课堂（`apis.pocketuni.net`）

- **基础地址**：`https://apis.pocketuni.net`（`Origin: https://class.pocketuni.net`，独立认证，不走校园 VPN）
- **源码**：`shared/.../feature/pocketuni/data/PocketUniClient.kt`

| 模块 | 接口 | 方法 | 说明 |
|---|---|---|---|
| 认证 | `/uc/user/login` | `POST` | 密码登录（`userName`, `password`, `sid`, `device="pc"`）或短信登录（附加 `type=8`, `phone`, `code`） |
| 认证 | `/uc/active/verification/code` | `POST` | 发送登录短信验证码（`phone`, `codeType=0`） |
| 认证 | `/uc/user/qrcode` / `/uc/user/qrnotify` | `GET` | 获取登录二维码与轮询扫码状态 |
| 用户 | `/uc/user/infocurr` | `GET` | 获取当前登录学生资料 |
| 学分 | `/apis/credit/index`、`/apis/credit/activity`、`/apis/credit/activityList` | `POST`/`GET` | 第二课堂总学分、分类汇总与活动学分记录 |
| 申请 | `/apis/credit/apply`、`/apis/credit/applyList` | `POST`/`GET` | 学分申请与申请明细列表 |
| 活动 | `/apis/activity/list`、`/apis/activity/myList`、`/apis/activity/info` | `POST`/`GET` | 活动广场、我的活动与活动详情 |
| 报名 | `/apis/activity/join`、`/apis/activity/cancel`、`/apis/activity/cancel/apply` | `POST` | 活动报名与取消报名 |

### 11.2 7MA 校园出行（`newmapi.7mate.cn`）

- **基础地址**：`https://newmapi.7mate.cn`（独立认证，请求头携带 `Client: Wechat_MiniAPP`、`App-Version: 1.3.253`）
- **核心前缀**：`/auth/`（登录与令牌）、`/api/v1/`（订单、开锁、锁车、鸣笛寻车、支付）、`/api/fence/nearbyCars`（GCJ-02 → WGS-84 坐标转换查附近车辆）
- **详细协议审计**：参见 [`docs/7ma-protocol-audit.md`](7ma-protocol-audit.md)

### 11.3 气象雷达与每日一言

| 服务 | 接口 | 说明 |
|---|---|---|
| 校园气象 | `https://api.open-meteo.com/v1/forecast` | 盘城校区精准坐标（`32.205, 118.712`）实况、48 小时与 7 天预报 |
| 降水雷达 | `https://api.rainviewer.com/public/weather-maps.json` + `https://tilecache.rainviewer.com` | 过去与未来降水雷达回波帧瓦片 |
| 每日一言 | `https://v1.hitokoto.cn/?encode=json&charset=utf-8&max_length=40&c=d&c=i&c=k` | 首页/服务页每日短句 |

---

## 12. 凭据安全与工程约束

1. **零明文密码持久化**：统一门户登录仅在单次绑定内存会话中使用密码，完成后立即销毁并仅加密存储本机 Passkey 私钥（Android Keystore / 跨平台 `SecureVault`）。
2. **多路径 Cookie 隔离**：`authserver` 与 `personalInfo` 的 `JSESSIONID` 严格按路径隔离，防止跨子路径覆盖导致重复拦截至登录页。
3. **跨端同源**：以上全部协议逻辑统一收敛在 `:shared/src/commonMain`，供 Android、Desktop、iOS 与 HarmonyOS NEXT 四端共享。

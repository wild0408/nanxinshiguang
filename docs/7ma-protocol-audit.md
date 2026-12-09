# 7MA 协议调研报告

日期：2026-12-09

## 调研范围

本次以 `D:\Users\admin\Documents\7ma-capture` 中的小程序源码为主要依据，以已有接口文档作为辅助。核心源码文件为：

`D:\Users\admin\Documents\7ma-capture\unpacked\_642266000_449\app-service.js`

已有文档为 `7ma-api.md` 和 `7ma-api-full.md`。文档中已经说明部分内容记录的是原生客户端边界，不能替代完整的小程序服务契约，因此协议判断以源码行为优先。

## 结论

当前项目的 7MA 协议实现不完整。

当前代码已经覆盖主要骑行闭环，包括登录、共享密钥、WebSocket 建链、MessagePack 编解码、下单、开锁、关锁、临时锁车、订单状态解析和 40301 人工验证。核心传输层和主要骑行动作具备继续联调的基础。

若目标是完整复刻小程序协议和全部业务能力，当前实现仍存在协议行为差异和能力缺口。

## 本轮实现

- `order_state` 请求改为源码使用的 `scene.type=order_state`。
- 增加源码动作表 `1`、`2`、`3`、`4`、`5`、`111`、`666`、`999`、`1001`、`1002`、`1111`、`2001`、`3001` 至 `3008` 和 `4000` 至 `4014`。
- 增加通用 WebSocket 业务动作发送入口和统一推送事件流，覆盖 `car_notifation` 的 MessagePack 上报路径。
- 增加 10 秒主动心跳、指数退避重连和重连后的订单状态刷新。
- `/orders` 增加分页请求和自动加载全部页数，同时保留原有单页方法。
- 增加场景字段、动作表和分页元数据的回归测试。

微信支付 `payment_id=4` 及充值支付流程按需求保留为排除项。余额支付和支付宝支付继续保持当前实现。

## 已核对通过的部分

- WebSocket 帧头使用 12 字节大端格式，字段顺序为消息编号、动作编号和负载长度。
- `action 1` 认证、`1001/1002` 心跳响应和业务 ACK 机制与源码的核心行为一致。
- 下单 `3001`、开锁 `3002`、关锁 `3003` 的主要动作和字段已覆盖。
- 锁控结果 `ret=1/2` 成功、`ret=3` 离线、`ret=4` 失败的解析逻辑已覆盖。
- 当前项目已经处理 `40301`、`login_key` 和 H5 人工验证。已有文档中关于原生端缺少该流程的描述已经落后于当前代码。

相关实现位于 `app/src/main/kotlin/com/wild0408/nanxinshiguang/feature/sevenma/data/SevenMaWsClient.kt`、`SevenMaResponseParser.kt` 和对应测试文件。

## 发现的问题

### 1. `order_state` 请求场景字段已修正

源码请求订单状态时使用：

```text
scene: { type: "order_state" }
```

当前项目已经按源码改为发送：

```text
scene: { fn: "order_state", showMessage: false }
```

当前接收端同时兼容 `fn` 和 `type`，发送端已经与源码保持一致。服务端真实请求兼容性仍需联调确认。

当前代码位置为 `SevenMaWsClient.kt` 中的 `getOrderState` 和 `buildCommandPayload`。

### 2. 持久 WebSocket 行为已补齐协议层

源码具备以下机制：

- 业务消息到达后刷新心跳计时器。
- 空闲约 10 秒主动发送 `action 1001`。
- WebSocket 断开后自动重连。
- 重连后继续同步 `order_state` 和 `lock_state`。
- 处理连接被替换和会话失效场景。

当前项目已经加入主动心跳、断线重连和重连后的 `order_state` 刷新。页面保留的 30 秒轮询用于界面状态兜底。

### 3. WebSocket 动作表已接入

源码动作表包含以下动作：

```text
3001 order_create
3002 order_open_car
3003 order_close_car
3004 in_fences
3005 order_state
3006 car_location
3007 car_notifation
3008 order_logs
4000 car_show
4001 car_auth
4002 sch_return
4003 order_ride
4004 car_lock
4005 lock_voice
4006 order_op
4007 order_bt_lock
4008 order_templock
4009 car_reunlock
4010 order_force
4011 helmet_sw
4012 helmet_stat
4013 beacon_conn
4014 near_cars
```

当前项目已经提供源码动作表和通用动作发送入口。`3007 car_notifation` 已增加 WebSocket MessagePack 上报路径。4000 以后动作已经可以通过统一入口发送和接收，具体蓝牙扫描、连接和厂商锁指令仍需要 Android BLE 与真实锁具配合验证。

### 4. 历史订单已支持分页

当前 `/orders` 请求带有 `page` 参数，并根据服务端返回的 `total_pages` 自动加载后续页面。没有分页元数据时会安全地结束在当前页。

### 5. 支付和充值能力属于需求限定的部分实现

当前项目已经有余额支付、支付宝支付结果解析和充值档位查询。微信小程序 JSAPI 支付及充值支付链路按需求不接入。

## 现状分级

| 范围 | 判断 |
| --- | --- |
| WebSocket 基础传输和核心编码 | 基本完成 |
| 登录、共享密钥和核心骑行动作 | 基本完成 |
| 当前项目已经使用到的订单状态流程 | 已覆盖，发送场景已与源码对齐 |
| 持久连接、主动心跳和断线恢复 | 已接入协议层 |
| 小程序 WebSocket 动作表 | 已接入通用动作层 |
| 蓝牙锁具实际执行 | 需要 Android BLE 和真实锁具验证 |
| 历史订单完整分页 | 已接入 |
| 微信支付和充值完整链路 | 按需求排除 |

## 验证记录

本地执行了以下测试：

```text
./gradlew.bat :app:testDebugUnitTest --tests "*SevenMaWsProtocolTest" --tests "*SevenMaStateGuardTest" --tests "*SevenMaSignerTest"
```

测试构建成功。该结果验证了本地编解码、签名、状态隔离和协议解析逻辑，尚未验证真实服务端的下单、开锁、还车和支付结果。

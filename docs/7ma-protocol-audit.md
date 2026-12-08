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

## 已核对通过的部分

- WebSocket 帧头使用 12 字节大端格式，字段顺序为消息编号、动作编号和负载长度。
- `action 1` 认证、`1001/1002` 心跳响应和业务 ACK 机制与源码的核心行为一致。
- 下单 `3001`、开锁 `3002`、关锁 `3003` 的主要动作和字段已覆盖。
- 锁控结果 `ret=1/2` 成功、`ret=3` 离线、`ret=4` 失败的解析逻辑已覆盖。
- 当前项目已经处理 `40301`、`login_key` 和 H5 人工验证。已有文档中关于原生端缺少该流程的描述已经落后于当前代码。

相关实现位于 `app/src/main/kotlin/com/wild0408/nanxinshiguang/feature/sevenma/data/SevenMaWsClient.kt`、`SevenMaResponseParser.kt` 和对应测试文件。

## 发现的问题

### 1. `order_state` 请求场景字段不一致

源码请求订单状态时使用：

```text
scene: { type: "order_state" }
```

当前项目通过通用构造器发送：

```text
scene: { fn: "order_state", showMessage: false }
```

当前接收端同时兼容 `fn` 和 `type`，但发送端与源码不一致。服务端是否容忍这一差异还没有通过真实请求确认。

当前代码位置为 `SevenMaWsClient.kt` 中的 `getOrderState` 和 `buildCommandPayload`。

### 2. 持久 WebSocket 行为尚未完整实现

源码具备以下机制：

- 业务消息到达后刷新心跳计时器。
- 空闲约 10 秒主动发送 `action 1001`。
- WebSocket 断开后自动重连。
- 重连后继续同步 `order_state` 和 `lock_state`。
- 处理连接被替换和会话失效场景。

当前项目会响应服务端发送的 `1001`，但没有主动发送心跳，也没有自动重连。骑行页面的 30 秒轮询可以补充部分状态更新，但行为仍然不同于源码中的持续连接架构。

### 3. WebSocket 动作覆盖范围不足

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

当前项目主要实现了 `3001`、`3002`、`3003` 和 `3005`。`3007 car_notifation` 当前通过 HTTP `/order/car_notification` 兼容实现，与源码中的 WebSocket 动作仍然不同。4000 以后动作主要涉及蓝牙、电子围栏、信标和锁具扩展能力，当前项目尚未覆盖。

### 4. 历史订单只请求单页

当前 `/orders` 请求只带 `order_type`，没有 `page` 参数。源码中的列表逻辑使用 `cur_page` 和 `total_pages` 继续加载。当前项目不能据此确认已经加载全部历史订单。

### 5. 支付和充值能力属于部分实现

当前项目已经有余额支付、支付宝支付结果解析和充值档位查询。当前缺少微信小程序 JSAPI 支付的完整处理，也没有完整的充值订单创建和支付链路。

## 现状分级

| 范围 | 判断 |
| --- | --- |
| WebSocket 基础传输和核心编码 | 基本完成 |
| 登录、共享密钥和核心骑行动作 | 基本完成 |
| 当前项目已经使用到的订单状态流程 | 已覆盖，但 `order_state` 请求格式仍需修正 |
| 持久连接、主动心跳和断线恢复 | 未完成 |
| 完整小程序 WebSocket 动作表 | 未完成 |
| 蓝牙锁具协议 | 未完成 |
| 历史订单完整分页 | 未完成 |
| 微信支付和充值完整链路 | 未完成 |

## 验证记录

本地执行了以下测试：

```text
./gradlew.bat :app:testDebugUnitTest --tests "*SevenMaWsProtocolTest" --tests "*SevenMaStateGuardTest" --tests "*SevenMaSignerTest"
```

测试构建成功。该结果验证了本地编解码、签名、状态隔离和协议解析逻辑，尚未验证真实服务端的下单、开锁、还车和支付结果。

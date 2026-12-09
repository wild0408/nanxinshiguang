package com.wild0408.nanxinshiguang.feature.sevenma.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.long
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SevenMaWsProtocolTest {

    @Test
    fun orderStateCommandUsesSourceVerifiedTypeScene() {
        val root = SevenMaMsgPack.decodeToJsonElement(
            SevenMaWsClient().buildCommandPayload(
                sessionId = "session-1",
                deviceId = "Pixel",
                sceneFn = "order_state",
                sceneType = "order_state",
                dataMap = emptyMap<String, Any?>(),
                traceId = "trace-1",
            ),
        ).jsonObject
        val scene = root["scene"]!!.jsonObject
        assertEquals("order_state", scene["type"]!!.jsonPrimitive.content)
        assertNull(scene["fn"])
        assertNull(scene["showMessage"])
    }

    @Test
    fun sourceActionMapIncludesNetworkAndLockExtensions() {
        assertEquals(3007, SevenMaWsAction.CAR_NOTIFATION.actionId)
        assertEquals(4007, SevenMaWsAction.ORDER_BT_LOCK.actionId)
        assertEquals("order_templock", SevenMaWsAction.ORDER_TEMP_LOCK.sceneFn)
        assertEquals(SevenMaWsAction.ORDER_LOGS, SevenMaWsAction.fromActionId(3008))
        assertEquals(SevenMaWsAction.NEAR_CARS, SevenMaWsAction.fromActionId(4014))
    }

    @Test
    fun msgPack_roundTripsNestedMapsListsPrimitivesAndUtf8Strings() {
        val longChinese = "南信大七马校园电单车下单测试：".repeat(3)
        val payload = linkedMapOf<String, Any?>(
            "user_id" to "sess_123456",
            "scene" to mapOf("fn" to "order_create", "showMessage" to false),
            "headers" to mapOf(
                "Accept" to "application/vnd.ws.v1+json",
                "Client" to "Wechat_MiniAPP",
                "App-Version" to "1.3.253",
            ),
            "data" to mapOf(
                "order_type" to 1,
                "car_number" to "23113248",
                "isScan" to true,
                "nullable" to null,
                "neg_fix" to -17,
                "neg_int8" to -100,
                "neg_int16" to -20000,
                "neg_int32" to -1_000_000,
                "pos_uint8" to 200,
                "pos_uint16" to 50000,
                "pos_uint32" to 3_000_000_000L,
                "pos_int64" to 9_000_000_000_000L,
                "neg_int64" to -9_000_000_000_000L,
                "price" to 2.5,
                "title" to "测试车辆",
                "long_utf8" to longChinese,
                "items" to listOf(0, 127, -32, "中文", true, null),
            ),
        )

        val encoded = SevenMaMsgPack.encode(payload)
        val decoded = SevenMaMsgPack.decodeToJsonElement(encoded)
        assertTrue(decoded is JsonObject)

        assertEquals("sess_123456", (decoded["user_id"] as JsonPrimitive).content)
        val scene = decoded["scene"] as JsonObject
        assertEquals("order_create", (scene["fn"] as JsonPrimitive).content)
        assertEquals(false, (scene["showMessage"] as JsonPrimitive).boolean)

        val data = decoded["data"] as JsonObject
        assertEquals(1, (data["order_type"] as JsonPrimitive).int)
        assertEquals("23113248", (data["car_number"] as JsonPrimitive).content)
        assertEquals(true, (data["isScan"] as JsonPrimitive).boolean)
        assertEquals(JsonNull, data["nullable"])
        assertEquals(-17, (data["neg_fix"] as JsonPrimitive).int)
        assertEquals(-100, (data["neg_int8"] as JsonPrimitive).int)
        assertEquals(-20000, (data["neg_int16"] as JsonPrimitive).int)
        assertEquals(-1_000_000, (data["neg_int32"] as JsonPrimitive).int)
        assertEquals(200, (data["pos_uint8"] as JsonPrimitive).int)
        assertEquals(50000, (data["pos_uint16"] as JsonPrimitive).int)
        assertEquals(3_000_000_000L, (data["pos_uint32"] as JsonPrimitive).long)
        assertEquals(9_000_000_000_000L, (data["pos_int64"] as JsonPrimitive).long)
        assertEquals(-9_000_000_000_000L, (data["neg_int64"] as JsonPrimitive).long)
        assertEquals(2.5, (data["price"] as JsonPrimitive).double, 1e-9)
        assertEquals("测试车辆", (data["title"] as JsonPrimitive).content)
        assertEquals(longChinese, (data["long_utf8"] as JsonPrimitive).content)

        val items = data["items"] as JsonArray
        assertEquals(6, items.size)
        assertEquals(0, (items[0] as JsonPrimitive).int)
        assertEquals(127, (items[1] as JsonPrimitive).int)
        assertEquals(-32, (items[2] as JsonPrimitive).int)
        assertEquals("中文", (items[3] as JsonPrimitive).content)
        assertEquals(true, (items[4] as JsonPrimitive).boolean)
        assertEquals(JsonNull, items[5])
    }

    @Test
    fun calculateAuthCodeBase64_matchesAppServiceJsXorFormula() {
        // t = [0x01, 0x02, 0x03, ..., 0x10]
        val socketKeyHex = "0102030405060708090a0b0c0d0e0f10"
        val t = ByteArray(16) { (it + 1).toByte() }
        val expected = ByteArray(16)
        for (i in 0 until 15) {
            expected[i] = (t[i].toInt() xor t[i + 1].toInt()).toByte()
        }
        // Source-verified: n[15] = t[15] ^ n[0] (NOT t[0])
        expected[15] = (t[15].toInt() xor expected[0].toInt()).toByte()

        val actualB64 = SevenMaWsClient.calculateAuthCodeBase64(socketKeyHex)
        val actualBytes = Base64.getDecoder().decode(actualB64)
        assertContentEquals(expected, actualBytes)
        // Explicit check for the critical last byte: t[15]=0x10, n[0]=0x01^0x02=0x03 => 0x10^0x03=0x13 (not 0x10^0x01=0x11)
        assertEquals(0x13.toByte(), actualBytes[15])
    }

    @Test
    fun packAndUnpackFrame_roundTrips12ByteBigEndianHeader() {
        val payload = SevenMaMsgPack.encode(mapOf("msg" to "ok", "code" to 200))
        val packed = SevenMaWsClient.packFrame(msgId = 2, actionId = 3001, payload = payload)

        assertEquals(12 + payload.size, packed.size)
        // msgId = 2 (0x00000002)
        assertEquals(0, packed[0].toInt())
        assertEquals(0, packed[1].toInt())
        assertEquals(0, packed[2].toInt())
        assertEquals(2, packed[3].toInt())
        // actionId = 3001 (0x00000BB9)
        assertEquals(0, packed[4].toInt())
        assertEquals(0, packed[5].toInt())
        assertEquals(0x0B, packed[6].toInt() and 0xFF)
        assertEquals(0xB9, packed[7].toInt() and 0xFF)

        val unpacked = SevenMaWsClient.unpackFrame(packed)
        assertNotNull(unpacked)
        assertEquals(2, unpacked.msgId)
        assertEquals(3001, unpacked.actionId)
        assertContentEquals(payload, unpacked.payload)

        // Truncated frames must return null
        assertNull(SevenMaWsClient.unpackFrame(ByteArray(11)))
        assertNull(SevenMaWsClient.unpackFrame(packed.copyOf(packed.size - 1)))
    }

    @Test
    fun parseOrderCreateResponse_handlesNestedSceneSuccessEnvelope() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "scene" to mapOf("fn" to "order_create"),
                "data" to mapOf(
                    "status_code" to 200,
                    "data" to mapOf(
                        "order_id" to 123,
                        "order_sn" to "OSC202612070001",
                    ),
                ),
            ),
        )

        val result = SevenMaWsClient.parseOrderCreateResponse(payload)
        assertTrue(result is SevenMaResult.Success)
        assertEquals(123L, result.data.orderId)
        assertEquals("OSC202612070001", result.data.orderSn)
    }

    @Test
    fun parseOrderCreateResponse_handlesNestedSceneErrorEnvelope() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "scene" to mapOf("fn" to "order_create"),
                "data" to mapOf(
                    "status_code" to 406,
                    "message" to "车辆使用中",
                ),
            ),
        )

        val result = SevenMaWsClient.parseOrderCreateResponse(payload)
        assertTrue(result is SevenMaResult.Error)
        assertEquals(406, result.code)
        assertEquals("车辆使用中", result.message)
    }

    @Test
    fun parseOrderCreateResponse_defaultsMissingStatusCodeTo200() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "data" to mapOf(
                    "order_id" to 456,
                    "order_sn" to "OSC202612070002",
                ),
            ),
        )

        val result = SevenMaWsClient.parseOrderCreateResponse(payload)
        assertTrue(result is SevenMaResult.Success)
        assertEquals(456L, result.data.orderId)
        assertEquals("OSC202612070002", result.data.orderSn)
    }

    @Test
    fun parseLockControlResponse_succeedsWhenStatus200AndPositiveRet() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "scene" to mapOf("fn" to "order_close_car"),
                "data" to mapOf(
                    "status_code" to 200,
                    "data" to mapOf("ret" to 1),
                ),
            ),
        )

        val result = SevenMaWsClient.parseLockControlResponse(
            payload = payload,
            defaultSuccess = "还车成功",
            defaultError = "关锁失败",
        )
        assertTrue(result is SevenMaResult.Success)
        assertEquals("还车成功", result.data)
    }

    @Test
    fun parseLockControlResponse_rejectsOfflineFailedAndUnknownRet() {
        for (ret in listOf(0, 3, 4, 99, null)) {
            val payload = SevenMaMsgPack.encode(
                mapOf("status_code" to 200, "data" to mapOf("ret" to ret)),
            )
            val result = SevenMaWsClient.parseLockControlResponse(
                payload, defaultSuccess = "开锁成功", defaultError = "开锁失败",
            )
            assertTrue(result is SevenMaResult.Error, "ret=$ret must not indicate success")
        }
    }

    @Test
    fun parseLockControlResponse_acceptsRetTwo() {
        val payload = SevenMaMsgPack.encode(
            mapOf("status_code" to 200, "data" to mapOf("ret" to 2)),
        )
        assertTrue(
            SevenMaWsClient.parseLockControlResponse(
                payload, defaultSuccess = "开锁成功", defaultError = "开锁失败",
            ) is SevenMaResult.Success,
        )
    }

    @Test
    fun parseLockControlResponse_returnsErrorWhenRetIsNegative() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "scene" to mapOf("fn" to "order_open_car"),
                "data" to mapOf(
                    "status_code" to 200,
                    "message" to "车锁通信异常",
                    "data" to mapOf("ret" to -1),
                ),
            ),
        )

        val result = SevenMaWsClient.parseLockControlResponse(
            payload = payload,
            defaultSuccess = "开锁成功",
            defaultError = "开锁失败",
        )
        assertTrue(result is SevenMaResult.Error)
        assertEquals("车锁通信异常", result.message)
    }

    @Test
    fun parseLockControlResponse_returnsErrorWhenStatusCodeIsNot200() {
        val payload = SevenMaMsgPack.encode(
            mapOf(
                "scene" to mapOf("fn" to "order_close_car"),
                "data" to mapOf(
                    "status_code" to 406,
                    "message" to "当前不在停车点内",
                ),
            ),
        )

        val result = SevenMaWsClient.parseLockControlResponse(
            payload = payload,
            defaultSuccess = "还车成功",
            defaultError = "关锁失败",
        )
        assertTrue(result is SevenMaResult.Error)
        assertEquals(406, result.code)
        assertEquals("当前不在停车点内", result.message)
    }
}

package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaAlipayOutcome
import com.wild0408.nanxinshiguang.feature.sevenma.ui.classifyAlipayPayV2Result
import com.wild0408.nanxinshiguang.feature.sevenma.ui.isDirectAlipayRedirectUri
import com.wild0408.nanxinshiguang.feature.sevenma.ui.isSevenMaCardExpired
import com.wild0408.nanxinshiguang.feature.sevenma.ui.isSevenMaOrderRiding
import com.wild0408.nanxinshiguang.feature.sevenma.ui.isSevenMaOrderUnpaid
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SevenMaSignerTest {

    @Test
    fun generateSmsNonce_usesPrefixEightAlphanumericAndTimestamp() {
        val bytes = byteArrayOf(0, 1, 2, 3, 10, 11, 35, 36)
        val nonce = SevenMaSigner.generateSmsNonce(randomBytes = bytes, nowMs = 1710000000000L)
        assertEquals("sms_0123abz01710000000000", nonce)
        assertTrue(Regex("""^sms_[0-9a-z]{8}\d+$""").matches(nonce))
    }

    @Test
    fun signAuthRequest_matchesKnownSha256Vector() {
        val actual = SevenMaSigner.signAuthRequest(
            path = "/sms/send",
            body = """{"phone":"13800138000"}""",
            method = "post",
            query = "",
            timestampSec = 1710000000L,
            nonce = "sms_012345671710000000000",
        )
        assertEquals(
            "f7ffdd4219da51fec7cad1dbe04c9cebb089cfc9f1c666507f69a10dbf5d6ecc",
            actual,
        )
    }

    @Test
    fun signCarNotificationParams_matchesKnownMd5Vectors() {
        val (actionMd5, lockMd5, backMd5) = SevenMaSigner.signCarNotificationParams(
            orderSn = "OSC26112311262663284596",
            actionType = 3,
            lockStatus = 1,
            backType = 2,
        )
        assertEquals("767b1cd43a590dadb83e7d7ee90e85c3", actionMd5)
        assertEquals("1d061ae418cc0ada44826227ed571a47", lockMd5)
        assertEquals("cf33d605cec77972e4511404bc0a09df", backMd5)
    }

    @Test
    fun extractCarNumber_parsesQrUrlsAndRawNumbers() {
        assertEquals(
            "23113248",
            SevenMaSigner.extractCarNumber("http://www.7mate.cn/app.php?randnum=23113248"),
        )
        assertEquals(
            "98050988",
            SevenMaSigner.extractCarNumber("https://www.7mate.cn/app.php?foo=bar&randnum=98050988&baz=1"),
        )
        assertEquals(
            "23113248",
            SevenMaSigner.extractCarNumber("  23113248  "),
        )
        assertEquals(
            "123456",
            SevenMaSigner.extractCarNumber("123456"),
        )
        assertNull(SevenMaSigner.extractCarNumber(""))
        assertNull(SevenMaSigner.extractCarNumber("   "))
        assertNull(SevenMaSigner.extractCarNumber("12345"))
        assertNull(SevenMaSigner.extractCarNumber("1234567890123"))
        assertNull(SevenMaSigner.extractCarNumber("https://www.7mate.cn/app.php?other=23113248"))
        assertNull(SevenMaSigner.extractCarNumber("abc23113248"))
    }

    @Test
    fun wgs84ToGcj02_shiftsNuistCoordinatesAndPreservesOutsideChina() {
        // NUIST main campus WGS-84 coordinates
        val wgsLng = 118.7170
        val wgsLat = 32.2030
        val (gcjLng, gcjLat) = SevenMaSigner.wgs84ToGcj02(wgsLng, wgsLat)

        val dLng = gcjLng - wgsLng
        val dLat = gcjLat - wgsLat
        assertTrue(dLng in 0.004..0.006, "Expected east shift ~0.004..0.006 deg, got $dLng")
        assertTrue(dLat in -0.004..-0.001, "Expected south shift ~-0.004..-0.001 deg, got $dLat")

        // Outside China (San Francisco) must be identity
        val (sfLng, sfLat) = SevenMaSigner.wgs84ToGcj02(-122.4194, 37.7749)
        assertEquals(-122.4194, sfLng)
        assertEquals(37.7749, sfLat)
    }

    @Test
    fun parseAuthPayloads_matchesVerifiedKeys() {
        val captchaJson = Json.parseToJsonElement(
            """{"skip_captcha":false,"type":"click","token":"tok_1","tips":"请依次点击","background_img":"data:image/png;base64,AAA"}""",
        )
        val challenge = SevenMaResponseParser.parseCaptchaChallenge(captchaJson)
        assertFalse(challenge.skipCaptcha)
        assertEquals("click", challenge.type)
        assertEquals("tok_1", challenge.token)
        assertEquals("请依次点击", challenge.tips)
        assertEquals("data:image/png;base64,AAA", challenge.backgroundImageBase64)

        val verifyJson = Json.parseToJsonElement("""{"sms_captcha_key":"sck_123"}""")
        assertEquals("sck_123", SevenMaResponseParser.parseCaptchaVerifyKey(verifyJson))

        val loginJson = Json.parseToJsonElement(
            """{"token":"jwt_abc","user":{"id":42,"phone":"13800138000","nickname":"测试","school_name":"南信大"}}""",
        )
        val login = SevenMaResponseParser.parseLoginPayload(loginJson, "13800138000")
        assertEquals("jwt_abc", login.token)
        assertEquals(42L, login.userId)
        assertEquals("13800138000", login.phone)
        assertEquals("测试", login.nickname)
        assertEquals("南信大", login.schoolName)
    }

    @Test
    fun parseCaptchaChallenge_parsesSliderTypeImagesAndY() {
        val sliderJson = Json.parseToJsonElement(
            """{"skip_captcha":false,"type":"slider","token":"tok_slider","tips":"请拖动滑块完成拼图","background_img":"data:image/png;base64,BG123","slider_img":"data:image/png;base64,SL456","slider_y":64}""",
        )
        val challenge = SevenMaResponseParser.parseCaptchaChallenge(sliderJson)
        assertFalse(challenge.skipCaptcha)
        assertEquals("slider", challenge.type)
        assertEquals("tok_slider", challenge.token)
        assertEquals("请拖动滑块完成拼图", challenge.tips)
        assertEquals("data:image/png;base64,BG123", challenge.backgroundImageBase64)
        assertEquals("data:image/png;base64,SL456", challenge.sliderImageBase64)
        assertEquals(64, challenge.sliderY)
    }

    @Test
    fun parseCreditScore_supportsPluralCreditScoresKey() {
        val json = Json.parseToJsonElement("""{"credit_scores": 12}""")
        assertEquals(12, SevenMaResponseParser.parseCreditScore(json))
    }

    @Test
    fun parseRidingCards_flattensCarmodelListsAndMapsRealFields() {
        val json = Json.parseToJsonElement(
            """
            {
              "carmodel1": [
                {
                  "id": 2001,
                  "code": "DC001",
                  "name": "单车月卡",
                  "type": 1,
                  "type_name": "天数卡",
                  "carmodel_id": 1,
                  "valid_end_time": "2026-05-01 00:00:00",
                  "remaining_valid_days": 15,
                  "state": 1
                }
              ],
              "carmodel2": [
                {
                  "id": 1957481,
                  "code": "CZ76177",
                  "name": "7天10次卡",
                  "type": 2,
                  "type_name": "次数卡",
                  "carmodel_id": 2,
                  "valid_end_time": "2025-09-15 12:52:10",
                  "remaining_free_times": 4,
                  "state": 2
                },
                {
                  "id": 1985147,
                  "code": "CZ76444",
                  "name": "助力车3次卡（30分钟）",
                  "type": 2,
                  "type_name": "次数卡",
                  "carmodel_id": 2,
                  "valid_end_time": null,
                  "remaining_free_times": 0,
                  "state": 3
                }
              ],
              "carmodel3": []
            }
            """.trimIndent(),
        )
        val cards = SevenMaResponseParser.parseRidingCards(json)
        assertEquals(3, cards.size)

        assertEquals(1957481L, cards[0].id)
        assertEquals("CZ76177", cards[0].cardCode)
        assertEquals("7天10次卡", cards[0].title)
        assertEquals(2, cards[0].carmodelId)
        assertEquals("剩余 4 次", cards[0].remainTimes)
        assertEquals("2025-09-15 12:52:10", cards[0].expireTime)
        assertEquals("已过期", cards[0].statusText)

        assertEquals(1985147L, cards[1].id)
        assertEquals("剩余 0 次", cards[1].remainTimes)
        assertEquals("", cards[1].expireTime)
        assertEquals("已用完", cards[1].statusText)
        assertTrue(isSevenMaCardExpired(cards[1]))

        assertEquals(2001L, cards[2].id)
        assertEquals(1, cards[2].carmodelId)
        assertEquals("剩余 15 天", cards[2].remainTimes)
        assertEquals("生效中", cards[2].statusText)
        assertFalse(isSevenMaCardExpired(cards[2]))
    }

    @Test
    fun parseRidingCards_marksZeroRemainingActiveStateAsExhaustedAndExpired() {
        val json = Json.parseToJsonElement(
            """
            {
              "carmodel2": [
                {
                  "id": 3001,
                  "code": "CZ99999",
                  "name": "助力车3次卡（30分钟）",
                  "type": 2,
                  "type_name": "次数卡",
                  "carmodel_id": 2,
                  "valid_end_time": "2026-12-31 23:59:59",
                  "remaining_free_times": 0,
                  "state": 1
                }
              ],
              "carmodel1": [
                {
                  "id": 3002,
                  "code": "DC99999",
                  "name": "单车月卡",
                  "type": 1,
                  "type_name": "天数卡",
                  "carmodel_id": 1,
                  "valid_end_time": "2026-12-31 23:59:59",
                  "remaining_valid_days": 0,
                  "state": 1
                }
              ]
            }
            """.trimIndent(),
        )
        val cards = SevenMaResponseParser.parseRidingCards(json)
        assertEquals(2, cards.size)

        assertEquals("剩余 0 次", cards[0].remainTimes)
        assertEquals("已用完", cards[0].statusText)
        assertTrue(isSevenMaCardExpired(cards[0]))

        assertEquals("剩余 0 天", cards[1].remainTimes)
        assertEquals("已用完", cards[1].statusText)
        assertTrue(isSevenMaCardExpired(cards[1]))

        // Even if statusText is still active/custom, remainTimes = 0 classifies as inactive/expired
        assertTrue(
            isSevenMaCardExpired(
                SevenMaRidingCard(
                    id = 3003L,
                    title = "助力车3次卡（30分钟）",
                    remainTimes = "剩余 0 次",
                    statusText = "生效中",
                ),
            ),
        )
        assertFalse(
            isSevenMaCardExpired(
                SevenMaRidingCard(
                    id = 3004L,
                    title = "助力车10次卡",
                    remainTimes = "剩余 10 次",
                    statusText = "生效中",
                ),
            ),
        )
    }

    @Test
    fun parseCyclingOrder_readsHelmetTypoKeyAndCyclingPriceFields() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 9901,
              "order_sn": "OSC2612070001",
              "car_number": "23113248",
              "show_open_close_helmet_bth": 1,
              "cycling_price_first_price": "2.00",
              "cycling_price_first_time": 15,
              "cycling_price_continued_price": "1.00",
              "cycling_price_continued_time": 10
            }
            """.trimIndent(),
        )
        val order = SevenMaResponseParser.parseCyclingOrder(json)
        assertTrue(order.showOpenCloseHelmetBtn)
        assertEquals("2.00", order.firstPrice)
        assertEquals(15, order.firstTime)
        assertEquals("1.00", order.continuedPrice)
        assertEquals(10, order.continuedTime)
    }

    @Test
    fun carDetail_isLowPowerBlocked_enforcesEbikeThresholdOnly() {
        val blockedEbike = SevenMaCarDetail(
            number = "23113248",
            carmodelId = 2,
            electricity = "22%",
            lowPowerThreshold = 25,
        )
        assertEquals(22.0, blockedEbike.electricityPercent)
        assertTrue(blockedEbike.isLowPowerBlocked)

        val healthyEbike = SevenMaCarDetail(
            number = "23113249",
            carmodelId = 2,
            electricity = "29%",
            lowPowerThreshold = 25,
        )
        assertEquals(29.0, healthyEbike.electricityPercent)
        assertFalse(healthyEbike.isLowPowerBlocked)

        val bicycleLowBattery = SevenMaCarDetail(
            number = "23113250",
            carmodelId = 1,
            electricity = "15%",
            lowPowerThreshold = 25,
        )
        assertEquals(15.0, bicycleLowBattery.electricityPercent)
        assertFalse(bicycleLowBattery.isLowPowerBlocked)
    }

    @Test
    fun parseCarAuthority_readsCodeAndMessage() {
        val blockedJson = Json.parseToJsonElement(
            """{"code":1001,"message":"该车辆已被他人租用","unauthorized_code":0,"notice_code":0}""",
        )
        val blocked = SevenMaResponseParser.parseCarAuthority(blockedJson)
        assertEquals(1001, blocked.code)
        assertEquals("该车辆已被他人租用", blocked.message)
        assertEquals(0, blocked.unauthorizedCode)

        val tipsFallbackJson = Json.parseToJsonElement(
            """{"code":2002,"tips":"信用分不足"}""",
        )
        val tipsFallback = SevenMaResponseParser.parseCarAuthority(tipsFallbackJson)
        assertEquals(2002, tipsFallback.code)
        assertEquals("信用分不足", tipsFallback.message)

        val okJson = Json.parseToJsonElement("""{"unauthorized_code":0,"notice_code":0}""")
        val ok = SevenMaResponseParser.parseCarAuthority(okJson)
        assertEquals(0, ok.code)
        assertEquals("", ok.message)
    }

    @Test
    fun carDetail_isLockOpenOrInUse_checksLockStatus() {
        assertFalse(SevenMaCarDetail(number = "23113248", lockStatus = 1).isLockOpenOrInUse)
        assertTrue(SevenMaCarDetail(number = "23113248", lockStatus = 0).isLockOpenOrInUse)
        assertTrue(SevenMaCarDetail(number = "23113248", lockStatus = 2).isLockOpenOrInUse)
    }

    @Test
    fun parseCarDetail_readsLowPowerAndHelmetTypoKey() {
        val json = Json.parseToJsonElement(
            """
            {
              "number": "23113248",
              "qrcode": "http://www.7mate.cn/app.php?randnum=23113248",
              "school_id": 12,
              "carmodel_id": 2,
              "carmodel_name": "助力车",
              "lock_id": 3,
              "lock_status": 1,
              "electricity": "22%",
              "mileage": "9.5km",
              "low_power": 25,
              "show_open_close_helmet_bth": 1,
              "back_car_mode": 1
            }
            """.trimIndent(),
        )
        val detail = SevenMaResponseParser.parseCarDetail(json, "23113248")
        assertEquals(25, detail.lowPowerThreshold)
        assertTrue(detail.showOpenCloseHelmetBtn)
        assertEquals(22.0, detail.electricityPercent)
        assertTrue(detail.isLowPowerBlocked)
    }

    @Test
    fun orderStatusHelpers_classifyRidingCardAndRechargeRecords() {
        val unpaidRiding = SevenMaOrderRecord(orderType = 1, orderState = 30, paymentName = "")
        assertTrue(isSevenMaOrderUnpaid(unpaidRiding, activeOrderType = 1))
        assertFalse(isSevenMaOrderRiding(unpaidRiding, activeOrderType = 1))

        val activeRiding = SevenMaOrderRecord(orderType = 1, orderState = 10, paymentName = "")
        assertFalse(isSevenMaOrderUnpaid(activeRiding, activeOrderType = 1))
        assertTrue(isSevenMaOrderRiding(activeRiding, activeOrderType = 1))

        val completedRiding = SevenMaOrderRecord(orderType = 1, orderState = 40, paymentName = "余额支付")
        assertFalse(isSevenMaOrderUnpaid(completedRiding, activeOrderType = 1))
        assertFalse(isSevenMaOrderRiding(completedRiding, activeOrderType = 1))

        val completedCard = SevenMaOrderRecord(orderType = 2, orderState = 20, paymentName = "余额支付")
        assertFalse(isSevenMaOrderUnpaid(completedCard, activeOrderType = 2))
        assertFalse(isSevenMaOrderRiding(completedCard, activeOrderType = 2))

        val completedRecharge = SevenMaOrderRecord(orderType = 3, orderState = 30, paymentName = "微信小程序支付")
        assertFalse(isSevenMaOrderUnpaid(completedRecharge, activeOrderType = 3))
        assertFalse(isSevenMaOrderRiding(completedRecharge, activeOrderType = 3))

        val fallbackUnpaidRiding = SevenMaOrderRecord(orderType = 0, orderState = 30, paymentName = "")
        assertTrue(isSevenMaOrderUnpaid(fallbackUnpaidRiding, activeOrderType = 1))
        assertFalse(isSevenMaOrderUnpaid(fallbackUnpaidRiding, activeOrderType = 3))
    }

    @Test
    fun gcj02ToWgs84_roundTripsNuistCoordinatesAndPreservesOutsideChina() {
        val wgsLng = 118.7087
        val wgsLat = 32.2067
        val (gcjLng, gcjLat) = SevenMaSigner.wgs84ToGcj02(wgsLng, wgsLat)
        val (roundTripLng, roundTripLat) = SevenMaSigner.gcj02ToWgs84(gcjLng, gcjLat)

        assertTrue(abs(roundTripLng - wgsLng) < 1e-4, "Longitude round-trip drift too large: $roundTripLng vs $wgsLng")
        assertTrue(abs(roundTripLat - wgsLat) < 1e-4, "Latitude round-trip drift too large: $roundTripLat vs $wgsLat")

        val (sfLng, sfLat) = SevenMaSigner.gcj02ToWgs84(-122.4194, 37.7749)
        assertEquals(-122.4194, sfLng)
        assertEquals(37.7749, sfLat)
    }

    @Test
    fun parseSurroundingCars_parsesFenceNearbyCarsAndConvertsCoordinates() {
        val json = Json.parseToJsonElement(
            """
            {
              "cars": [
                {
                  "id": 1001,
                  "number": "23113248",
                  "longitude": 118.7087,
                  "latitude": 32.2067,
                  "carmodel_id": 2,
                  "electricity": "86",
                  "mileage": "28"
                },
                {
                  "id": 1002,
                  "number": "23119999",
                  "longitude": 118.7090,
                  "latitude": 32.2070
                }
              ]
            }
            """.trimIndent(),
        )
        val cars = SevenMaResponseParser.parseSurroundingCars(json, convertWgs84ToGcj02 = true)
        assertEquals(2, cars.size)

        val ebike = cars[0]
        val (expectedGcjLng, expectedGcjLat) = SevenMaSigner.wgs84ToGcj02(118.7087, 32.2067)
        assertEquals(1001L, ebike.id)
        assertEquals("23113248", ebike.number)
        assertEquals(2, ebike.carmodelId)
        assertEquals("86", ebike.electricity)
        assertEquals("28", ebike.mileage)
        assertEquals(expectedGcjLng, ebike.longitude, 1e-9)
        assertEquals(expectedGcjLat, ebike.latitude, 1e-9)

        val bike = cars[1]
        assertEquals(1, bike.carmodelId)
        assertEquals("", bike.electricity)
    }

    @Test
    fun alipayHelpers_classifyPayV2ResultsAndDetectRedirectUris() {
        assertEquals(SevenMaAlipayOutcome.Success, classifyAlipayPayV2Result("9000", ""))
        assertEquals(SevenMaAlipayOutcome.PendingConfirmation, classifyAlipayPayV2Result("8000", ""))
        assertEquals(SevenMaAlipayOutcome.PendingConfirmation, classifyAlipayPayV2Result("6004", ""))
        assertEquals(SevenMaAlipayOutcome.Cancelled, classifyAlipayPayV2Result("6001", "用户中途取消"))
        val failed = classifyAlipayPayV2Result("4000", "订单支付失败")
        assertTrue(failed is SevenMaAlipayOutcome.Failed)
        assertEquals("4000", failed.resultStatus)
        assertEquals("订单支付失败", failed.memo)
        assertFalse(failed.shouldRefreshOverview)

        assertTrue(isDirectAlipayRedirectUri("https://openapi.alipay.com/gateway.do?x=1"))
        assertTrue(isDirectAlipayRedirectUri("alipays://platformapi/startapp?appId=20000067"))
        assertFalse(isDirectAlipayRedirectUri("app_id=20210000&method=alipay.trade.app.pay&sign=abc"))

        val cashierJson = Json.parseToJsonElement("""{"cashier_url":"https://pay.example.com/h5"}""")
        val payResult = SevenMaResponseParser.parsePayResult(cashierJson, paymentId = 3)
        assertEquals("https://pay.example.com/h5", payResult.alipayOrderInfo)
        assertFalse(payResult.paidDirectly)
    }
}

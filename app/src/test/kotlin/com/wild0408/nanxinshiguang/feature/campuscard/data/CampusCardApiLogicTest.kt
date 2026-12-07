package com.wild0408.nanxinshiguang.feature.campuscard.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.TimeZone

class CampusCardApiLogicTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun signerMatchesFrontendSha256Rule() {
        val raw = mapOf(
            "feeitemid" to "488",
            "appid" to "56321",
            "tranamt" to "50",
            "source" to "pc",
            "yktcard" to "123456",
            "emptyField" to "",
        )
        val signed = IcardRequestSigner.signParams(
            rawParams = raw,
            appId = "56321",
            secretKey = "0osTIhce7uPvDKHz6aa67bhCukaKoYl4",
            timestamp = "20261203052000",
            nonce = "abc123xyz99",
        )
        assertEquals("56321", signed["APP_ID"])
        assertEquals("SHA256", signed["SIGN_TYPE"])
        assertEquals("20261203052000", signed["TIMESTAMP"])
        assertEquals("abc123xyz99", signed["NONCE"])

        val expectedCanonical = "APP_ID=56321&NONCE=abc123xyz99&SIGN_TYPE=SHA256&TIMESTAMP=20261203052000&" +
            "appid=56321&feeitemid=488&source=pc&tranamt=50&yktcard=123456&" +
            "SECRET_KEY=0osTIhce7uPvDKHz6aa67bhCukaKoYl4"
        assertEquals(IcardRequestSigner.sha256UpperHex(expectedCanonical), signed["SIGN"])
        assertEquals(64, signed["SIGN"]!!.length)
        assertEquals(signed["SIGN"], signed["SIGN"]!!.uppercase())
    }

    @Test
    fun extractOrderIdFromRedirectUrlAndBody() {
        assertEquals(
            "202612030520123456",
            extractOrderIdFromUrl("https://icard.nuist.edu.cn/payment-pc/?orderid=202612030520123456&source=pc"),
        )
        assertEquals(
            "ORD_99887766",
            extractOrderIdFromUrl("/payment-pc/#/payList?orderId=ORD_99887766"),
        )
        assertEquals(
            "20261203999999",
            extractOrderIdFromText("""{"code":200,"orderid":"20261203999999"}"""),
        )
        assertNull(extractOrderIdFromUrl("https://icard.nuist.edu.cn/plat-pc/businesslobby"))
    }

    @Test
    fun secureKeyboardEncodesMappedPasswordFormat() {
        val kb = SecureNumberKeyboard(
            uuid = "29ead060-37af-4d09-b5a9-b10ac20ae74d",
            mapping = "ge'zC&73RX",
            keyImagesBase64 = List(10) { "" },
        )
        val mapped = listOf(0, 1, 2, 3, 4, 5).mapNotNull { kb.charAt(it) }.joinToString("")
        assertEquals("ge'zC&", mapped)
        assertEquals(
            "1\$1\$ge'zC&\$1\$29ead060-37af-4d09-b5a9-b10ac20ae74d",
            kb.encodePassword(mapped),
        )
    }

    @Test
    fun cardBalanceAndPayMethodClassificationWork() {
        val card = CampusCardAccount(
            account = "20230001",
            dbBalanceFen = 4520L,
            unsettleAmountFen = 1000L,
            elecAccAmtFen = 250L,
            lostFlag = 0,
            bankAcc = "6228480012345678901",
        )
        assertEquals(55.20, card.totalCardBalanceYuan, 0.001)
        assertEquals(2.50, card.elecBalanceYuan, 0.001)
        assertEquals("尾号 8901", card.maskedBankAcc)
        assertFalse(card.isLost)

        val bank = CashierPayMethod("1", "BANK-ABC", "BANK", "农行卡代扣", true, false, null)
        val wx = CashierPayMethod("2", "WXPAY-NATIVE", "WXPAY", "微信支付", true, false, null)
        val ali = CashierPayMethod("3", "ALIPAY-QR", "ALIPAY", "支付宝", true, false, null)
        assertTrue(bank.isBankCard)
        assertTrue(wx.isWeChat)
        assertTrue(ali.isAlipay)
        assertNotNull(card.maskedBankAcc)
    }

    @Test
    fun yuanToFenAndFormatAmountHandleFloatPrecision() {
        assertEquals(1999L, yuanToFen(19.99))
        assertEquals(1L, yuanToFen(0.01))
        assertEquals(5000L, yuanToFen(50.0))
        assertEquals("50", formatAmountYuan(50.0))
        assertEquals("19.99", formatAmountYuan(19.99))
        assertEquals("0.10", formatAmountYuan(0.1))
    }

    @Test
    fun signerTimestampAlwaysUsesShanghaiTimezone() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("19700101080000", IcardRequestSigner.formatTimestamp(Date(0L)))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun parseCardAccountAndBillItemWork() {
        val cardJson = json.parseToJsonElement(
            """
            {
              "account": "20231234",
              "cardname": "学生卡",
              "db_balance": 100,
              "unsettle_amount": 200,
              "elec_accamt": 5500,
              "lostflag": 0,
              "freezeflag": 0,
              "acc_status": 0,
              "bankacc": "6228480012345678901",
              "createdate": "20230901",
              "accinfo": [
                {
                  "type": "###",
                  "name": "电子账户",
                  "balance": 6789,
                  "daycostlimit": 10000,
                  "singlelimit": 5000,
                  "nonpwdlimit": 3000
                }
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val card = parseCampusCardAccount(cardJson)
        assertNotNull(card)
        assertEquals("2023-09-01", card!!.createDate)
        assertEquals(67.89, card.primaryDisplayBalanceYuan, 0.001)
        assertEquals(1, card.subAccounts.size)
        assertEquals(100.0, card.subAccounts.first().dayCostLimitYuan, 0.001)

        val billJson = json.parseToJsonElement(
            """
            {
              "orderId": "ORD20261203001",
              "resume": "东苑食堂消费",
              "tranamt": 1250,
              "typeFrom": "2",
              "payName": "电子账户",
              "jndatetimeStr": "2026-12-03 12:01:02",
              "ebagamt": 5539
            }
            """.trimIndent(),
        ).jsonObject
        val bill = parseCampusCardBillItem(billJson)
        assertNotNull(bill)
        assertFalse(bill!!.isIncome)
        assertEquals(12.50, bill.tranAmtYuan, 0.001)
        assertEquals(55.39, bill.cardBalanceYuan!!, 0.001)

        val cardBalancePreferredJson = json.parseToJsonElement(
            """
            {
              "orderId": "ORD20261206001",
              "resume": "银行转账",
              "tranamt": 100,
              "typeFrom": "1",
              "payName": "银行转账",
              "jndatetimeStr": "2026-12-06 23:42:09",
              "cardBalance": 300,
              "ebagamt": 0
            }
            """.trimIndent(),
        ).jsonObject
        val preferredBill = parseCampusCardBillItem(cardBalancePreferredJson)
        assertNotNull(preferredBill)
        assertTrue(preferredBill!!.isIncome)
        assertEquals(3.00, preferredBill.cardBalanceYuan!!, 0.001)

        val fallbackEbagJson = json.parseToJsonElement(
            """
            {
              "orderId": "ORD20261206002",
              "resume": "电子钱包消费",
              "tranamt": 200,
              "typeFrom": "2",
              "cardBalance": 0,
              "ebagamt": 5539
            }
            """.trimIndent(),
        ).jsonObject
        assertEquals(55.39, parseCampusCardBillItem(fallbackEbagJson)!!.cardBalanceYuan!!, 0.001)

        val zeroBalanceJson = json.parseToJsonElement(
            """
            {
              "orderId": "ORD20261206003",
              "resume": "余额清空消费",
              "tranamt": 100,
              "typeFrom": "2",
              "cardBalance": 0,
              "ebagamt": 0
            }
            """.trimIndent(),
        ).jsonObject
        assertEquals(0.0, parseCampusCardBillItem(zeroBalanceJson)!!.cardBalanceYuan!!, 0.001)
    }

    @Test
    fun parseCashierOrderAndPayResultBranches() {
        val cashierJson = json.parseToJsonElement(
            """
            {
              "code": 200,
              "order": {
                "orderid": "ORD12345678",
                "feeitemid": "448",
                "tranamt": 50.0,
                "status": 0,
                "commitdate": "2026-12-03 10:00:00",
                "third_party": "20231234-###",
                "feeitemlist": [{"name": "宿舍电费"}]
              },
              "payList": [
                {
                  "payid": "10",
                  "code": "ACCOUNTTSM-1",
                  "name": "电子账户",
                  "nopassword": 0,
                  "chooseAccount": "true",
                  "expand_data": "{\"handlingFees\":\"0%\"}"
                },
                {
                  "payid": "20",
                  "code": "WXPAY-NATIVE",
                  "name": "微信支付",
                  "nopassword": 1
                }
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val order = parseCashierOrderInfo(cashierJson, "FALLBACK", json)
        assertEquals("ORD12345678", order.orderId)
        assertEquals("宿舍电费", order.title)
        assertEquals(2, order.payMethods.size)
        val accMethod = order.payMethods[0]
        assertTrue(accMethod.isAccountPay)
        assertFalse(accMethod.noPassword)
        assertEquals("费率 0%", accMethod.feeHint)

        val wxMethod = order.payMethods[1]
        assertTrue(
            parseCashierPayResult(
                json.parseToJsonElement("""{"code":60035,"msg":"未绑卡"}""").jsonObject,
                order.orderId,
                accMethod,
            ) is CashierPayResult.BankCardNotBound,
        )
        val qrRes = parseCashierPayResult(
            json.parseToJsonElement("""{"code":200,"data":{"qrCodeUrl":"weixin://wxpay/bizpayurl?pr=abc"}}""").jsonObject,
            order.orderId,
            wxMethod,
        )
        assertTrue(qrRes is CashierPayResult.QrCodeRequired)
        assertEquals("weixin://wxpay/bizpayurl?pr=abc", (qrRes as CashierPayResult.QrCodeRequired).qrCodeUrl)

        assertTrue(
            parseCashierPayResult(
                json.parseToJsonElement("""{"code":200,"data":{"webUrl":"https://pay.example/form"}}""").jsonObject,
                order.orderId,
                wxMethod,
            ) is CashierPayResult.ExternalUrl,
        )
        assertTrue(
            parseCashierPayResult(
                json.parseToJsonElement("""{"code":200,"msg":"支付成功"}""").jsonObject,
                order.orderId,
                accMethod,
            ) is CashierPayResult.DirectSuccess,
        )
        assertTrue(
            parseCashierPayResult(
                json.parseToJsonElement("""{"code":500,"msg":"密码错误"}""").jsonObject,
                order.orderId,
                accMethod,
            ) is CashierPayResult.Failure,
        )
    }

    @Test
    fun parseElectricityRoomThirdDataMergesCustomInfoAndExtractsBalance() {
        val roomJson = json.parseToJsonElement(
            """
            {
              "code": 200,
              "map": {
                "data": {"roomid": "101", "buildingid": "12"},
                "showData": {"房间名称": "沁园12栋101", "当前剩余电量": "38.5"}
              }
            }
            """.trimIndent(),
        ).jsonObject
        val parsed = parseElectricityRoomThirdData(roomJson, "本部 沁园12栋 101")
        assertEquals("38.5", parsed.balanceText)
        assertTrue(parsed.thirdPartyJson.contains("myCustomInfo"))
        assertTrue(parsed.thirdPartyJson.contains("本部 沁园12栋 101"))
    }

    @Test
    fun parseNuistLiveCardShapeAndElecBalanceFallbacks() {
        // 复现南信大 icard.nuist.edu.cn 真实返回结构：主卡 db_balance/unsettle_amount 为 0，余额在 elec_accamt 与 accinfo 电子账户中
        val liveShapeJson = json.parseToJsonElement(
            """
            {
              "account": "99990001",
              "cardname": "校园卡",
              "acc_status": 0,
              "db_balance": 0,
              "unsettle_amount": 0,
              "elec_accamt": 4321,
              "debitamt": 0,
              "lostflag": 0,
              "freezeflag": 0,
              "bankacc": "6228480000000001234",
              "createdate": "20240901",
              "accinfo": [
                {
                  "type": "999900-000",
                  "name": "电子账户",
                  "balance": 4321,
                  "daycostamt": "",
                  "daycostlimit": 10000,
                  "singlelimit": 5000,
                  "nonpwdlimit": 3000
                }
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val card = parseCampusCardAccount(liveShapeJson)
        assertNotNull(card)
        assertEquals(0.0, card!!.totalCardBalanceYuan, 0.001)
        assertEquals(43.21, card.elecBalanceYuan, 0.001)
        assertEquals(43.21, card.primaryDisplayBalanceYuan, 0.001)

        // 若首个子账户并非电子账户且余额为 0，应优先匹配「电子账户」子账户
        val multiSubCard = CampusCardAccount(
            account = "99990002",
            dbBalanceFen = 0L,
            unsettleAmountFen = 0L,
            elecAccAmtFen = 2500L,
            subAccounts = listOf(
                CampusCardSubAccount(type = "001", name = "补助账户", balanceFen = 0L),
                CampusCardSubAccount(type = "999900-000", name = "电子账户", balanceFen = 2500L),
            ),
        )
        assertEquals("999900-000", multiSubCard.elecSubAccount?.type)
        assertEquals(25.00, multiSubCard.elecBalanceYuan, 0.001)

        // 若子账户余额为 0 但顶层 elec_accamt 非 0，应回退至 elec_accamt
        val staleSubCard = CampusCardAccount(
            account = "99990003",
            elecAccAmtFen = 1880L,
            subAccounts = listOf(
                CampusCardSubAccount(type = "999900-000", name = "电子账户", balanceFen = 0L),
            ),
        )
        assertEquals(18.80, staleSubCard.elecBalanceYuan, 0.001)
    }
}

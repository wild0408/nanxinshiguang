package com.wild0408.nanxinshiguang.data.api.icard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusCardApiLogicTest {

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
}

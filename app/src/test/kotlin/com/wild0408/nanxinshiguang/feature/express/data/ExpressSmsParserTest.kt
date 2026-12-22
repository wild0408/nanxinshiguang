package com.wild0408.nanxinshiguang.feature.express.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpressSmsParserTest {

    @Test
    fun parse_userExample1_yuantongQixianggu() {
        val sms = "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件"
        val result = ExpressSmsParser.parse(sms)

        assertEquals(1, result.size)
        val item = result.first()
        assertEquals("213-1-7599", item.pickupCode)
        assertEquals("南信大气象谷驿站", item.station)
        assertEquals("圆通快递", item.carrier)
        assertEquals("", item.platform)
        assertEquals("3861", item.trackingTail)
    }

    @Test
    fun parse_userExample2_mamaYizhanConcatenatedCodeLabel() {
        val sms = "【妈妈驿站】取货码凭取件码626377至盘城镇南信大气象谷驿站4号柜取件。有疑问联系快递员"
        val result = ExpressSmsParser.parse(sms)

        assertEquals(1, result.size)
        val item = result.first()
        assertEquals("626377", item.pickupCode)
        assertEquals("盘城镇南信大气象谷驿站4号柜", item.station)
        assertEquals("妈妈驿站", item.carrier)
        assertEquals("", item.platform)
    }

    @Test
    fun parse_userExample3_mamaYizhanWithYundaCarrier() {
        val sms = "【妈妈驿站】取货码354687，您有韵达快递包裹，已到盘城镇南信大气象谷驿站4号柜"
        val result = ExpressSmsParser.parse(sms)

        assertEquals(1, result.size)
        val item = result.first()
        assertEquals("354687", item.pickupCode)
        assertEquals("盘城镇南信大气象谷驿站4号柜", item.station)
        assertEquals("韵达快递", item.carrier)
        assertEquals("妈妈驿站", item.platform)
    }

    @Test
    fun parse_userExample4_yixiaogeZtoWende() {
        val sms = "【驿小哥】您好，您的中通快递3120已到南信大东苑文德楼驿站，可凭53-5-8238到店南京信息工程大学文德楼店提取。"
        val result = ExpressSmsParser.parse(sms)

        assertEquals(1, result.size)
        val item = result.first()
        assertEquals("53-5-8238", item.pickupCode)
        assertEquals("南信大东苑文德楼驿站", item.station)
        assertEquals("中通快递", item.carrier)
        assertEquals("驿小哥", item.platform)
        assertEquals("3120", item.trackingTail)
    }

    @Test
    fun parse_commonCampusFormats_cainiaoFengchaoTuxiJdSfPost() {
        val cases = listOf(
            Triple(
                "【菜鸟驿站】您的韵达包裹已到南京信息工程大学中苑菜鸟驿站，请凭取件码 12-3-4567 于21:00前取件，详询13812345678。",
                "12-3-4567",
                "南京信息工程大学中苑菜鸟驿站",
            ),
            Triple(
                "【丰巢】请凭取件码829104至南信大西苑丰巢柜取出您的顺丰快递。",
                "829104",
                "南信大西苑丰巢柜",
            ),
            Triple(
                "【丰巢科技】您的中通包裹已存入南京信息工程大学东苑1号丰巢柜，取件码：654321。",
                "654321",
                "南京信息工程大学东苑1号丰巢柜",
            ),
            Triple(
                "【近邻宝】您的京东包裹已放至南信大文德楼北侧近邻宝快递柜，凭取件码901234开箱取件。",
                "901234",
                "南信大文德楼北侧近邻宝快递柜",
            ),
            Triple(
                "【兔喜生活】您的极兔快递已到南信大中苑兔喜超市，凭取件码B2-1089取件。",
                "B2-1089",
                "南信大中苑兔喜超市",
            ),
            Triple(
                "【中国邮政】您有邮件已到南信大邮政收发室，请凭提货码672819领取。",
                "672819",
                "南信大邮政收发室",
            ),
            Triple(
                "【顺丰速运】您的快件已投放至南信大东苑顺丰快递柜，请凭取件码849201及时领取。",
                "849201",
                "南信大东苑顺丰快递柜",
            ),
            Triple(
                "【中邮速递易】凭开箱码482910到南信大图书馆旁速递易柜取件。",
                "482910",
                "南信大图书馆旁速递易柜",
            ),
            Triple(
                "【菜鸟】您的包裹已到达南信大西苑菜鸟驿站，取件码：A-12-304，请尽快领取。",
                "A-12-304",
                "南信大西苑菜鸟驿站",
            ),
        )

        cases.forEach { (sms, expectedCode, expectedStation) ->
            val parsed = ExpressSmsParser.parse(sms)
            assertEquals(1, parsed.size, "Expected 1 parcel for: $sms")
            assertEquals(expectedCode, parsed.first().pickupCode, "Wrong pickup code for: $sms")
            assertEquals(expectedStation, parsed.first().station, "Wrong station for: $sms")
        }
    }

    @Test
    fun parse_multiCodeSingleSms_splitsIntoSeparateItems() {
        val sms = "【菜鸟驿站】您有2个包裹已到南信大东苑驿站，取件码1-2-3045、1-2-3046，请于20:00前领取。"
        val result = ExpressSmsParser.parse(sms)

        assertEquals(2, result.size)
        assertEquals(listOf("1-2-3045", "1-2-3046"), result.map { it.pickupCode })
        assertTrue(result.all { it.station == "南信大东苑驿站" })
    }

    @Test
    fun parseBatch_parsesAllFourUserExamplesTogether() {
        val batch = """
            【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件
            【妈妈驿站】取货码凭取件码626377至盘城镇南信大气象谷驿站4号柜取件。有疑问联系快递员
            【妈妈驿站】取货码354687，您有韵达快递包裹，已到盘城镇南信大气象谷驿站4号柜
            【驿小哥】您好，您的中通快递3120已到南信大东苑文德楼驿站，可凭53-5-8238到店南京信息工程大学文德楼店提取。
        """.trimIndent()

        val result = ExpressSmsParser.parseBatch(batch)
        assertEquals(4, result.size)
        assertEquals(
            listOf("213-1-7599", "626377", "354687", "53-5-8238"),
            result.map { it.pickupCode },
        )
    }

    @Test
    fun parse_rejectsNonExpressMessages() {
        val nonExpress = listOf(
            "【支付宝】验证码583920，用于登录验证，请勿泄露给他人。",
            "【中国移动】您尾号8841的手机号当前话费余额为32.50元，详询10086。",
            "【建设银行】您尾号1234的储蓄卡2026-12-22收入人民币500.00元，余额1200.00元。",
            "【菜鸟驿站】您的包裹已由本人签收，感谢使用菜鸟驿站！",
            "【顺丰速运】您的快件已完成取件，如有疑问请致电95338。",
            "【京东】登录验证码839201，5分钟内有效，切勿泄露。",
            "明天下午2点在文德楼N201开会，别忘了带电脑。",
        )

        nonExpress.forEach { sms ->
            val result = ExpressSmsParser.parse(sms)
            assertTrue(result.isEmpty(), "Should reject non-express SMS: $sms, got: $result")
        }
    }

    @Test
    fun extractCampusMapQuery_normalizesNuistStationNames() {
        assertEquals("气象谷", ExpressSmsParser.extractCampusMapQuery("南信大气象谷驿站"))
        assertEquals("气象谷", ExpressSmsParser.extractCampusMapQuery("盘城镇南信大气象谷驿站4号柜"))
        assertEquals("文德楼", ExpressSmsParser.extractCampusMapQuery("南信大东苑文德楼驿站"))
    }
}

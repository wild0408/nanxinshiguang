package com.wild0408.nanxinshiguang.feature.pocketuni.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketUniTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun signer_generatesValidAesCbcXSignAndDecryptsRoundTrip() {
        val sign1 = PocketUniSigner.generateXSign(timestampSeconds = 1796230000L, echo = "AbCdEf0123456789")
        val sign2 = PocketUniSigner.generateXSign(timestampSeconds = 1796230000L, echo = "AbCdEf0123456789")

        assertNotEquals("随机 IV 应使每次签名输出不同", sign1, sign2)
        val decrypted = PocketUniSigner.decryptXSign(sign1)
        assertEquals(
            """{"echo":"AbCdEf0123456789","timestamp":"1796230000","client":"web"}""",
            decrypted,
        )
    }

    @Test
    fun parseLoginResult_handlesSuccessAndSms2faAndFailure() {
        val okJson = json.parseToJsonElement(
            """
            {
              "code": 0,
              "message": "成功",
              "data": {
                "token": "tok_sample_123",
                "sid": 223825283317760,
                "deadline": "2026-12-31 23:59:59",
                "mobileLogin": {"needCheck": false},
                "baseUserInfo": {
                  "id": 10001,
                  "sid": 223825283317760,
                  "username": "202500000001",
                  "realname": "测试同学",
                  "roleAliasName": "学生",
                  "degreeName": "普通本科"
                }
              }
            }
            """.trimIndent(),
        ).jsonObject

        val ok = PocketUniParser.parseLoginResult(okJson, "202500000001", PocketUniConstants.NUIST_SID)
        assertTrue(ok is PocketUniLoginResult.Success)
        ok as PocketUniLoginResult.Success
        assertEquals("tok_sample_123", ok.token)
        assertEquals(PocketUniConstants.NUIST_SID, ok.sid)
        assertEquals("测试同学", ok.user?.realname)

        val smsJson = json.parseToJsonElement(
            """
            {
              "code": 0,
              "message": "需要验证",
              "data": {
                "sid": 223825283317760,
                "mobileLogin": {
                  "needCheck": true,
                  "confirmPhone": "13800138000",
                  "phone": "138****8000"
                }
              }
            }
            """.trimIndent(),
        ).jsonObject
        val sms = PocketUniParser.parseLoginResult(smsJson, "202500000001", PocketUniConstants.NUIST_SID)
        assertTrue(sms is PocketUniLoginResult.NeedSmsVerification)
        sms as PocketUniLoginResult.NeedSmsVerification
        assertEquals("13800138000", sms.confirmPhone)
        assertEquals("138****8000", sms.maskedPhone)

        val failJson = json.parseToJsonElement(
            """{"code": 500, "message": "账号或密码错误", "data": {}}""",
        ).jsonObject
        val fail = PocketUniParser.parseLoginResult(failJson, "202500000001", PocketUniConstants.NUIST_SID)
        assertTrue(fail is PocketUniLoginResult.Failure)
        assertEquals("账号或密码错误", (fail as PocketUniLoginResult.Failure).message)
    }

    @Test
    fun parseQrPollResult_handlesWaitingAndConfirmed() {
        val waiting = PocketUniParser.parseQrPollResult(
            json.parseToJsonElement("""{"code": 9404, "message": "waiting", "data": {}}""").jsonObject,
        )
        assertEquals(PocketUniQrPollResult.Waiting, waiting)

        val confirmed = PocketUniParser.parseQrPollResult(
            json.parseToJsonElement(
                """{"code": 0, "message": "成功", "data": {"token": "qr_tok_999", "sid": 223825283317760, "deadline": "2026-12-31"}}""",
            ).jsonObject,
        )
        assertTrue(confirmed is PocketUniQrPollResult.Confirmed)
        assertEquals("qr_tok_999", (confirmed as PocketUniQrPollResult.Confirmed).token)
    }

    @Test
    fun parseCreditSummaryAndCategories_preservesRawCreditValues() {
        val summaryObj = json.parseToJsonElement(
            """
            {
              "totalCredit": 88,
              "activityCredit": 48.5,
              "applyCredit": 39.5,
              "pai": {"rank": 12, "over": 95.2, "level": "A"}
            }
            """.trimIndent(),
        ).jsonObject
        val summary = PocketUniParser.parseCreditSummary(summaryObj, nowEpochMs = 1234L)
        assertEquals(88.0, summary.totalCredit, 0.001)
        assertEquals(48.5, summary.activityCredit, 0.001)
        assertEquals(39.5, summary.applyCredit, 0.001)
        assertEquals(12, summary.rank)
        assertEquals("A", summary.level)

        val catsObj = json.parseToJsonElement(
            """
            {
              "credit": 48.5,
              "list": [
                {"ids": [101], "name": "思想成长", "credit": 20.0, "isOther": false},
                {"ids": [102], "name": "文体艺术", "credit": 18.5, "isOther": false},
                {"ids": [103], "name": "零散项A", "credit": 4.0, "isOther": true},
                {"ids": [104], "name": "零散项B", "credit": 6.0, "isOther": true}
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val cats = PocketUniParser.parseCreditCategories(catsObj)
        assertEquals(3, cats.size)
        assertEquals(101L, cats[0].id)
        assertEquals("其他", cats[2].name)
        assertTrue(cats[2].isOther)
        assertEquals(10.0, cats[2].credit, 0.001)
    }

    @Test
    fun parseActivityListAndDetail_normalizesLogoAndParsesActionButtons() {
        val listObj = json.parseToJsonElement(
            """
            {
              "pageInfo": {"count": 25, "total": 3, "page": 1, "limit": 12},
              "list": [
                {
                  "id": 390688822853632,
                  "name": "示例文体活动",
                  "logo": "https://img.pocketuni.net//lzlg/sys_pic/activity_wtys.png?imageView2/0/w/125/h/125",
                  "credit": 2,
                  "puAmount": 0,
                  "allowUserCount": 20,
                  "startTime": "2026-12-02 20:00:00",
                  "endTime": "2026-12-02 22:00:00",
                  "statusName": "进行中",
                  "startTimeValue": "报名中"
                }
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val page = PocketUniParser.parseActivityList(listObj, page = 1, limit = 12)
        assertEquals(1, page.items.size)
        assertTrue(page.hasMore)
        assertEquals(
            "https://img.pocketuni.net/lzlg/sys_pic/activity_wtys.png",
            page.items[0].logoUrl,
        )

        val detailObj = json.parseToJsonElement(
            """
            {
              "iscreator": false,
              "baseInfo": {
                "id": 390688822853632,
                "name": "示例文体活动",
                "logo": "https://img.pocketuni.net//a.png",
                "statusName": "未开始",
                "credit": 2.0,
                "puAmount": 1,
                "startTime": "2026-12-05 18:00:00",
                "endTime": "2026-12-05 20:00:00",
                "joinStartTime": "2026-12-01 08:00:00",
                "joinEndTime": "2026-12-05 17:00:00",
                "allowUserCount": 50,
                "joinUserCount": 18,
                "signInUserCount": 5,
                "signOutUserCount": 2,
                "needSignOut": true,
                "description": "<p>欢迎报名参加&nbsp;<strong>示例活动</strong><br/>请准时到场</p>",
                "address": "大学生活动中心",
                "categoryName": "文体艺术",
                "levelName": "校级"
              },
              "buttonInfo": {
                "1": {"name": "我要报名", "event": "join"}
              }
            }
            """.trimIndent(),
        ).jsonObject
        val detail = PocketUniParser.parseActivityDetail(detailObj, fallbackId = 1L)
        assertTrue(detail.canJoin)
        assertFalse(detail.canDirectCancel)
        assertEquals(50, detail.allowUserCount)
        assertEquals(18, detail.joinUserCount)
        assertEquals(5, detail.signInUserCount)
        assertEquals(2, detail.signOutUserCount)
        assertEquals(2.0, detail.credit, 0.001)
        assertEquals("大学生活动中心", detail.address)
        assertEquals("欢迎报名参加 示例活动\n请准时到场", detail.description)

        // 兼容 buttonInfo 为 JSON 数组（buttonInfo[1]）的返回形态
        val arrayButtonObj = json.parseToJsonElement(
            """
            {
              "iscreator": false,
              "baseInfo": {
                "id": 390688822853633,
                "name": "数组按钮示例活动",
                "allowUserCount": 30,
                "joinUserCount": 10
              },
              "buttonInfo": [
                {"name": "分享", "event": "share"},
                {"name": "取消报名", "event": "cancel"}
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val arrayDetail = PocketUniParser.parseActivityDetail(arrayButtonObj, fallbackId = 2L)
        assertTrue(arrayDetail.canDirectCancel)
        assertEquals("取消报名", arrayDetail.buttonName)
    }
}

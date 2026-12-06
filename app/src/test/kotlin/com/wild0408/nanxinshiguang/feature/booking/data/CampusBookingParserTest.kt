package com.wild0408.nanxinshiguang.feature.booking.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusBookingParserTest {

    @Test
    fun parseEventDetail_extractsPermissionsAndBookWay() {
        val raw = """
            {
              "status": 0,
              "message": "success",
              "data": {
                "id": "fc5379ac197b421940fffa4c99723e11",
                "name": "体育馆二楼羽毛球",
                "content": "<p>请穿着运动鞋入场<br/>提前十分钟签到</p>",
                "status": 1,
                "needPay": 0,
                "needApproval": 0,
                "needForm": 0,
                "needSign": 1,
                "needMeeting": 0,
                "bookPermissionStatus": 1,
                "type": { "id": "t1", "code": "sports", "bookWay": 2 }
              },
              "extdata": { "isRenew": 0, "isOpensSign": 1, "isOpenCancel": 1 }
            }
        """.trimIndent()

        val env = CampusBookingParser.parseEnvelope(raw)
        assertNotNull(env)
        assertTrue(env!!.isSuccess)

        val detail = CampusBookingParser.parseEventDetail(env)
        assertNotNull(detail)
        assertEquals("体育馆二楼羽毛球", detail!!.name)
        assertEquals(2, detail.bookWay)
        assertTrue(detail.hasPermission)
        assertTrue(detail.canDirectBook)
        assertNull(detail.restrictionNotice)
        assertEquals("请穿着运动鞋入场\n提前十分钟签到", detail.content)
        assertTrue(detail.isOpenCancel)
        assertTrue(detail.isOpenSign)
    }

    @Test
    fun parseEventDetail_handlesRestrictedFacultyVenue() {
        val raw = """
            {
              "status": 0,
              "message": "success",
              "data": {
                "id": "1d1fe1fffafad7a5509d4b448f594685",
                "name": "会议室预约",
                "content": "",
                "status": 1,
                "needPay": 0,
                "needApproval": 1,
                "needForm": 1,
                "bookPermissionStatus": 0,
                "type": { "bookWay": 1 }
              }
            }
        """.trimIndent()

        val detail = CampusBookingParser.parseEventDetail(CampusBookingParser.parseEnvelope(raw)!!)!!
        assertEquals(1, detail.bookWay)
        assertFalse(detail.hasPermission)
        assertFalse(detail.canDirectBook)
        assertNotNull(detail.restrictionNotice)
        assertTrue(detail.restrictionNotice!!.contains("无该场馆预约权限"))
    }

    @Test
    fun parseRules_formatsOpenAndLimitRules() {
        val raw = """
            {
              "status": 0,
              "message": "success",
              "data": [
                {
                  "categoryCode": "bookOpenRule",
                  "definitionCode": "openDate",
                  "definitionName": "开放日期设置",
                  "itemCode": "day_cycle",
                  "formData": {"days": 1, "time": "06:00", "openStartTime": "", "openEndTime": ""}
                },
                {
                  "categoryCode": "bookOpenRule",
                  "definitionCode": "openStartTime",
                  "definitionName": "开放开始时间",
                  "itemCode": "publish_is_open",
                  "formData": {"whether": "1"}
                },
                {
                  "categoryCode": "bookOpenRule",
                  "definitionCode": "opentEndTime",
                  "definitionName": "开放截止时间",
                  "itemCode": "no_end",
                  "formData": {"whether": "1"}
                },
                {
                  "categoryCode": "bookOpenRule",
                  "definitionCode": "openTimeEveryDay",
                  "definitionName": "每天的开放时间",
                  "itemCode": "day_open",
                  "formData": {"startTime": "07:30", "endTime": "23:00", "type": "0"}
                },
                {
                  "categoryCode": "limitRule",
                  "definitionCode": "oneResBookSlotsLimit",
                  "definitionName": "单次单资源预约[时段数]限制",
                  "itemCode": "limit_res_slots",
                  "formData": {"oneResBookSlots": 1}
                },
                {
                  "categoryCode": "limitRule",
                  "definitionCode": "dayBookTimesLimit",
                  "definitionName": "[每天]预约次数限制",
                  "itemCode": "no_limit_day_times",
                  "formData": {"whether": "1"}
                },
                {
                  "categoryCode": "limitRule",
                  "definitionCode": "dayBookTimes",
                  "definitionName": "每日预约次数限制",
                  "itemCode": "limit_day_times",
                  "formData": "{\"limit\":2}"
                }
              ]
            }
        """.trimIndent()

        val rules = CampusBookingParser.parseRuleList(CampusBookingParser.parseEnvelope(raw)!!)
        assertEquals(6, rules.size)
        assertEquals("提前 1 天开放预约（每日 06:00 放号）", rules[0].summary)
        assertEquals("开放开始：发布即开放", rules[1].summary)
        assertEquals("开放截止：长期有效（无截止）", rules[2].summary)
        assertEquals("每天开放时间：07:30 - 23:00", rules[3].summary)
        assertEquals("单次单场地最多预约 1 个时段", rules[4].summary)
        assertEquals("每日最多预约 2 次", rules[5].summary)
    }

    @Test
    fun parseCourtSlots_parsesAvailableAndBookedSlots() {
        val raw = """
            {
              "status": 0,
              "message": "success",
              "data": {
                "list": [
                  {
                    "id": "res-01",
                    "name": "1号羽毛球场",
                    "status": 1,
                    "slotInfo": [
                      {
                        "scheduleId": "sch-1",
                        "slotId": "slot-1",
                        "slotOrder": 1,
                        "startTime": "08:00",
                        "endTime": "09:00",
                        "slotName": "08:00-09:00",
                        "capacity": 1,
                        "status": 0,
                        "reason": "",
                        "bookedNums": 0,
                        "reserveNums": 1,
                        "price": ""
                      },
                      {
                        "scheduleId": "sch-1",
                        "slotId": "slot-2",
                        "slotOrder": 2,
                        "startTime": "09:00",
                        "endTime": "10:00",
                        "slotName": "09:00-10:00",
                        "capacity": 1,
                        "status": 1,
                        "reason": "已被预约",
                        "bookedNums": 1,
                        "reserveNums": 0,
                        "price": ""
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val courts = CampusBookingParser.parseCourtSlots(CampusBookingParser.parseEnvelope(raw)!!)
        assertEquals(1, courts.size)
        assertEquals("1号羽毛球场", courts[0].name)
        assertEquals(1, courts[0].availableCount)
        assertTrue(courts[0].slots[0].isAvailable)
        assertEquals("1", courts[0].slots[0].slotOrder)
        assertFalse(courts[0].slots[1].isAvailable)
        assertEquals("已被预约", courts[0].slots[1].unavailableLabel)
    }

    @Test
    fun parseSpaceResources_extractsRoomMetadataAndProperties() {
        val raw = """
            {
              "status": 0,
              "message": "success",
              "data": [
                {
                  "id": "room-101",
                  "name": "西苑一站式研讨室 101",
                  "capacity": 12,
                  "address": "西苑宿舍楼一楼",
                  "owner": "社区辅导员",
                  "contacts": "58731234",
                  "propertyList": [{"name": "投影仪"}, {"name": "白板"}],
                  "bookSlotList": [
                    {
                      "scheduleId": "s1",
                      "slotId": "sl1",
                      "slotOrder": "1",
                      "startTime": "14:00",
                      "endTime": "16:00",
                      "status": 0,
                      "reason": ""
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val rooms = CampusBookingParser.parseSpaceResources(CampusBookingParser.parseEnvelope(raw)!!)
        assertEquals(1, rooms.size)
        assertEquals("西苑一站式研讨室 101", rooms[0].name)
        assertEquals(12, rooms[0].capacity)
        assertEquals(listOf("投影仪", "白板"), rooms[0].properties)
        assertEquals(1, rooms[0].availableCount)
    }

    @Test
    fun parseSubmitAndMineDetail_extractsBookMineIdAndQrCode() {
        val submitRaw = """
            {
              "status": 0,
              "message": "success",
              "data": "/wechat/book/result?id=mine-abc-123&noPay=1",
              "extdata": { "id": "mine-abc-123" }
            }
        """.trimIndent()
        val submitRes = CampusBookingParser.parseSubmitResult(CampusBookingParser.parseEnvelope(submitRaw)!!)
        assertEquals("mine-abc-123", submitRes.bookMineId)

        val detailRaw = """
            {
              "status": 0,
              "message": "success",
              "data": {
                "mine": {
                  "id": "mine-abc-123",
                  "eventId": "fc5379ac197b421940fffa4c99723e11",
                  "eventName": "体育馆二楼羽毛球",
                  "bookCode": "BK20261203001",
                  "userName": "测试同学",
                  "status": 1,
                  "statusDesc": "待使用",
                  "bookStatus": 1,
                  "createTime": "2026-12-03 08:10:00",
                  "bookDates": ["2026-12-04"],
                  "bookDateSlots": ["2026-12-04 18:00-19:00"],
                  "resourceNames": ["3号场"]
                },
                "resRecords": [
                  {
                    "resourceName": "3号场",
                    "dateRecords": [
                      {
                        "bookDate": "2026-12-04",
                        "slotRecords": [
                          {
                            "bookSlot": "18:00-19:00",
                            "recordNum": "REC-8899",
                            "qrCode": "NUIST-SIGN-QR-8899"
                          }
                        ]
                      }
                    ]
                  }
                ]
              },
              "extdata": { "isOpenCancel": 1 }
            }
        """.trimIndent()

        val detail = CampusBookingParser.parseMineDetail(CampusBookingParser.parseEnvelope(detailRaw)!!)
        assertNotNull(detail)
        assertEquals("BK20261203001", detail!!.mine.bookCode)
        assertTrue(detail.mine.isPendingUse)
        assertTrue(detail.mine.canCancel)
        assertTrue(detail.isOpenCancel)
        assertEquals(1, detail.qrRecords.size)
        assertEquals("NUIST-SIGN-QR-8899", detail.qrRecords[0].qrCode)
        assertEquals("REC-8899", detail.qrRecords[0].recordNum)
    }

    @Test
    fun parseEnvelope_handlesBusinessErrorAndHtml() {
        val errEnv = CampusBookingParser.parseEnvelope("""{"status": 9998, "message": "当日预约次数已达上限", "data": null}""")
        assertNotNull(errEnv)
        assertFalse(errEnv!!.isSuccess)
        assertEquals("当日预约次数已达上限", errEnv.message)

        val htmlEnv = CampusBookingParser.parseEnvelope("<html><body>Login</body></html>")
        assertNull(htmlEnv)
    }

    @Test
    fun catalog_onlyContainsStudentAccessibleVenuesAndNeverUsesRootUrl() {
        assertEquals(4, CampusBookingCatalog.categories.size)
        assertEquals(10, CampusBookingCatalog.allVenues.size)
        // 已移除仅面向教职工的会议室与教职工团体场地
        assertNull(CampusBookingCatalog.findByEventId("1d1fe1fffafad7a5509d4b448f594685"))
        assertNull(CampusBookingCatalog.findByEventId("3824fa77e833eaa03ac6b93668389132"))
        assertNull(CampusBookingCatalog.findByEventId("a81e92fd76c50409b35d37324ac2428b"))
        assertTrue(CampusBookingCatalog.categories.last().collapsedByDefault)
        assertTrue(CampusBookingCatalog.PORTAL_ENTRY_URL.endsWith("/wechat/bookingPortal/portal.html"))
        assertFalse(CampusBookingCatalog.PORTAL_ENTRY_URL.endsWith("meeting.nuist.edu.cn/"))
    }

    @Test
    fun aggregator_groupsByTimeSlotAndSortsCourtsNaturally() {
        val slotMorningClosed = BookingTimeSlot(
            scheduleId = "s1", slotId = "sl1", slotOrder = "1",
            startTime = "08:30", endTime = "09:30", slotName = "",
            capacity = 1, status = -1, reason = "", bookedNums = 0, reserveNums = 0,
            price = "", startDate = "", endDate = "",
        )
        val slotEveningFree = BookingTimeSlot(
            scheduleId = "s1", slotId = "sl2", slotOrder = "2",
            startTime = "18:30", endTime = "19:30", slotName = "",
            capacity = 1, status = 0, reason = "", bookedNums = 0, reserveNums = 1,
            price = "", startDate = "", endDate = "",
        )
        val slotAfternoonBooked = BookingTimeSlot(
            scheduleId = "s1", slotId = "sl3", slotOrder = "3",
            startTime = "14:30", endTime = "15:30", slotName = "",
            capacity = 1, status = 1, reason = "", bookedNums = 1, reserveNums = 0,
            price = "", startDate = "", endDate = "",
        )

        val courts = listOf(
            BookingResourceSlots("c10", "场地10", 1, listOf(slotMorningClosed, slotEveningFree, slotAfternoonBooked)),
            BookingResourceSlots("c2", "场地2", 1, listOf(slotMorningClosed, slotEveningFree, slotAfternoonBooked)),
            BookingResourceSlots("c1", "场地1", 1, listOf(slotMorningClosed, slotAfternoonBooked)),
        )

        val groups = CampusBookingAggregator.groupByTimeSlot(courts)
        assertEquals(3, groups.size)
        // 按开始时间排序：08:30 -> 14:30 -> 18:30
        assertEquals("08:30-09:30", groups[0].displayTimeRange)
        assertEquals(BookingDayPeriod.MORNING, groups[0].period)
        assertFalse(groups[0].hasAvailable)
        assertEquals("已过/未开放", groups[0].unavailableStatusLabel)

        assertEquals("14:30-15:30", groups[1].displayTimeRange)
        assertEquals(BookingDayPeriod.AFTERNOON, groups[1].period)
        assertFalse(groups[1].hasAvailable)
        assertEquals("已约满", groups[1].unavailableStatusLabel)

        assertEquals("18:30-19:30", groups[2].displayTimeRange)
        assertEquals(BookingDayPeriod.EVENING, groups[2].period)
        assertTrue(groups[2].hasAvailable)
        // 场地自然序：场地2 排在 场地10 前面
        assertEquals(listOf("场地2", "场地10"), groups[2].availableCourts.map { it.resourceName })

        // 按场地排序：有空余的场地排在已约满场地前
        val sortedCourts = CampusBookingAggregator.sortCourtsByAvailability(courts)
        assertEquals(listOf("场地2", "场地10", "场地1"), sortedCourts.map { it.name })
    }
}

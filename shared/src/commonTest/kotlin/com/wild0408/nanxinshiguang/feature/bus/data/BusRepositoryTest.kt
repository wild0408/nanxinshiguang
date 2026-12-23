package com.wild0408.nanxinshiguang.feature.bus.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BusRepositoryTest {
    @Test
    fun mapBoundsProjectToImageEdges() {
        val southWest = projectBusCoordinate(LONGITUDE_MIN, LATITUDE_MIN)
        assertEquals(0f, southWest.x)
        assertEquals(1f, southWest.y)
        assertTrue(southWest.inBounds)

        val northEast = projectBusCoordinate(LONGITUDE_MAX, LATITUDE_MAX)
        assertEquals(1f, northEast.x)
        assertEquals(0f, northEast.y)
        assertTrue(northEast.inBounds)
    }

    @Test
    fun coordinatesOutsideMapAreFlaggedInsteadOfPinned() {
        val outside = projectBusCoordinate(120.0, 31.0)
        assertFalse(outside.inBounds, "底图范围外的坐标应被标记越界，而不是钉在边缘伪装成图内车辆")
        assertTrue(outside.x in 0f..1f)
        assertTrue(outside.y in 0f..1f)
    }

    @Test
    fun nonFiniteCoordinatesAreNotInBounds() {
        assertFalse(projectBusCoordinate(Double.NaN, 32.2).inBounds)
    }

    @Test
    fun atsBlockedErrorMapsToFriendlyNetworkHint() {
        val error = Exception(
            "Error Domain=NSURLErrorDomain Code=-1022 \"The resource could not be loaded because " +
                "the App Transport Security policy requires the use of a secure connection.\"",
        )
        val message = busErrorMessage(error)
        assertEquals("校园公交暂时无法连接，请检查网络后重试", message)
        assertTrue(message.length <= 24)
    }

    @Test
    fun networkErrorMapsToFriendlyNetworkHint() {
        val error = Exception("Request failed", Exception("java.net.ConnectException: Connection refused"))
        assertEquals("校园公交暂时无法连接，请检查网络后重试", busErrorMessage(error))
    }

    @Test
    fun loginErrorMapsToFriendlyLoginHint() {
        assertEquals("校园公交登录失败，请稍后重试", busErrorMessage(Exception("公交接口登录失败")))
        assertEquals("校园公交登录失败，请稍后重试", busErrorMessage(Exception("会话已过期")))
    }

    @Test
    fun unknownOrBlankErrorUsesShortFallback() {
        assertEquals("校园公交刷新失败，请稍后重试", busErrorMessage(null))
        assertEquals("校园公交刷新失败，请稍后重试", busErrorMessage(Exception("")))
        val message = busErrorMessage(Exception("x".repeat(500)))
        assertEquals("校园公交刷新失败，请稍后重试", message)
        assertTrue(message.length <= 24)
    }
}

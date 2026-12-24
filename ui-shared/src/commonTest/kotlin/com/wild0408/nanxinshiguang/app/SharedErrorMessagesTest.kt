package com.wild0408.nanxinshiguang.app

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedErrorMessagesTest {

    @Test
    fun mapsCfNetworkAndKtorErrorsToConciseChinese() {
        val cfNetwork = RuntimeException(
            "Exception in http request: Error Domain=kCFErrorDomainCFNetwork Code=310 \"(null)\" " +
                "UserInfo={_NSURLErrorNWPathKey=satisfied (Path is satisfied), interface: en0}",
        )
        assertEquals("网络连接失败，请检查网络后重试", friendlyErrorMessage(cfNetwork, "公告详情加载失败"))

        val proxy = RuntimeException("HTTP proxy connection timed out")
        assertEquals("网络连接失败，请检查网络后重试", friendlyErrorMessage(proxy, "公告详情加载失败"))
    }

    @Test
    fun keepsChineseBusinessMessagesAndFallsBackForOpaqueTechnicalText() {
        assertEquals("公告链接格式无效", friendlyErrorMessage(IllegalStateException("公告链接格式无效"), "公告详情加载失败"))
        assertEquals("公告详情加载失败", friendlyErrorMessage(IllegalStateException("Something went wrong"), "公告详情加载失败"))
        assertEquals("公告详情加载失败", friendlyErrorMessage(null, "公告详情加载失败"))
    }
}

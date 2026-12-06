package com.wild0408.nanxinshiguang.feature.portal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 重定向收敛的**纯逻辑**验证。
 *
 * 去重键是**完整 URL（含 query）**。这一点很关键：
 * 双创换票正是靠 query 推进的（`?ticket=x` → 无 query → `...Redirect`），
 * 若按路径去重会把正常流程误判成环。
 */
class RedirectLoopGuardTest {

    @Test
    fun allowsTicketDrivenChainWithSamePathPrefix() {
        // 实测真实流程：路径前缀相同，但各步 URL 不同
        val visited = HashSet<String>()
        val chain = listOf(
            "https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin?ticket=ST-123",
            "https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin",
            "https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLoginRedirect",
            "https://cxcyjy.nuist.edu.cn/pt/System/User/LoginRole",
        )
        chain.forEach { assertTrue("should allow $it", visited.add(it)) }
        assertEquals(4, visited.size)
    }

    @Test
    fun detectsExactUrlRepeat() {
        val visited = HashSet<String>()
        val url = "https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin"
        assertTrue(visited.add(url))
        // 完全相同的 URL 再次出现 = 真死循环
        assertFalse(visited.add(url))
    }

    @Test
    fun authserverHopIsDistinct() {
        val visited = HashSet<String>()
        assertTrue(visited.add("https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin"))
        assertTrue(visited.add("https://authserver.nuist.edu.cn/authserver/login?service=x"))
        assertTrue(visited.add("https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin?ticket=y"))
    }
}

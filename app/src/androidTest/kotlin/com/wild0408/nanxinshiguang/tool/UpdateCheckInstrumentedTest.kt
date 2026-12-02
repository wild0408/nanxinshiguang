package com.wild0408.nanxinshiguang.tool

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wild0408.nanxinshiguang.data.model.UpdateSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 在真实设备/模拟器上验证"检查更新"的完整链路。
 *
 * 单测（androidUnitTest）跑在 JVM 上，`Build.SUPPORTED_ABIS` 为空、也没有真实 TLS 栈，
 * 因此无法覆盖"按设备 ABI 选包 + 真实网络"这一段；这里补上。
 *
 * 用例只打印结果、不断言具体版本号，避免每次发版失效；同时把结果打到 logcat，
 * 便于在无法读取测试输出时用 `adb logcat -d -s UpdateCheckIT` 查看。
 */
@RunWith(AndroidJUnit4::class)
class UpdateCheckInstrumentedTest {

    @Test
    fun checkUpdateReachesServerAndReportsStatus() = runBlocking {
        for (source in UpdateSource.entries) {
            val status: UpdateStatus = UpdateChecker().checkUpdate(
                currentVersionName = "1.0.0",
                source = source,
            )
            Log.i(TAG, "SOURCE=$source RESULT=$status")
            println("SOURCE=$source RESULT=$status")

            if (status is UpdateStatus.Error) {
                throw AssertionError("检查更新失败（$source）：${status.message}")
            }
            assertNotNull(status)
        }
    }

    private companion object {
        const val TAG = "UpdateCheckIT"
    }
}

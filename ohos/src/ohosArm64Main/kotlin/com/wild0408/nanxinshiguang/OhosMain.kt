package com.wild0408.nanxinshiguang

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.wild0408.nanxinshiguang.app.MultiplatformHostInfo
import com.wild0408.nanxinshiguang.app.NanxinMultiplatformRoot
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.platform.OhosNativeUiBridge
import com.wild0408.nanxinshiguang.core.ui.platform.OhosPlatformUiHost

/**
 * 鸿蒙原生 Compose 宿主入口（由 `ohosApp/entry` 中的 `XComponent` / Compose-OHOS 启动器调用）。
 */
object OhosHostRegistry {
    var nativeBridge: OhosNativeUiBridge? = null

    fun initPlatform(debugEnabled: Boolean = false) {
        AppLog.install(debugEnabled = debugEnabled) { level, tag, message, throwable ->
            println("[$level][$tag] $message")
            throwable?.printStackTrace()
        }
    }
}

@Composable
fun NanxinOhosRoot() {
    val platformHost = remember {
        OhosPlatformUiHost(bridgeProvider = { OhosHostRegistry.nativeBridge })
    }
    NanxinMultiplatformRoot(
        platformHost = platformHost,
        hostInfo = MultiplatformHostInfo(
            platformLabel = "HarmonyOS NEXT · Compose Multiplatform",
        ),
    )
}

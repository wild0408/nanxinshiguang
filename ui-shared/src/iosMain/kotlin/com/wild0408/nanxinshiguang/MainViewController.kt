package com.wild0408.nanxinshiguang

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.app.MultiplatformHostInfo
import com.wild0408.nanxinshiguang.app.NanxinMultiplatformRoot
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.platform.IosPlatformUiHost
import kotlinx.coroutines.delay
import platform.UIKit.UIViewController

/**
 * iOS 宿主进程级初始化（由 Swift `iOSApp.init()` 调用一次）。
 */
fun initIosPlatform(debugEnabled: Boolean = false) {
    AppLog.install(debugEnabled = debugEnabled) { level, tag, message, throwable ->
        println("[$level][$tag] $message")
        throwable?.printStackTrace()
    }
}

/**
 * iOS SwiftUI `ContentView` 挂载的唯一 Compose Multiplatform 入口控制器。
 */
fun MainViewController(): UIViewController {
    var holderController: UIViewController? = null
    val controller = ComposeUIViewController {
        var toastBanner by remember { mutableStateOf<String?>(null) }
        val platformHost = remember {
            IosPlatformUiHost(
                rootViewControllerProvider = { holderController },
                onToast = { toastBanner = it },
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            NanxinMultiplatformRoot(
                platformHost = platformHost,
                hostInfo = MultiplatformHostInfo(
                    platformLabel = "iOS · Compose Multiplatform",
                ),
            )

            toastBanner?.let { msg ->
                LaunchedEffect(msg) {
                    delay(2_200L)
                    if (toastBanner == msg) toastBanner = null
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xD91A1C20))
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    NexioText(
                        text = msg,
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
    holderController = controller
    return controller
}

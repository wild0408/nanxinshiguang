package com.wild0408.nanxinshiguang.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.wild0408.nanxinshiguang.app.MultiplatformHostInfo
import com.wild0408.nanxinshiguang.app.NanxinMultiplatformRoot
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.delay

fun main() = application {
    LaunchedEffect(Unit) {
        AppLog.install(debugEnabled = true) { level, tag, message, throwable ->
            println("[$level][$tag] $message")
            throwable?.printStackTrace()
        }
    }
    Window(
        onCloseRequest = ::exitApplication,
        title = "南信拾光",
        state = rememberWindowState(width = 440.dp, height = 880.dp),
    ) {
        var toast by remember { mutableStateOf<String?>(null) }
        val host = remember { DesktopPlatformUiHost(onToast = { toast = it }) }
        Box(Modifier.fillMaxSize()) {
            NanxinMultiplatformRoot(host, MultiplatformHostInfo(platformLabel = "Desktop JVM"))
            toast?.let { message ->
                LaunchedEffect(message) {
                    delay(2500)
                    toast = null
                }
                BasicText(
                    text = message,
                    style = TextStyle(color = Color.White),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp, 72.dp)
                        .background(Color(0xE6222222), RoundedCornerShape(12.dp))
                        .padding(16.dp, 10.dp),
                )
            }
        }
    }
}

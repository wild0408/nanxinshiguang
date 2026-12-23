package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.feature.booking.data.createBookingRepository

@Composable
fun LiveBooking(
    runtime: MultiplatformRuntime,
    bound: Boolean,
    onBind: () -> Unit,
    onBack: () -> Unit,
) {
    val binding by runtime.portalCredentialRepository.state.collectAsState()
    // 切换账号时同步清除旧的预约记录、场次、详情及独立会话。
    key(runtime, bound, binding) {
        val scope = rememberCoroutineScope()
        val repository = remember { runtime.createBookingRepository() }
        DisposableEffect(repository) { onDispose { repository.close() } }
        val controller = remember { CampusBookingController(scope, repository) }
        val state by controller.uiState.collectAsState()
        CampusBookingContent(state, controller.actions, onBind, onBack)
    }
}

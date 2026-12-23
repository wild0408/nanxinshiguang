package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime

@Composable
fun LivePocketUni(runtime: MultiplatformRuntime, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val controller = remember(runtime, scope) {
        PocketUniController(scope, runtime.pocketSession, runtime.portalCredentialRepository)
    }
    val auth by controller.authState.collectAsState()
    val profile by controller.profile.collectAsState()
    val summary by controller.creditSummary.collectAsState()
    val state by controller.uiState.collectAsState()
    PocketUniContent(auth, profile, summary, state, controller.actions, onBack)
}

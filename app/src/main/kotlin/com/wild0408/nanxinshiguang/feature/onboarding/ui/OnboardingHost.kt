package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingSyncSnapshot
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalBindPresentation
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalBindScreen
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.toAppStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.toAppThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.toShared
import org.koin.compose.viewmodel.koinViewModel

/**
 * Android 端引导宿主薄壳：直接复用 `ui-shared` 的 [SharedOnboardingHost]，
 * 仅通过槽位注入 Android 专属的后台同步状态胶囊、核心权限页与门户绑定 Sheet。
 */
@Composable
fun OnboardingHost(
    show: Boolean,
    mode: OnboardingExperienceMode,
    settings: AppSettingsModel,
    onStartScreenChanged: (StartScreen) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onEnableReminder: () -> Unit,
    onTriggerHomeArrival: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = koinViewModel(),
) {
    val syncSnapshot by viewModel.syncSnapshot.collectAsStateWithLifecycle()
    val portalState by viewModel.portalState.collectAsStateWithLifecycle()
    val portalProfile by viewModel.portalProfile.collectAsStateWithLifecycle()

    var showLoginSheet by remember { mutableStateOf(false) }
    var pendingLoginSuccess by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(show) {
        if (show) {
            viewModel.loadCredentials()
        }
    }

    val isAlreadyBound = portalState is PortalBindingState.Bound
    val displayUserName = syncSnapshot.userName ?: portalProfile?.name

    SharedOnboardingHost(
        show = show,
        mode = mode,
        startScreen = settings.startScreen.toShared(),
        onStartScreenChanged = { onStartScreenChanged(it.toAppStartScreen()) },
        themeMode = settings.themeMode.toShared(),
        onThemeModeChanged = { onThemeModeChanged(it.toAppThemeMode()) },
        materialLevel = settings.materialLevel,
        onMaterialLevelChanged = onMaterialLevelChanged,
        isAlreadyBound = isAlreadyBound,
        onRequestPortalLogin = { onSuccess ->
            pendingLoginSuccess = onSuccess
            showLoginSheet = true
        },
        onWelcomeContinue = {
            if (isAlreadyBound) {
                viewModel.startFullSync(forceRestart = false)
            } else {
                viewModel.warmupPublicOnly()
            }
        },
        topLeftStatusSlot = {
            AnimatedVisibility(
                visible = syncSnapshot.started,
                enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { -it / 2 }),
                exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -it / 2 }),
            ) {
                LiveSyncStatusPill(snapshot = syncSnapshot)
            }
        },
        permissionStageSlot = {
            OnboardingPermissionStage(
                userName = displayUserName,
                onEnableReminder = onEnableReminder,
            )
        },
        overlaySheetSlot = {
            if (showLoginSheet) {
                PortalBindScreen(
                    presentation = PortalBindPresentation.Sheet,
                    onBack = {
                        showLoginSheet = false
                        pendingLoginSuccess = null
                    },
                    onCompleted = {
                        showLoginSheet = false
                        viewModel.startFullSync(forceRestart = true)
                        pendingLoginSuccess?.invoke()
                        pendingLoginSuccess = null
                    },
                )
            }
        },
        userName = displayUserName,
        courseCount = syncSnapshot.courseCount,
        onTriggerHomeArrival = onTriggerHomeArrival,
        onComplete = onComplete,
        onDismiss = onComplete,
        modifier = modifier,
    )
}

@Composable
private fun LiveSyncStatusPill(snapshot: OnboardingSyncSnapshot) {
    val isDone = snapshot.isFinished
    val accent = if (isDone) Color(0xFF2E9E5B) else NexioTheme.colorScheme.primary
    val text = when {
        isDone && snapshot.courseCount > 0 -> "已同步 ${snapshot.courseCount} 门课程"
        isDone -> "校园数据已就绪"
        else -> "正在后台同步校园数据…"
    }
    Row(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.86f))
            .border(
                width = 0.75.dp,
                color = accent.copy(alpha = 0.35f),
                shape = ContinuousCapsule,
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isDone) {
            NexioIcon(
                imageVector = NexioIcons.Ok,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(ContinuousCapsule)
                    .background(accent),
            )
        }
        NexioText(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

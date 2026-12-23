package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import com.wild0408.nanxinshiguang.core.navigation.Destination

@Composable
fun QuickActionsScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
) {
    QuickActionsContent(
        onOpenTweakSchedule = { onNavigate(Destination.TweakSchedule) },
        onOpenQuickDelete = { onNavigate(Destination.QuickDelete) },
        onOpenTimeScheduleManagement = { onNavigate(Destination.TimeScheduleManagement) },
        onBack = onBack,
    )
}

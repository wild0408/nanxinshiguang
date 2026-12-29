package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.platform.isRuntimeShaderEffectSupported
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_theme_settings
import com.wild0408.nanxinshiguang.uishared.resources.nexio_haptic_feedback
import com.wild0408.nanxinshiguang.uishared.resources.nexio_interaction_section
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_frosted
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_level
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_level_summary
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_liquid
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_none
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_section
import com.wild0408.nanxinshiguang.uishared.resources.nexio_material_soft
import com.wild0408.nanxinshiguang.uishared.resources.nexio_predictive_back
import com.wild0408.nanxinshiguang.uishared.resources.nexio_predictive_back_summary
import com.wild0408.nanxinshiguang.uishared.resources.nexio_true_progressive_blur
import com.wild0408.nanxinshiguang.uishared.resources.nexio_true_progressive_blur_summary
import com.wild0408.nanxinshiguang.uishared.resources.title_appearance_settings
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

@Immutable
data class ThemeSettingsUiState(
    val themeMode: SharedThemeMode = SharedThemeMode.FOLLOW_SYSTEM,
    val materialLevel: NexioMaterialLevel = NexioMaterialLevel.Liquid,
    val trueProgressiveBlur: Boolean = true,
    val predictiveBackEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val showInteractionSection: Boolean = true,
)

@Immutable
data class ThemeSettingsActions(
    val onThemeModeChanged: (SharedThemeMode) -> Unit = {},
    val onMaterialLevelChanged: (NexioMaterialLevel) -> Unit = {},
    val onTrueProgressiveBlurChanged: (Boolean) -> Unit = {},
    val onPredictiveBackEnabledChanged: (Boolean) -> Unit = {},
    val onHapticFeedbackEnabledChanged: (Boolean) -> Unit = {},
)

@Composable
fun ThemeSettingsContent(
    uiState: ThemeSettingsUiState,
    actions: ThemeSettingsActions,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = stringResource(Res.string.item_theme_settings),
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "theme_mode") {
                SmallTitle(text = stringResource(Res.string.title_appearance_settings))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SharedThemeMode.entries.forEach { mode ->
                            ThemePreviewOptionCard(
                                mode = mode,
                                selected = uiState.themeMode == mode,
                                onClick = { actions.onThemeModeChanged(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            item(key = "glass_material") {
                SmallTitle(text = stringResource(Res.string.nexio_material_section))
                Card(modifier = Modifier.fillMaxWidth()) {
                    OverlayDropdownMenu(
                        title = stringResource(Res.string.nexio_material_level),
                        summary = stringResource(Res.string.nexio_material_level_summary),
                        entry = DropdownEntry(
                            items = NexioMaterialLevel.entries.map { level ->
                                DropdownItem(
                                    text = materialLevelLabel(level),
                                    selected = uiState.materialLevel == level,
                                    onClick = { actions.onMaterialLevelChanged(level) },
                                )
                            },
                        ),
                    )
                    AnimatedVisibility(
                        visible = uiState.materialLevel != NexioMaterialLevel.None,
                        enter = fadeIn(tween(150)) + expandVertically(
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                        exit = fadeOut(tween(100)) + shrinkVertically(
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                    ) {
                        NexioSwitchPreference(
                            checked = uiState.trueProgressiveBlur,
                            onCheckedChange = actions.onTrueProgressiveBlurChanged,
                            title = stringResource(Res.string.nexio_true_progressive_blur),
                            summary = stringResource(Res.string.nexio_true_progressive_blur_summary),
                        )
                    }
                    if (!isRuntimeShaderEffectSupported()) {
                        val compatHint = if (isRenderEffectSupported()) {
                            "当前系统版本暂不支持液态折射，已自动启用圆角磨砂玻璃效果"
                        } else {
                            "当前系统版本暂不支持实时模糊与液态折射，已自动启用圆角纯色表面"
                        }
                        NexioText(
                            text = compatHint,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        )
                    }
                }
            }

            if (uiState.showInteractionSection) {
                item(key = "interaction") {
                    SmallTitle(text = stringResource(Res.string.nexio_interaction_section))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        NexioSwitchPreference(
                            checked = uiState.predictiveBackEnabled,
                            onCheckedChange = actions.onPredictiveBackEnabledChanged,
                            title = stringResource(Res.string.nexio_predictive_back),
                            summary = stringResource(Res.string.nexio_predictive_back_summary),
                        )
                        NexioSwitchPreference(
                            checked = uiState.hapticFeedbackEnabled,
                            onCheckedChange = actions.onHapticFeedbackEnabledChanged,
                            title = stringResource(Res.string.nexio_haptic_feedback),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewOptionCard(
    mode: SharedThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = NexioTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = if (selected) primary else NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.22f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "themeCardBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) primary else NexioTheme.colorScheme.onSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "themeCardLabel",
    )
    val cardShape = ContinuousRoundedRectangle(14.dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = cardShape,
            )
            .background(NexioTheme.colorScheme.surface)
            .pressSpringClickable(
                pressedScale = 0.96f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(ContinuousRoundedRectangle(10.dp)),
        ) {
            when (mode) {
                SharedThemeMode.LIGHT -> ThemeMiniMockup(isDark = false, accent = primary)
                SharedThemeMode.DARK -> ThemeMiniMockup(isDark = true, accent = primary)
                SharedThemeMode.FOLLOW_SYSTEM -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            ThemeMiniMockup(isDark = false, accent = primary)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            ThemeMiniMockup(isDark = true, accent = primary)
                        }
                    }
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(ContinuousCapsule)
                        .background(primary),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "✓",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        NexioText(
            text = sharedThemeModeLabel(mode),
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun ThemeMiniMockup(
    isDark: Boolean,
    accent: Color,
) {
    val bg = if (isDark) Color(0xFF14161A) else Color(0xFFF3F5F8)
    val cardBg = if (isDark) Color(0xFF22262E) else Color(0xFFFFFFFF)
    val lineColor = if (isDark) Color(0xFF3A404D) else Color(0xFFD6DCE5)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(6.dp)
                .clip(ContinuousRoundedRectangle(3.dp))
                .background(accent.copy(alpha = 0.85f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(ContinuousRoundedRectangle(6.dp))
                .background(cardBg)
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(4.dp)
                    .clip(ContinuousRoundedRectangle(2.dp))
                    .background(lineColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(4.dp)
                    .clip(ContinuousRoundedRectangle(2.dp))
                    .background(lineColor.copy(alpha = 0.7f)),
            )
        }
    }
}

@Composable
private fun materialLevelLabel(level: NexioMaterialLevel): String = when (level) {
    NexioMaterialLevel.Soft -> stringResource(Res.string.nexio_material_soft)
    NexioMaterialLevel.Liquid -> stringResource(Res.string.nexio_material_liquid)
    NexioMaterialLevel.Frosted -> stringResource(Res.string.nexio_material_frosted)
    NexioMaterialLevel.None -> stringResource(Res.string.nexio_material_none)
}

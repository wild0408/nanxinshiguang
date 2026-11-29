package com.wild0408.nanxinshiguang.ui.settings

import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.AppThemeMode
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsViewModel

@Composable
fun ThemeSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.appSettings
    val languageOptions = remember {
        listOf(
            "" to "跟随系统 / Follow System",
            "zh-CN" to "简体中文",
            "zh-TW" to "繁體中文",
            "en" to "English",
        )
    }
    var selectedLanguageTag by remember {
        mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    DocumentPageScaffold(
        title = stringResource(R.string.item_theme_settings),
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
                SmallTitle(text = stringResource(R.string.title_appearance_settings))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            ThemePreviewOptionCard(
                                mode = mode,
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.onThemeModeChanged(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            item(key = "glass_material") {
                SmallTitle(text = stringResource(R.string.nexio_material_section))
                Card(modifier = Modifier.fillMaxWidth()) {
                    OverlayDropdownMenu(
                        title = stringResource(R.string.nexio_material_level),
                        summary = stringResource(R.string.nexio_material_level_summary),
                        entry = DropdownEntry(
                            items = NexioMaterialLevel.entries.map { level ->
                                DropdownItem(
                                    text = stringResource(materialLevelLabelRes(level)),
                                    selected = settings.materialLevel == level,
                                    onClick = { viewModel.onMaterialLevelChanged(level) },
                                )
                            },
                        ),
                    )
                    AnimatedVisibility(
                        visible = settings.materialLevel != NexioMaterialLevel.None,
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
                        SwitchPreference(
                            checked = settings.trueProgressiveBlur,
                            onCheckedChange = viewModel::onTrueProgressiveBlurChanged,
                            title = stringResource(R.string.nexio_true_progressive_blur),
                            summary = stringResource(R.string.nexio_true_progressive_blur_summary),
                        )
                    }
                }
            }

            item(key = "interaction") {
                SmallTitle(text = stringResource(R.string.nexio_interaction_section))
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = settings.predictiveBackEnabled,
                        onCheckedChange = viewModel::onPredictiveBackEnabledChanged,
                        title = stringResource(R.string.nexio_predictive_back),
                        summary = stringResource(R.string.nexio_predictive_back_summary),
                    )
                    SwitchPreference(
                        checked = settings.hapticFeedbackEnabled,
                        onCheckedChange = viewModel::onHapticFeedbackEnabledChanged,
                        title = stringResource(R.string.nexio_haptic_feedback),
                    )
                    OverlayDropdownMenu(
                        title = stringResource(R.string.item_language_settings),
                        entry = DropdownEntry(
                            items = languageOptions.map { (tag, label) ->
                                val isSelected = if (tag.isEmpty()) {
                                    selectedLanguageTag.isBlank()
                                } else {
                                    selectedLanguageTag.equals(tag, ignoreCase = true)
                                }
                                DropdownItem(
                                    text = label,
                                    selected = isSelected,
                                    onClick = {
                                        selectedLanguageTag = tag
                                        val locales = if (tag.isEmpty()) {
                                            LocaleListCompat.getEmptyLocaleList()
                                        } else {
                                            LocaleListCompat.forLanguageTags(tag)
                                        }
                                        AppCompatDelegate.setApplicationLocales(locales)
                                    },
                                )
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewOptionCard(
    mode: AppThemeMode,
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
    val cardShape = RoundedCornerShape(14.dp)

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
        // 微型界面示意（纯色块层次，无渐变）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            when (mode) {
                AppThemeMode.LIGHT -> ThemeMiniMockup(isDark = false, accent = primary)
                AppThemeMode.DARK -> ThemeMiniMockup(isDark = true, accent = primary)
                AppThemeMode.FOLLOW_SYSTEM -> {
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
                        .clip(CircleShape)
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
            text = stringResource(mode.labelRes),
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
                .clip(RoundedCornerShape(3.dp))
                .background(accent.copy(alpha = 0.85f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(cardBg)
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(lineColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(lineColor.copy(alpha = 0.7f)),
            )
        }
    }
}

private fun materialLevelLabelRes(level: NexioMaterialLevel): Int = when (level) {
    NexioMaterialLevel.Soft -> R.string.nexio_material_soft
    NexioMaterialLevel.Liquid -> R.string.nexio_material_liquid
    NexioMaterialLevel.Frosted -> R.string.nexio_material_frosted
    NexioMaterialLevel.None -> R.string.nexio_material_none
}

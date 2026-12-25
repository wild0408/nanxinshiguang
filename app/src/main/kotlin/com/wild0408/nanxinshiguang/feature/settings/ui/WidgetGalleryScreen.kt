package com.wild0408.nanxinshiguang.feature.settings.ui

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import com.wild0408.nanxinshiguang.widget.WidgetPinHelper
import com.wild0408.nanxinshiguang.widget.WidgetPinResult
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetProvider
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetProvider
import com.wild0408.nanxinshiguang.widget.express.ExpressWidgetProvider
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider
import kotlin.math.abs
import kotlinx.coroutines.launch
import com.haooz.softglass.shape.ContinuousCapsule

private enum class WidgetCategory(
    @StringRes val labelFormatRes: Int,
) {
    ALL(R.string.widget_gallery_cat_all),
    SCHEDULE(R.string.widget_gallery_cat_schedule),
    ELECTRICITY(R.string.widget_gallery_cat_electricity),
    BULLETIN(R.string.widget_gallery_cat_bulletin),
    EXPRESS(R.string.widget_gallery_cat_express),
}

private enum class WidgetAspectType {
    SQUARE_2X2,
    MINI_2X1,
    WIDE_4X2,
}

@Immutable
private data class WidgetGalleryItem(
    val id: String,
    val category: WidgetCategory,
    val previewKind: WidgetPreviewKind,
    val aspectType: WidgetAspectType,
    val sizeBadge: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val featureResIds: List<Int>,
    val providerClass: Class<*>,
)

private val AllGalleryWidgets: List<WidgetGalleryItem> = listOf(
    WidgetGalleryItem(
        id = "compact_today",
        category = WidgetCategory.SCHEDULE,
        previewKind = WidgetPreviewKind.COMPACT_TODAY,
        aspectType = WidgetAspectType.SQUARE_2X2,
        sizeBadge = "2×2",
        titleRes = R.string.widget_gallery_compact_title,
        descriptionRes = R.string.widget_gallery_compact_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_schedule_sync,
            R.string.widget_gallery_feat_schedule_status,
            R.string.widget_gallery_feat_schedule_theme,
        ),
        providerClass = CompactNativeProvider::class.java,
    ),
    WidgetGalleryItem(
        id = "tiny_next_class",
        category = WidgetCategory.SCHEDULE,
        previewKind = WidgetPreviewKind.TINY_NEXT_CLASS,
        aspectType = WidgetAspectType.MINI_2X1,
        sizeBadge = "2×1",
        titleRes = R.string.widget_gallery_tiny_title,
        descriptionRes = R.string.widget_gallery_tiny_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_tiny_focus,
            R.string.widget_gallery_feat_schedule_sync,
            R.string.widget_gallery_feat_schedule_theme,
        ),
        providerClass = TinyNativeProvider::class.java,
    ),
    WidgetGalleryItem(
        id = "double_days",
        category = WidgetCategory.SCHEDULE,
        previewKind = WidgetPreviewKind.DOUBLE_DAYS,
        aspectType = WidgetAspectType.WIDE_4X2,
        sizeBadge = "4×2",
        titleRes = R.string.widget_gallery_double_days_title,
        descriptionRes = R.string.widget_gallery_double_days_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_double_split,
            R.string.widget_gallery_feat_schedule_sync,
            R.string.widget_gallery_feat_schedule_theme,
        ),
        providerClass = DoubleDaysNativeProvider::class.java,
    ),
    WidgetGalleryItem(
        id = "list_vertical",
        category = WidgetCategory.SCHEDULE,
        previewKind = WidgetPreviewKind.LIST_VERTICAL,
        aspectType = WidgetAspectType.WIDE_4X2,
        sizeBadge = "4×2",
        titleRes = R.string.widget_gallery_list_vertical_title,
        descriptionRes = R.string.widget_gallery_list_vertical_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_list_scroll,
            R.string.widget_gallery_feat_schedule_status,
            R.string.widget_gallery_feat_schedule_theme,
        ),
        providerClass = ListVerticalNativeProvider::class.java,
    ),
    WidgetGalleryItem(
        id = "electricity_compact",
        category = WidgetCategory.ELECTRICITY,
        previewKind = WidgetPreviewKind.ELECTRICITY_COMPACT,
        aspectType = WidgetAspectType.SQUARE_2X2,
        sizeBadge = "2×2",
        titleRes = R.string.widget_gallery_elec_compact_title,
        descriptionRes = R.string.widget_gallery_elec_compact_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_elec_alert,
            R.string.widget_gallery_feat_elec_estimate,
            R.string.widget_gallery_feat_elec_refresh,
        ),
        providerClass = ElectricityWidgetProvider.Compact::class.java,
    ),
    WidgetGalleryItem(
        id = "electricity_detailed",
        category = WidgetCategory.ELECTRICITY,
        previewKind = WidgetPreviewKind.ELECTRICITY_DETAILED,
        aspectType = WidgetAspectType.WIDE_4X2,
        sizeBadge = "4×2",
        titleRes = R.string.widget_gallery_elec_detailed_title,
        descriptionRes = R.string.widget_gallery_elec_detailed_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_elec_estimate,
            R.string.widget_gallery_feat_elec_alert,
            R.string.widget_gallery_feat_elec_refresh,
        ),
        providerClass = ElectricityWidgetProvider.Detailed::class.java,
    ),
    WidgetGalleryItem(
        id = "bulletin",
        category = WidgetCategory.BULLETIN,
        previewKind = WidgetPreviewKind.BULLETIN,
        aspectType = WidgetAspectType.WIDE_4X2,
        sizeBadge = "4×2",
        titleRes = R.string.widget_gallery_bulletin_title,
        descriptionRes = R.string.widget_gallery_bulletin_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_bulletin_sub,
            R.string.widget_gallery_feat_bulletin_unread,
            R.string.widget_gallery_feat_bulletin_jump,
        ),
        providerClass = BulletinWidgetProvider::class.java,
    ),
    WidgetGalleryItem(
        id = "express",
        category = WidgetCategory.EXPRESS,
        previewKind = WidgetPreviewKind.EXPRESS,
        aspectType = WidgetAspectType.WIDE_4X2,
        sizeBadge = "4×2",
        titleRes = R.string.widget_gallery_express_title,
        descriptionRes = R.string.widget_gallery_express_desc,
        featureResIds = listOf(
            R.string.widget_gallery_feat_express_codes,
            R.string.widget_gallery_feat_express_pick,
            R.string.widget_gallery_feat_express_sync,
        ),
        providerClass = ExpressWidgetProvider::class.java,
    ),
)

@Composable
fun WidgetGalleryScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val romInfo = remember { RomDetector.current() }
    val isMiuiFamily = romInfo.type == RomType.HYPER_OS || romInfo.type == RomType.MIUI
    val pinSupported = remember(context) { WidgetPinHelper.isPinSupported(context) }

    var selectedCategory by remember { mutableStateOf(WidgetCategory.ALL) }
    var showMiuiPermissionDialog by remember { mutableStateOf(false) }
    var highlightManualGuide by remember { mutableStateOf(false) }

    val displayedWidgets = remember(selectedCategory) {
        if (selectedCategory == WidgetCategory.ALL) {
            AllGalleryWidgets
        } else {
            AllGalleryWidgets.filter { it.category == selectedCategory }
        }
    }

    val pagerState = rememberPagerState(initialPage = 0) { displayedWidgets.size }

    LaunchedEffect(selectedCategory) {
        pagerState.scrollToPage(0)
    }

    val safeIndex = pagerState.currentPage.coerceIn(0, (displayedWidgets.size - 1).coerceAtLeast(0))
    val currentWidget = displayedWidgets[safeIndex]

    val requestedMsg = stringResource(
        if (isMiuiFamily) R.string.widget_gallery_toast_requested_miui
        else R.string.widget_gallery_toast_requested,
    )
    val unsupportedMsg = stringResource(R.string.widget_gallery_toast_unsupported)

    DocumentPageScaffold(
        title = stringResource(R.string.widget_gallery_title),
        onBack = onBack,
        collapsedOnly = true,
        overlayContent = {
            OverlayDialog(
                show = showMiuiPermissionDialog,
                title = stringResource(R.string.widget_gallery_miui_dialog_title),
                summary = stringResource(R.string.widget_gallery_miui_dialog_body),
                onDismissRequest = { showMiuiPermissionDialog = false },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NexioTextButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { showMiuiPermissionDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    NexioTextButton(
                        text = stringResource(R.string.widget_gallery_miui_dialog_go_settings),
                        onClick = {
                            showMiuiPermissionDialog = false
                            OemSettingsNavigator.openOemAppPermissionSettings(context, romInfo)
                        },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { paddingValues, scrollBehavior, _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. 分类快速筛选胶囊行
            CategoryFilterRow(
                selectedCategory = selectedCategory,
                onSelectCategory = { category ->
                    if (category != selectedCategory) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedCategory = category
                    }
                },
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Hero 3D 翻转轮播预览舞台
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val previewWidth = (maxWidth - 32.dp).coerceIn(220.dp, 340.dp)
                val previewHeight = previewWidth / 2.05f
                val stagePadding = 22.dp

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeight + stagePadding * 2),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 柔和桌面氛围底板，衬托浅/深色卡片轮廓
                        DesktopAmbientBackdrop(
                            width = previewWidth + 16.dp,
                            height = previewHeight + 24.dp,
                        )

                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val item = displayedWidgets[page]
                            val cardModifier = when (item.aspectType) {
                                WidgetAspectType.WIDE_4X2 -> Modifier.size(previewWidth, previewHeight)
                                WidgetAspectType.SQUARE_2X2 -> Modifier.size(previewHeight)
                                WidgetAspectType.MINI_2X1 -> Modifier.size(
                                    width = previewHeight,
                                    height = previewHeight * 0.52f,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val pageOffset = (pagerState.currentPage - page) +
                                            pagerState.currentPageOffsetFraction
                                        val absOff = abs(pageOffset).coerceIn(0f, 1f)
                                        cameraDistance = 16f * density
                                        rotationY = -pageOffset * 48f
                                        val scale = 1f - 0.16f * absOff
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = 1f - 0.25f * absOff
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && absOff > 0.35f) {
                                            val blurPx = ((absOff - 0.35f) / 0.65f) * 10f * density
                                            renderEffect = BlurEffect(
                                                radiusX = blurPx,
                                                radiusY = blurPx,
                                                edgeTreatment = TileMode.Decal,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = stagePadding),
                                contentAlignment = Alignment.Center,
                            ) {
                                WidgetLivePreviewCard(
                                    kind = item.previewKind,
                                    modifier = cardModifier,
                                )
                            }
                        }
                    }

                    // 3. 交互式胶囊页码指示器
                    if (displayedWidgets.size > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        CapsulePageIndicator(
                            pageCount = displayedWidgets.size,
                            currentPage = safeIndex,
                            onSelectPage = { target ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch { pagerState.animateScrollToPage(target) }
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // 4. 当前小组件标题 + 尺寸胶囊 + 描述
                    Column(
                        modifier = Modifier
                            .widthIn(max = previewWidth)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NexioText(
                                text = stringResource(currentWidget.titleRes),
                                style = NexioTheme.textStyles.title3.copy(fontSize = 19.sp),
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousCapsule)
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.13f))
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = currentWidget.sizeBadge,
                                    style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        NexioText(
                            text = stringResource(currentWidget.descriptionRes),
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // 5. 主操作胶囊 CTA（添加到桌面）
                    val primaryColors = ButtonDefaults.buttonColorsPrimary()
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            when (WidgetPinHelper.requestPin(context, currentWidget.providerClass)) {
                                WidgetPinResult.REQUESTED -> {
                                    highlightManualGuide = false
                                    ToastManager.show(requestedMsg)
                                }
                                WidgetPinResult.NEEDS_MIUI_SHORTCUT_PERMISSION -> {
                                    showMiuiPermissionDialog = true
                                }
                                WidgetPinResult.UNSUPPORTED_LAUNCHER -> {
                                    highlightManualGuide = true
                                    ToastManager.show(unsupportedMsg)
                                }
                            }
                        },
                        colors = primaryColors,
                        insideMargin = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                    ) {
                        NexioText(
                            text = stringResource(R.string.widget_gallery_action_add),
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColors.contentColor,
                        )
                    }

                    if (!pinSupported) {
                        Spacer(modifier = Modifier.height(8.dp))
                        NexioText(
                            text = stringResource(R.string.widget_gallery_launcher_manual_hint),
                            style = NexioTheme.textStyles.footnote2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(max = previewWidth)
                                .padding(horizontal = 12.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 6. 动态特性亮点列表
                    Column(
                        modifier = Modifier
                            .widthIn(max = previewWidth)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        currentWidget.featureResIds.forEach { resId ->
                            WidgetFeatureItem(text = stringResource(resId))
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 7. 紧凑型桌面手动添加指引卡片
                    ManualAddGuideCard(
                        highlighted = highlightManualGuide,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: WidgetCategory,
    onSelectCategory: (WidgetCategory) -> Unit,
) {
    val counts = remember {
        mapOf(
            WidgetCategory.ALL to AllGalleryWidgets.size,
            WidgetCategory.SCHEDULE to AllGalleryWidgets.count { it.category == WidgetCategory.SCHEDULE },
            WidgetCategory.ELECTRICITY to AllGalleryWidgets.count { it.category == WidgetCategory.ELECTRICITY },
            WidgetCategory.BULLETIN to AllGalleryWidgets.count { it.category == WidgetCategory.BULLETIN },
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetCategory.entries.forEach { category ->
            val selected = category == selectedCategory
            val bgColor by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.surfaceContainer
                },
                animationSpec = tween(180),
                label = "chip_bg",
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.onPrimary
                } else {
                    NexioTheme.colorScheme.onSurfaceVariantSummary
                },
                animationSpec = tween(180),
                label = "chip_text",
            )
            val borderColor = if (selected) {
                Color.Transparent
            } else {
                NexioTheme.colorScheme.outline.copy(alpha = 0.16f)
            }

            Box(
                modifier = Modifier
                    .clip(ContinuousCapsule)
                    .background(bgColor)
                    .border(width = 0.6.dp, color = borderColor, shape = ContinuousCapsule)
                    .pressSpringClickable(
                        pressedScale = 0.94f,
                        hapticOnClick = false,
                        onClick = { onSelectCategory(category) },
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = stringResource(category.labelFormatRes, counts[category] ?: 0),
                    style = NexioTheme.textStyles.footnote1.withTabularNumbers(),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DesktopAmbientBackdrop(
    width: Dp,
    height: Dp,
) {
    val isDark = NexioTheme.isDark
    val primary = NexioTheme.colorScheme.primary
    val surfaceContainer = NexioTheme.colorScheme.surfaceContainer
    val stageShape = remember { ContinuousRoundedRectangle(28.dp) }
    val gradient = remember(isDark, primary, surfaceContainer) {
        Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = if (isDark) 0.16f else 0.10f),
                primary.copy(alpha = if (isDark) 0.05f else 0.03f),
                surfaceContainer.copy(alpha = if (isDark) 0.55f else 0.72f),
            ),
        )
    }

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(stageShape)
            .background(gradient)
            .border(
                width = 0.6.dp,
                color = NexioTheme.colorScheme.outline.copy(alpha = if (isDark) 0.18f else 0.10f),
                shape = stageShape,
            ),
    )
}

@Composable
private fun CapsulePageIndicator(
    pageCount: Int,
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val dotWidth by animateDpAsState(
                targetValue = if (selected) 22.dp else 7.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "indicator_width",
            )
            val dotColor by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f)
                },
                animationSpec = tween(180),
                label = "indicator_color",
            )
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(dotWidth)
                    .clip(ContinuousCapsule)
                    .background(dotColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!selected) onSelectPage(index) },
                    ),
            )
        }
    }
}

@Composable
private fun WidgetFeatureItem(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(ContinuousCapsule)
                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.85f)),
        )
        Spacer(modifier = Modifier.width(10.dp))
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1.copy(lineHeight = 19.sp),
            color = NexioTheme.colorScheme.onSurface.copy(alpha = 0.86f),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ManualAddGuideCard(
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) {
            NexioTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(250),
        label = "manual_guide_border",
    )
    val cardShape = remember { ContinuousRoundedRectangle(18.dp) }
    val steps = listOf(
        stringResource(R.string.widget_gallery_manual_step_1),
        stringResource(R.string.widget_gallery_manual_step_2),
        stringResource(R.string.widget_gallery_manual_step_3),
    )

    Card(
        modifier = modifier.then(
            if (highlighted) {
                Modifier.border(width = 1.2.dp, color = borderColor, shape = cardShape)
            } else {
                Modifier
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = stringResource(R.string.widget_gallery_manual_title),
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurface,
            )
            steps.forEachIndexed { idx, stepText ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(ContinuousCapsule)
                            .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "${idx + 1}",
                            style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    NexioText(
                        text = stepText,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

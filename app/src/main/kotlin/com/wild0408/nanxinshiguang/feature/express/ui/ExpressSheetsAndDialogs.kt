package com.wild0408.nanxinshiguang.feature.express.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsParser
import com.wild0408.nanxinshiguang.feature.express.data.ParsedExpressSms
import kotlinx.coroutines.launch

internal enum class ExpressAddMode {
    PASTE_SMS,
    MANUAL,
}

@Composable
internal fun ExpressAddOrPasteSheet(
    show: Boolean,
    initialMode: ExpressAddMode,
    onDismiss: () -> Unit,
    onImportSmsText: (String) -> Unit,
    onAddManual: (pickupCode: String, station: String, carrier: String) -> Unit,
) {
    val context = LocalContext.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    var mode by remember(show, initialMode) { mutableStateOf(initialMode) }
    var smsInput by remember(show) { mutableStateOf("") }
    var manualCode by remember(show) { mutableStateOf("") }
    var manualStation by remember(show) { mutableStateOf("") }
    var manualCarrier by remember(show) { mutableStateOf("") }

    LaunchedEffect(show, initialMode) {
        if (show) {
            mode = initialMode
        }
    }

    val previewParsed: List<ParsedExpressSms> = remember(smsInput) {
        if (smsInput.isBlank()) emptyList() else ExpressSmsParser.parseBatch(smsInput)
    }

    val clipboardEmptyText = stringResource(R.string.express_clipboard_empty_toast)

    BlurBottomSheet(
        show = show,
        title = stringResource(R.string.express_add_sheet_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + maxOf(navBarBottom, imeBottom) + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            ExpressSegmentedBar(
                firstLabel = stringResource(R.string.express_mode_paste_sms),
                secondLabel = stringResource(R.string.express_mode_manual),
                selectedIndex = if (mode == ExpressAddMode.PASTE_SMS) 0 else 1,
                onSelect = { idx ->
                    mode = if (idx == 0) ExpressAddMode.PASTE_SMS else ExpressAddMode.MANUAL
                },
            )

            if (mode == ExpressAddMode.PASTE_SMS) {
                NexioText(
                    text = stringResource(R.string.express_paste_hint),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )

                TextField(
                    value = smsInput,
                    onValueChange = { smsInput = it },
                    label = stringResource(R.string.express_paste_placeholder),
                    useLabelAsPlaceholder = true,
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 112.dp, max = 220.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NexioTextButton(
                        text = stringResource(R.string.express_action_read_clipboard),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isBlank()) {
                                ToastManager.show(clipboardEmptyText)
                            } else {
                                smsInput = clip
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (smsInput.isNotBlank()) {
                        NexioTextButton(
                            text = stringResource(R.string.express_action_clear_input),
                            onClick = { smsInput = "" },
                        )
                    }
                }

                if (smsInput.isNotBlank()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (previewParsed.isEmpty()) {
                                NexioText(
                                    text = stringResource(R.string.express_paste_preview_none),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            } else {
                                NexioText(
                                    text = stringResource(
                                        R.string.express_paste_preview_count,
                                        previewParsed.size,
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF2E9E5B),
                                )
                                previewParsed.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            NexioText(
                                                text = item.pickupCode,
                                                style = TextStyle(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumberFontFeature,
                                                ),
                                                color = NexioTheme.colorScheme.onSurface,
                                            )
                                            NexioText(
                                                text = "${item.carrier} · ${item.station}",
                                                fontSize = 12.sp,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (idx < previewParsed.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                NexioTextButton(
                    text = if (previewParsed.isNotEmpty()) {
                        stringResource(R.string.express_action_import_count, previewParsed.size)
                    } else {
                        stringResource(R.string.express_action_import)
                    },
                    onClick = { onImportSmsText(smsInput) },
                    enabled = previewParsed.isNotEmpty(),
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = stringResource(R.string.express_field_pickup_code),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = manualStation,
                    onValueChange = { manualStation = it },
                    label = stringResource(R.string.express_field_station),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = manualCarrier,
                    onValueChange = { manualCarrier = it },
                    label = stringResource(R.string.express_field_carrier_optional),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(4.dp))
                NexioTextButton(
                    text = stringResource(R.string.express_action_add_parcel),
                    onClick = { onAddManual(manualCode, manualStation, manualCarrier) },
                    enabled = manualCode.isNotBlank() && manualStation.isNotBlank(),
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun ExpressDetailDialog(
    parcel: ExpressParcel?,
    onDismiss: () -> Unit,
    onCopyCode: (ExpressParcel) -> Unit,
    onOpenMap: (String) -> Unit,
    onEdit: (ExpressParcel) -> Unit,
    onTogglePickedUp: (ExpressParcel) -> Unit,
    onDelete: (ExpressParcel) -> Unit,
) {
    val activeParcel = parcel ?: return
    val mapQuery = remember(activeParcel.station) {
        ExpressSmsParser.extractCampusMapQuery(activeParcel.station)
    }

    OverlayDialog(
        show = true,
        title = activeParcel.carrier,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 大号取件码展示区（点击复制）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer)
                    .clickable { onCopyCode(activeParcel) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = stringResource(R.string.express_detail_code_label),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = activeParcel.pickupCode,
                            style = TextStyle(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.content_copy_24px),
                        contentDescription = stringResource(R.string.express_action_copy_code),
                        tint = NexioTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // 取件地点 + 校园地图跳转
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    NexioText(
                        text = activeParcel.station,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                if (mapQuery.length >= 2) {
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable {
                                onDismiss()
                                onOpenMap(mapQuery)
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        NexioText(
                            text = stringResource(R.string.express_action_open_map),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // 元信息
            val metaParts = buildList {
                if (activeParcel.platform.isNotBlank()) add(activeParcel.platform)
                if (activeParcel.trackingTail.isNotBlank()) {
                    add(stringResource(R.string.express_tracking_tail_format, activeParcel.trackingTail))
                }
                add(formatExpressFullTime(activeParcel.receivedAtMillis))
            }
            NexioText(
                text = metaParts.joinToString(" · "),
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            // 原文短信
            if (activeParcel.rawSms.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        NexioText(
                            text = stringResource(R.string.express_detail_original_sms),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = activeParcel.rawSms,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // 辅助操作行（编辑 / 删除）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(NexioTheme.colorScheme.secondaryContainer)
                        .clickable {
                            onDismiss()
                            onEdit(activeParcel)
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.Edit,
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    NexioText(
                        text = stringResource(R.string.express_action_edit),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(Color(0xFFD93F3C).copy(alpha = 0.12f))
                        .clickable {
                            onDismiss()
                            onDelete(activeParcel)
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.Delete,
                        contentDescription = null,
                        tint = Color(0xFFD93F3C),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    NexioText(
                        text = stringResource(R.string.express_action_delete),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFD93F3C),
                    )
                }
            }

            // 主按钮行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.action_close),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = if (activeParcel.isPickedUp) {
                        stringResource(R.string.express_action_restore_pending)
                    } else {
                        stringResource(R.string.express_action_mark_picked_up)
                    },
                    onClick = {
                        onTogglePickedUp(activeParcel)
                        onDismiss()
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun ExpressEditDialog(
    parcel: ExpressParcel?,
    onDismiss: () -> Unit,
    onSave: (id: String, pickupCode: String, station: String, carrier: String) -> Unit,
) {
    val active = parcel ?: return
    var code by remember(active.id) { mutableStateOf(active.pickupCode) }
    var station by remember(active.id) { mutableStateOf(active.station) }
    var carrier by remember(active.id) { mutableStateOf(active.carrier) }

    OverlayDialog(
        show = true,
        title = stringResource(R.string.express_edit_dialog_title),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextField(
                value = code,
                onValueChange = { code = it },
                label = stringResource(R.string.express_field_pickup_code),
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TextField(
                value = station,
                onValueChange = { station = it },
                label = stringResource(R.string.express_field_station),
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TextField(
                value = carrier,
                onValueChange = { carrier = it },
                label = stringResource(R.string.express_field_carrier_optional),
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(R.string.express_action_save),
                    onClick = {
                        onSave(active.id, code, station, carrier)
                        onDismiss()
                    },
                    enabled = code.isNotBlank() && station.isNotBlank(),
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun ExpressSegmentedBar(
    firstLabel: String,
    secondLabel: String,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    firstBadge: String? = null,
    secondBadge: String? = null,
    firstBadgeAccent: Color? = null,
) {
    NexioSegmentedControl(
        options = listOf(
            NexioSegmentedOption(
                label = firstLabel,
                badge = firstBadge,
                badgeAccent = firstBadgeAccent,
            ),
            NexioSegmentedOption(
                label = secondLabel,
                badge = secondBadge,
            ),
        ),
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
    )
}

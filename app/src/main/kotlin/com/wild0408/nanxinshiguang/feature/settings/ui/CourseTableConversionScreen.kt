package com.wild0408.nanxinshiguang.feature.settings.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import okio.buffer
import okio.source
import org.koin.compose.viewmodel.koinViewModel

private val IcsAlarmOptions: List<Pair<String, Int?>> = listOf(
    "不提醒" to null,
    "提前 10 分钟" to 10,
    "提前 15 分钟" to 15,
    "提前 30 分钟" to 30,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseTableConversionScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CourseTableConversionViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingImportTableId by remember { mutableStateOf<String?>(null) }
    var pendingIncomingScheduleJson by remember { mutableStateOf<String?>(null) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    var selectedExportTableId by remember { mutableStateOf("") }
    var selectedIcsAlarm by remember { mutableStateOf<Int?>(15) }
    val incomingScheduleFromBus by com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus
        .pendingScheduleJson
        .collectAsStateWithLifecycle()

    LaunchedEffect(incomingScheduleFromBus) {
        if (incomingScheduleFromBus != null) {
            val raw = com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus.consumeScheduleJson()
            if (!raw.isNullOrBlank()) {
                pendingIncomingScheduleJson = raw
                ToastManager.show("已接收外部课表文件，请选择要导入的目标课表")
                viewModel.onImportClick()
            }
        }
    }

    LaunchedEffect(uiState.showExportTableDialog, uiState.currentCourseTableId, uiState.courseTables) {
        if (uiState.showExportTableDialog) {
            selectedExportTableId = uiState.currentCourseTableId.ifBlank {
                uiState.courseTables.firstOrNull()?.id.orEmpty()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val tableId = pendingImportTableId
        pendingImportTableId = null
        if (uri != null && tableId != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.source()?.buffer()?.use { source ->
                    viewModel.handleFileImport(tableId, source)
                }
            }.onFailure {
                ToastManager.show("读取课表文件失败")
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val text = pendingExportText
        pendingExportText = null
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            }.onSuccess {
                ToastManager.show("导出成功")
            }.onFailure {
                ToastManager.show("写出文件失败")
            }
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val readOk = grants[Manifest.permission.READ_CALENDAR] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val writeOk = grants[Manifest.permission.WRITE_CALENDAR] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
        if (readOk && writeOk) {
            viewModel.onSyncToCalendarClick()
        } else {
            ToastManager.show("需要日历读写权限才能同步课表，请在系统权限设置中开启「日历」权限")
            com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator.openOemAppPermissionSettings(context)
        }
    }

    fun triggerSyncToCalendarWithPermission() {
        val readOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        val writeOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        if (readOk && writeOk) {
            viewModel.onSyncToCalendarClick()
        } else {
            calendarPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR,
                ),
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ConversionEvent.LaunchImportFilePicker -> {
                    val incoming = pendingIncomingScheduleJson
                    if (incoming != null) {
                        pendingIncomingScheduleJson = null
                        viewModel.handleRawJsonImport(event.tableId, incoming)
                    } else {
                        pendingImportTableId = event.tableId
                        importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                }
                is ConversionEvent.LaunchExportFileCreator -> {
                    pendingExportText = event.jsonContent
                    exportFileLauncher.launch("nanxinshiguang_schedule.json")
                }
                is ConversionEvent.LaunchExportIcsFileCreator -> {
                    pendingExportText = event.icsContent
                    exportFileLauncher.launch("nanxinshiguang_schedule.ics")
                }
                is ConversionEvent.ShowMessage -> ToastManager.show(event.message)
            }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    DocumentPageScaffold(
        title = stringResource(R.string.item_course_table_conversion),
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEdge(listState, scrollBehavior, overscroll = false)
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
            item(key = "nuist_import") {
                SmallTitle(text = "教务导入")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "一键导入课表",
                        summary = if (uiState.isLoading) "正在导入..." else "通过已绑定的统一门户自动同步当前学期课表",
                        enabled = !uiState.isLoading,
                        onClick = { viewModel.onNuistImportClick() },
                    )
                    NexioSwitchPreference(
                        checked = uiState.dailyAutoSyncSchedule,
                        onCheckedChange = viewModel::onDailyAutoSyncChanged,
                        title = "每日自动更新课表",
                        summary = buildString {
                            append("每天打开应用时在后台静默同步，失败不提示并在下次打开重试")
                            if (uiState.lastScheduleAutoSyncDate.isNotBlank()) {
                                append("（上次同步：")
                                append(uiState.lastScheduleAutoSyncDate)
                                append("）")
                            }
                        },
                    )
                    ArrowPreference(
                        title = "统一门户账号管理",
                        summary = "如未绑定或凭据过期，请前往绑定",
                        onClick = { onNavigate(Destination.PortalAccount) },
                    )
                }
            }

            item(key = "file_conversion") {
                SmallTitle(text = "文件导入与导出")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "从 JSON 文件导入课表",
                        summary = "选择本地 JSON 课表文件覆盖导入",
                        enabled = !uiState.isLoading,
                        onClick = { viewModel.onImportClick() },
                    )
                    ArrowPreference(
                        title = "导出课表为 JSON",
                        summary = "导出为通用 JSON 文件便于备份或分享",
                        enabled = !uiState.isLoading,
                        onClick = { viewModel.onExportClick() },
                    )
                    ArrowPreference(
                        title = "一键分享课表（互传 / 微信 / QQ）",
                        summary = "调用系统分享面板，支持小米/OPPO/vivo 互传与华为分享",
                        enabled = !uiState.isLoading,
                        onClick = {
                            viewModel.onShareCurrentScheduleJson { fileName, jsonContent ->
                                val ok = com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard.shareTextFile(
                                    context = context,
                                    fileName = fileName,
                                    mimeType = "application/json",
                                    content = jsonContent,
                                    chooserTitle = "分享课表文件",
                                )
                                if (!ok) {
                                    ToastManager.show("拉起系统分享面板失败")
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "导出课表为 ICS 日历",
                        summary = "生成标准 .ics 日历文件，可导入系统或第三方日历",
                        enabled = !uiState.isLoading,
                        onClick = { viewModel.onExportIcsClick() },
                    )
                    ArrowPreference(
                        title = "同步到系统日历",
                        summary = remember { com.wild0408.nanxinshiguang.core.platform.oem.RomDetector.current().calendarSyncHint },
                        enabled = !uiState.isLoading,
                        onClick = { triggerSyncToCalendarWithPermission() },
                    )
                    uiState.calendarSyncReport?.let { report ->
                        NexioText(
                            text = if (report.verified) {
                                "最近同步已校验：写入 ${report.inserted} 个事件，清理 ${report.deleted} 个旧事件"
                            } else {
                                "最近同步未通过回读校验，请检查日历权限与账户显示"
                            },
                            style = NexioTheme.textStyles.footnote1,
                            color = if (report.verified) {
                                NexioTheme.colorScheme.primary
                            } else {
                                NexioTheme.colorScheme.error
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }

    // 导入目标课表选择底部弹窗（支持选择已有课表，或在弹窗内直接新建课表并导入）
    var showInlineCreateTable by remember { mutableStateOf(false) }
    var newTableName by remember { mutableStateOf("") }
    LaunchedEffect(uiState.showImportTableDialog) {
        if (!uiState.showImportTableDialog) {
            showInlineCreateTable = false
            newTableName = ""
        }
    }
    BlurBottomSheet(
        show = uiState.showImportTableDialog,
        title = "选择导入目标课表",
        dimBackground = true,
        onDismissRequest = { viewModel.dismissDialog() },
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { viewModel.dismissDialog() },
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
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = "轻触已有课表直接选择 JSON 文件导入，或新建课表",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            uiState.courseTables.forEach { table ->
                val isCurrent = table.id == uiState.currentCourseTableId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(
                            pressedScale = 0.98f,
                            hapticOnClick = true,
                            onClick = { viewModel.onImportTableSelected(table.id) },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = table.name,
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                NexioText(
                                    text = "当前课表",
                                    style = NexioTheme.textStyles.footnote2,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // 弹窗内直接新建课表卡片
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressSpringClickable(
                                pressedScale = 0.98f,
                                hapticOnClick = true,
                                onClick = { showInlineCreateTable = !showInlineCreateTable },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "+ 新建课表",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.primary,
                        )
                        NexioText(
                            text = if (showInlineCreateTable) "收起" else "不覆盖原课表",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    AnimatedVisibility(
                        visible = showInlineCreateTable,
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
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField(
                                value = newTableName,
                                onValueChange = { newTableName = it },
                                label = "输入新课表名称",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioTextButton(
                                    text = "仅新建",
                                    enabled = newTableName.isNotBlank(),
                                    onClick = {
                                        viewModel.createCourseTableInImportSheet(
                                            name = newTableName,
                                            launchImportImmediately = false,
                                        )
                                        newTableName = ""
                                        showInlineCreateTable = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = "新建并选择文件",
                                    primary = true,
                                    enabled = newTableName.isNotBlank(),
                                    onClick = {
                                        viewModel.createCourseTableInImportSheet(
                                            name = newTableName,
                                            launchImportImmediately = true,
                                        )
                                        newTableName = ""
                                        showInlineCreateTable = false
                                    },
                                    modifier = Modifier.weight(1.4f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 导出课表（JSON 多表选择 / ICS 课表与提醒选择）底部弹窗
    BlurBottomSheet(
        show = uiState.showExportTableDialog,
        title = if (uiState.exportType == ExportType.ICS) "导出 ICS 日历" else "选择要导出的课表",
        dimBackground = true,
        onDismissRequest = { viewModel.dismissDialog() },
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { viewModel.dismissDialog() },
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
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (uiState.courseTables.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexioText(
                        text = "选择课表",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    uiState.courseTables.forEach { table ->
                        val selected = selectedExportTableId == table.id
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                NexioTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                NexioTheme.colorScheme.surfaceContainer
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "exportTableBg",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .pressSpringClickable(
                                    pressedScale = 0.98f,
                                    hapticOnClick = true,
                                    onClick = { selectedExportTableId = table.id },
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = table.name,
                                style = NexioTheme.textStyles.body1,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurface,
                            )
                            if (selected) {
                                NexioText(
                                    text = "已选",
                                    style = NexioTheme.textStyles.footnote1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.exportType == ExportType.ICS) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexioText(
                        text = "日程提醒",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IcsAlarmOptions.forEach { (label, mins) ->
                            val selected = selectedIcsAlarm == mins
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    NexioTheme.colorScheme.primary
                                } else {
                                    NexioTheme.colorScheme.surfaceContainer
                                },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "icsAlarmBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) {
                                    NexioTheme.colorScheme.onPrimary
                                } else {
                                    NexioTheme.colorScheme.onSurface
                                },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "icsAlarmFg",
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .pressSpringClickable(
                                        pressedScale = 0.94f,
                                        hapticOnClick = true,
                                        onClick = { selectedIcsAlarm = mins },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                NexioText(
                                    text = label,
                                    style = NexioTheme.textStyles.footnote1,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }

            NexioTextButton(
                text = if (uiState.exportType == ExportType.ICS) "生成并保存 ICS" else "生成并保存 JSON",
                primary = true,
                enabled = selectedExportTableId.isNotBlank() && !uiState.isLoading,
                onClick = {
                    val targetId = selectedExportTableId.ifBlank {
                        uiState.currentCourseTableId.ifBlank {
                            uiState.courseTables.firstOrNull()?.id.orEmpty()
                        }
                    }
                    if (targetId.isNotBlank()) {
                        viewModel.onExportTableSelected(
                            tableId = targetId,
                            alarmMinutes = if (uiState.exportType == ExportType.ICS) selectedIcsAlarm else null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // 教务同步变更摘要弹窗（有变动时弹出，展示新增 / 移除 / 调整的课程及自定义保留统计）
    val syncDiff = uiState.syncDiffSummary
    BlurBottomSheet(
        show = syncDiff != null,
        title = "课表同步变更摘要",
        dimBackground = true,
        onDismissRequest = { viewModel.dismissSyncDiff() },
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { viewModel.dismissSyncDiff() },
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
        if (syncDiff != null) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                        else Modifier,
                    )
                    .scrollEdge(scrollState, overscroll = false)
                    .overScrollVertical(edge = LocalScrollEdgeState.current)
                    .verticalScroll(scrollState)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 80.dp,
                        bottom = statusBarTop + navBarBottom + 36.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = uiState.syncDiffSemesterName.ifBlank { "当前学期课表已同步" },
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        val preserveNote = buildString {
                            append("共 ${syncDiff.currentCount} 条课程记录")
                            if (syncDiff.preservedColorsCount > 0 || syncDiff.preservedRemarksCount > 0) {
                                append(" · 已保留 ${syncDiff.preservedColorsCount} 门配色")
                                if (syncDiff.preservedRemarksCount > 0) {
                                    append("与 ${syncDiff.preservedRemarksCount} 条备注")
                                }
                            }
                        }
                        NexioText(
                            text = preserveNote,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                if (syncDiff.addedNames.isNotEmpty()) {
                    SyncDiffGroupCard(
                        title = "新增课程（${syncDiff.addedNames.size}）",
                        items = syncDiff.addedNames,
                        accent = NexioTheme.colorScheme.primary,
                    )
                }
                if (syncDiff.updatedNames.isNotEmpty()) {
                    SyncDiffGroupCard(
                        title = "时间或地点调整（${syncDiff.updatedNames.size}）",
                        items = syncDiff.updatedNames,
                        accent = NexioTheme.colorScheme.onSurface,
                    )
                }
                if (syncDiff.removedNames.isNotEmpty()) {
                    SyncDiffGroupCard(
                        title = "已移除课程（${syncDiff.removedNames.size}）",
                        items = syncDiff.removedNames,
                        accent = NexioTheme.colorScheme.error,
                    )
                }

                NexioTextButton(
                    text = "知道了",
                    primary = true,
                    onClick = { viewModel.dismissSyncDiff() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SyncDiffGroupCard(
    title: String,
    items: List<String>,
    accent: androidx.compose.ui.graphics.Color,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            items.forEach { name ->
                NexioText(
                    text = "• $name",
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

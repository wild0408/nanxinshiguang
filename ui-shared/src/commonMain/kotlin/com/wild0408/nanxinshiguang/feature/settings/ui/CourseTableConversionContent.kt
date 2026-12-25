package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_course_table_conversion
import org.jetbrains.compose.resources.stringResource

@Composable
fun CourseTableConversionContent(
    tableName: String,
    courseCount: Int,
    portalBound: Boolean,
    syncing: Boolean,
    supportsFileTransfer: Boolean,
    dailyAutoSyncSchedule: Boolean = false,
    lastScheduleAutoSyncDate: String = "",
    onDailyAutoSyncChanged: (Boolean) -> Unit = {},
    onSyncFromPortal: () -> Unit,
    onOpenPortalAccount: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = stringResource(Res.string.item_course_table_conversion),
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
            item(key = "current_table") {
                SmallTitle(text = "$tableName · $courseCount 门课程")
            }
            item(key = "import_section") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (portalBound) {
                        ArrowPreference(
                            title = if (syncing) "正在同步教务课表…" else "从教务系统导入课表",
                            enabled = !syncing,
                            onClick = onSyncFromPortal,
                        )
                    } else {
                        ArrowPreference(
                            title = "绑定统一门户后导入教务课表",
                            onClick = onOpenPortalAccount,
                        )
                    }
                    NexioSwitchPreference(
                        checked = dailyAutoSyncSchedule,
                        onCheckedChange = onDailyAutoSyncChanged,
                        title = "每日自动更新课表",
                        summary = buildString {
                            append("每天打开应用时在后台静默同步课表、考试与成绩，有新增或变动时发送提醒")
                            if (lastScheduleAutoSyncDate.isNotBlank()) {
                                append("（上次同步：")
                                append(lastScheduleAutoSyncDate)
                                append("）")
                            }
                        },
                    )
                }
            }
            if (supportsFileTransfer) {
                item(key = "file_section") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "导出当前课表",
                            onClick = onExportJson,
                        )
                        ArrowPreference(
                            title = "导入课表文件",
                            onClick = onImportJson,
                        )
                    }
                }
            }
        }
    }
}

package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold

@Composable
fun QuickActionsScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = stringResource(R.string.item_schedule_tools),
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
            item(key = "quick_actions_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "一键调课",
                        summary = "按日期批量移动或交换全天课程",
                        onClick = { onNavigate(Destination.TweakSchedule) },
                    )
                    ArrowPreference(
                        title = "快捷批量删除",
                        summary = "按周次、星期或日期范围批量清理课程",
                        onClick = { onNavigate(Destination.QuickDelete) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_time_schedule_management),
                        summary = "手动维护课表作息时间方案",
                        onClick = { onNavigate(Destination.TimeScheduleManagement) },
                    )
                }
            }
        }
    }
}

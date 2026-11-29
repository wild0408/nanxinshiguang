package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.db.main.CourseTable
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.course.ManageCourseTablesViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ManageCourseTablesScreen(
    onBack: () -> Unit,
    viewModel: ManageCourseTablesViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingTable by remember { mutableStateOf<CourseTable?>(null) }
    var deletingTable by remember { mutableStateOf<CourseTable?>(null) }

    DocumentPageScaffold(
        title = stringResource(R.string.item_manage_course_tables),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { showCreateDialog = true },
                backdrop = backdrop,
                icon = NexioIcons.Add,
                contentDescription = stringResource(R.string.action_add),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header_hint") {
                SmallTitle(text = "共 ${uiState.courseTables.size} 张课表 · 点击卡片即可切换")
            }

            items(uiState.courseTables, key = { it.id }) { table ->
                val isCurrent = table.id == uiState.currentActiveTableId
                CourseTableRowCard(
                    table = table,
                    isCurrent = isCurrent,
                    canDelete = uiState.courseTables.size > 1,
                    onSelect = {
                        if (!isCurrent) viewModel.switchCourseTable(table.id)
                    },
                    onRename = { renamingTable = table },
                    onDelete = { deletingTable = table },
                    modifier = Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                )
            }
        }
    }

    NexioInputDialog(
        show = showCreateDialog,
        title = "新建课表",
        label = "课表名称",
        onConfirm = { name ->
            if (name.isNotBlank()) viewModel.createNewCourseTable(name)
        },
        onDismiss = { showCreateDialog = false },
    )

    NexioInputDialog(
        show = renamingTable != null,
        title = "重命名课表",
        initialValue = renamingTable?.name.orEmpty(),
        label = "课表名称",
        onConfirm = { name ->
            val target = renamingTable
            if (target != null && name.isNotBlank()) {
                viewModel.updateCourseTable(target.copy(name = name))
            }
        },
        onDismiss = { renamingTable = null },
    )

    NexioConfirmDialog(
        show = deletingTable != null,
        title = "删除课表",
        summary = "确认删除「${deletingTable?.name.orEmpty()}」及其全部课程吗？此操作不可撤销。",
        onConfirm = {
            deletingTable?.let { viewModel.deleteCourseTable(it) }
        },
        onDismiss = { deletingTable = null },
    )
}

@Composable
private fun CourseTableRowCard(
    table: CourseTable,
    isCurrent: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = NexioTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = if (isCurrent) primary.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tableBorder",
    )
    val dotColor by animateColorAsState(
        targetValue = if (isCurrent) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tableDot",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
            .pressSpringClickable(
                pressedScale = 0.985f,
                hapticOnClick = !isCurrent,
                onClick = onSelect,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 左侧状态圆点 / 勾选标记
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) primary else dotColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isCurrent,
                    enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                    exit = fadeOut() + scaleOut(),
                ) {
                    NexioText(
                        text = "✓",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = table.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = if (isCurrent) "当前使用中" else "轻触切换为此课表",
                    style = NexioTheme.textStyles.footnote1,
                    color = if (isCurrent) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            // 右侧紧凑操作胶囊
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactTableActionChip(
                    label = "重命名",
                    textColor = NexioTheme.colorScheme.onSurface,
                    bgColor = NexioTheme.colorScheme.surfaceContainer,
                    onClick = onRename,
                )
                if (canDelete) {
                    CompactTableActionChip(
                        label = "删除",
                        textColor = NexioTheme.colorScheme.error,
                        bgColor = NexioTheme.colorScheme.error.copy(alpha = 0.10f),
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTableActionChip(
    label: String,
    textColor: Color,
    bgColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = textColor,
        )
    }
}

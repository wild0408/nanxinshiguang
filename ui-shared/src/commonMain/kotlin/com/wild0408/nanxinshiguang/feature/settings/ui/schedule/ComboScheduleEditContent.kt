package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu

@Immutable
data class ComboBaseTableOption(
    val id: String,
    val name: String?,
)

@Immutable
data class ComboRuleEntry(
    val id: String,
    val targetTimeTableId: String,
)

@Composable
fun ComboScheduleEditContent(
    isNew: Boolean,
    name: String,
    baseTimeTableId: String,
    availablePublicTables: List<ComboBaseTableOption>,
    rules: List<ComboRuleEntry>,
    onNameChange: (String) -> Unit,
    onBaseTableChange: (String) -> Unit,
    onAddRule: () -> Unit,
    onRemoveRule: (Int) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = if (isNew) "新建组合作息" else "编辑组合作息",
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
            item(key = "basic") {
                SmallTitle(text = "基本信息")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextField(
                            value = name,
                            onValueChange = onNameChange,
                            label = "组合作息名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (availablePublicTables.isNotEmpty()) {
                            OverlayDropdownMenu(
                                title = "默认基础作息",
                                entry = DropdownEntry(
                                    items = availablePublicTables.map { t ->
                                        DropdownItem(
                                            text = t.name ?: "未命名",
                                            selected = baseTimeTableId == t.id,
                                            onClick = { onBaseTableChange(t.id) },
                                        )
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            item(key = "rules_title") {
                SmallTitle(text = "生效规则（${rules.size} 条）")
            }

            itemsIndexed(rules, key = { idx, r -> "${r.id}_$idx" }) { idx, rule ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = "规则 ${idx + 1}：${rule.targetTimeTableId.ifBlank { "未绑定作息" }}",
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioTextButton(
                            text = "移除规则",
                            onClick = { onRemoveRule(idx) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexioTextButton(
                        text = "添加规则",
                        onClick = onAddRule,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    NexioTextButton(
                        text = "保存组合作息",
                        onClick = onSave,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

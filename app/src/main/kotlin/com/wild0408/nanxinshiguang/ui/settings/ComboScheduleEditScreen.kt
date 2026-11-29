package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.time.ComboScheduleEditViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ComboScheduleEditScreen(
    comboId: String?,
    copyFromId: String?,
    onBack: () -> Unit,
    viewModel: ComboScheduleEditViewModel = koinViewModel(parameters = { parametersOf(comboId, copyFromId) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    DocumentPageScaffold(
        title = if (comboId == null) "新建组合作息" else "编辑组合作息",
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
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = "组合作息名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (uiState.availablePublicTables.isNotEmpty()) {
                            OverlayDropdownMenu(
                                title = "默认基础作息",
                                entry = DropdownEntry(
                                    items = uiState.availablePublicTables.map { t ->
                                        DropdownItem(
                                            text = t.name ?: "未命名",
                                            selected = uiState.baseTimeTableId == t.id,
                                            onClick = { viewModel.onBaseTableChange(t.id) },
                                        )
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            item(key = "rules_title") {
                SmallTitle(text = "生效规则（${uiState.rules.size} 条）")
            }

            itemsIndexed(uiState.rules, key = { idx, r -> "${r.id}_$idx" }) { idx, rule ->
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
                            onClick = { viewModel.removeRule(idx) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexioTextButton(
                        text = "添加规则",
                        onClick = { viewModel.addRule() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    NexioTextButton(
                        text = "保存组合作息",
                        onClick = { viewModel.save() },
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ManageCourseTablesScreen(
    onBack: () -> Unit,
    viewModel: ManageCourseTablesViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val summaryItems = remember(uiState.courseTables) {
        uiState.courseTables.map { CourseTableSummaryItem(id = it.id, name = it.name) }
    }

    ManageCourseTablesContent(
        courseTables = summaryItems,
        currentActiveTableId = uiState.currentActiveTableId.orEmpty(),
        onSwitchCourseTable = viewModel::switchCourseTable,
        onCreateNewCourseTable = viewModel::createNewCourseTable,
        onRenameCourseTable = { id, newName ->
            uiState.courseTables.firstOrNull { it.id == id }?.let { table ->
                viewModel.updateCourseTable(table.copy(name = newName))
            }
        },
        onDeleteCourseTable = { id ->
            uiState.courseTables.firstOrNull { it.id == id }?.let { table ->
                viewModel.deleteCourseTable(table)
            }
        },
        onBack = onBack,
    )
}

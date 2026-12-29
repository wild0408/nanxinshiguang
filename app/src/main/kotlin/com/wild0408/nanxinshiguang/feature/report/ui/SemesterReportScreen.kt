package com.wild0408.nanxinshiguang.feature.report.ui

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardMediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate

@Composable
fun SemesterReportScreen(
    onBack: () -> Unit,
    viewModel: SemesterReportViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by viewModel.report.collectAsStateWithLifecycle()
    var exporting by remember { mutableStateOf(false) }

    SemesterReportContent(
        report = report,
        exporting = exporting,
        onExportPng = { darkTheme ->
            if (exporting) return@SemesterReportContent
            scope.launch {
                exporting = true
                val result = withContext(Dispatchers.IO) {
                    val bytes = renderSemesterReportPng(report, darkTheme)
                        ?: return@withContext Result.failure<Unit>(IllegalStateException("长图渲染失败"))
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@withContext Result.failure<Unit>(IllegalStateException("位图解码失败"))
                    try {
                        val fileName = "NanxinReport_${LocalDate.now()}"
                        CampusCardMediaUtils.saveBitmapToGallery(context, bmp, fileName)
                    } finally {
                        bmp.recycle()
                    }
                }
                exporting = false
                result.onSuccess {
                    ToastManager.show("液态玻璃学期长图已保存到相册 Pictures/NanxinShiguang")
                }.onFailure { err ->
                    ToastManager.show(err.message ?: "保存失败")
                }
            }
        },
        onBack = onBack,
    )
}

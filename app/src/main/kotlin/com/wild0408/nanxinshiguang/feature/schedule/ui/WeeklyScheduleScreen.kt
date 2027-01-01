package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.io.File

@Composable
fun WeeklyScheduleScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: WeeklyScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val wallpaperPreloader: WallpaperPreloader = koinInject()
    val preloadedWallpaper by wallpaperPreloader.state.collectAsStateWithLifecycle()
    val style = remember(uiState.style) { uiState.style.toComposedStyle() }
    val effectiveWallpaperPath = style.backgroundImagePath.ifBlank { preloadedWallpaper.path }
    val preloadedAndroidBitmap = preloadedWallpaper.bitmap?.takeIf {
        effectiveWallpaperPath.isNotBlank() && preloadedWallpaper.path == effectiveWallpaperPath
    }
    val preloadedBitmap = remember(preloadedAndroidBitmap) { preloadedAndroidBitmap?.asImageBitmap() }
    val hasWallpaper = preloadedBitmap != null ||
        (effectiveWallpaperPath.isNotBlank() && File(effectiveWallpaperPath).exists())

    val context = LocalContext.current
    val containerSize = LocalWindowInfo.current.containerSize
    val wallpaperFileStamp = remember(effectiveWallpaperPath, hasWallpaper) {
        if (hasWallpaper && effectiveWallpaperPath.isNotBlank()) File(effectiveWallpaperPath).lastModified() else 0L
    }
    var asyncImageLoadedVersion by remember(effectiveWallpaperPath, wallpaperFileStamp) { mutableIntStateOf(0) }

    val sharedTimeSlots = remember(uiState.timeSlots) {
        uiState.timeSlots.map { it.toScheduleTimeSlotModel() }
    }
    val contentState = remember(
        style,
        uiState.showWeekends,
        uiState.totalWeeks,
        sharedTimeSlots,
        uiState.courseCache,
        uiState.currentMergedCourses,
        uiState.isSemesterSet,
        uiState.semesterStartDate,
        uiState.firstDayOfWeek,
        uiState.currentWeekNumber,
        uiState.pagerMondayDate,
        uiState.currentSectionIndex,
        uiState.examRecordsByCourseId,
    ) {
        WeeklyScheduleContentState(
            style = style,
            showWeekends = uiState.showWeekends,
            totalWeeks = uiState.totalWeeks,
            timeSlots = sharedTimeSlots,
            courseCache = uiState.courseCache,
            currentMergedCourses = uiState.currentMergedCourses,
            isSemesterSet = uiState.isSemesterSet,
            semesterStartDate = uiState.semesterStartDate,
            firstDayOfWeek = uiState.firstDayOfWeek,
            currentWeekNumber = uiState.currentWeekNumber,
            pagerMondayDate = uiState.pagerMondayDate,
            currentSectionIndex = uiState.currentSectionIndex,
            examRecordsByCourseId = uiState.examRecordsByCourseId,
        )
    }

    val actions = remember(viewModel, onNavigate) {
        WeeklyScheduleActions(
            onUpdatePagerDate = viewModel::updatePagerDate,
            onOpenAddCourse = { id -> onNavigate(Destination.AddEditCourse(id)) },
            onOpenConversion = { onNavigate(Destination.CourseTableConversion) },
            onOpenStyleSettings = { onNavigate(Destination.StyleSettings) },
            onOpenManageTables = { onNavigate(Destination.ManageCourseTables) },
            onOpenCampusMap = { q -> onNavigate(Destination.CampusMap(initialQuery = q)) },
            onOpenExamSchedule = { onNavigate(Destination.ExamSchedule) },
        )
    }

    WeeklyScheduleContent(
        uiState = contentState,
        contentBackdrop = contentBackdrop,
        actions = actions,
        hasWallpaper = hasWallpaper,
        wallpaperContentKey = listOf(
            effectiveWallpaperPath,
            wallpaperFileStamp,
            preloadedBitmap != null,
            asyncImageLoadedVersion,
            uiState.wallpaperBlurDp,
            uiState.wallpaperDimAlpha,
        ),
        wallpaperBackground = if (hasWallpaper) {
            {
                val wallpaperBlurModifier = if (uiState.wallpaperBlurDp > 0.5f) {
                    Modifier.fillMaxSize().blur(uiState.wallpaperBlurDp.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                if (preloadedBitmap != null) {
                    Image(
                        bitmap = preloadedBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = wallpaperBlurModifier,
                    )
                } else {
                    val wallpaperRequest = remember(effectiveWallpaperPath, wallpaperFileStamp, containerSize) {
                        ImageRequest.Builder(context)
                            .data(File(effectiveWallpaperPath))
                            .memoryCacheKey("${effectiveWallpaperPath}_$wallpaperFileStamp")
                            .size(
                                containerSize.width.coerceAtLeast(720),
                                containerSize.height.coerceAtLeast(1280),
                            )
                            .precision(Precision.INEXACT)
                            .build()
                    }
                    AsyncImage(
                        model = wallpaperRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onSuccess = { asyncImageLoadedVersion++ },
                        modifier = wallpaperBlurModifier,
                    )
                }
                val dimAlpha = uiState.wallpaperDimAlpha.coerceIn(0f, 0.75f)
                if (dimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = dimAlpha)),
                    )
                }
            }
        } else {
            null
        },
    )
}

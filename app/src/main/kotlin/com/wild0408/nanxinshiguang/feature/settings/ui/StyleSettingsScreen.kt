package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StyleSettingsScreen(
    onBack: () -> Unit,
    viewModel: StyleSettingsViewModel = koinViewModel(),
    wallpaperPreloader: WallpaperPreloader = koinInject(),
) {
    val styleState by viewModel.styleState.collectAsStateWithLifecycle()
    val savedWallpaperDim by viewModel.wallpaperDimAlpha.collectAsStateWithLifecycle()
    val savedWallpaperBlur by viewModel.wallpaperBlurDp.collectAsStateWithLifecycle()
    val preloadedWallpaper by wallpaperPreloader.state.collectAsStateWithLifecycle()
    val style = styleState
    val context = LocalContext.current

    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                viewModel.saveCroppedWallpaper(bytes)
                ToastManager.show("壁纸已应用")
            } else {
                ToastManager.show("读取图片失败")
            }
        }
    }

    val wallpaperAndroidBitmap = if (
        style != null &&
        style.backgroundImagePath.isNotBlank() &&
        preloadedWallpaper.path == style.backgroundImagePath
    ) {
        preloadedWallpaper.bitmap
    } else {
        null
    }
    val wallpaperBitmap = remember(wallpaperAndroidBitmap) { wallpaperAndroidBitmap?.asImageBitmap() }

    StyleSettingsContent(
        style = style,
        savedWallpaperDim = savedWallpaperDim,
        savedWallpaperBlur = savedWallpaperBlur,
        wallpaperBitmap = wallpaperBitmap,
        showWallpaperSection = true,
        actions = remember(viewModel, pickWallpaper) {
            StyleSettingsContentActions(
                onPickWallpaper = { pickWallpaper.launch("image/*") },
                onRemoveWallpaper = viewModel::removeWallpaper,
                onUpdateWallpaperDimAlpha = viewModel::updateWallpaperDimAlpha,
                onUpdateWallpaperBlurDp = viewModel::updateWallpaperBlurDp,
                onUpdateSectionHeight = viewModel::updateSectionHeight,
                onUpdateCornerRadius = viewModel::updateCornerRadius,
                onUpdateAlpha = viewModel::updateAlpha,
                onUpdateFontScale = viewModel::updateCourseBlockFontScale,
                onUpdateHideGridLines = viewModel::updateHideGridLines,
                onUpdateHideSectionTime = viewModel::updateHideSectionTime,
                onUpdateHideDateUnderDay = viewModel::updateHideDateUnderDay,
                onUpdateHideLocation = viewModel::updateHideLocation,
                onUpdateHideTeacher = viewModel::updateHideTeacher,
                onUpdateTextAlignCenterHorizontal = viewModel::updateTextAlignCenterHorizontal,
                onResetStyleSettings = viewModel::resetStyleSettings,
            )
        },
        onBack = onBack,
    )
}

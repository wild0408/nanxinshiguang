package com.wild0408.nanxinshiguang.core.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.io.File

data class PreloadedWallpaper(
    val path: String = "",
    val bitmap: Bitmap? = null,
    val initialCheckDone: Boolean = false,
)

/**
 * 壁纸预解码缓存：在 Application.onCreate 阶段就在 IO 线程按屏幕尺寸解码并常驻内存，
 * 使课表页首帧可直接同步绘制 Image(bitmap = ...)，消除「先出界面/卡片、再弹出背景」的滞后感。
 */
@Single
class WallpaperPreloader(
    private val context: Context,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val appCoroutineScope: AppCoroutineScope,
) {
    private val _state = MutableStateFlow(PreloadedWallpaper())
    val state: StateFlow<PreloadedWallpaper> = _state.asStateFlow()

    @Volatile
    private var started = false

    fun startObserving() {
        if (started) return
        started = true
        appCoroutineScope.launch {
            styleSettingsRepository.styleFlow
                .map { it.backgroundImagePath.orEmpty() }
                .distinctUntilChanged()
                .collect { path ->
                    val current = _state.value
                    if (current.initialCheckDone && current.path == path && (path.isBlank() || current.bitmap != null)) {
                        return@collect
                    }
                    val decoded = decodeSampledWallpaper(path)
                    _state.value = PreloadedWallpaper(
                        path = path,
                        bitmap = decoded,
                        initialCheckDone = true,
                    )
                }
        }
    }

    /** 壁纸保存或清除后立即在 IO 线程同步刷新内存预解码缓存，确保返回课表首帧零闪烁。 */
    suspend fun preloadNow(path: String) {
        val decoded = withContext(Dispatchers.IO) { decodeSampledWallpaper(path) }
        _state.value = PreloadedWallpaper(
            path = path,
            bitmap = decoded,
            initialCheckDone = true,
        )
    }

    private fun decodeSampledWallpaper(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val metrics = context.resources.displayMetrics
            val reqW = metrics.widthPixels.coerceAtLeast(720)
            val reqH = metrics.heightPixels.coerceAtLeast(1280)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            var inSampleSize = 1
            while ((rawW / (inSampleSize * 2)) >= reqW && (rawH / (inSampleSize * 2)) >= reqH) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            BitmapFactory.decodeFile(path, decodeOpts)
        }.getOrNull()
    }
}

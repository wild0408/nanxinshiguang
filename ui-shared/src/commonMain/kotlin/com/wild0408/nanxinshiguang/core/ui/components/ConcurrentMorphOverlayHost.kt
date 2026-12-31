package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.haooz.nexioui.motion.MorphOverlayPage
import com.haooz.nexioui.motion.MorphTransition
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.motion.rememberMorphTransition
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import androidx.compose.ui.unit.dp

/**
 * 单条卡片形变路由条目（Android 与 KMP 多端共享）。
 */
@Immutable
data class ConcurrentMorphEntry<T>(
    val id: Long,
    val route: T,
    val sourceId: String,
    val cardRect: Rect,
    val snapshot: TransitionLayerSnapshot? = null,
    val isClosing: Boolean = false,
)

/**
 * 跨端并发多卡形变导航状态机：
 * - 展开中或已有上层页面栈覆盖时拦截重入，杜绝双页同时展开；
 * - 旧卡收起中途点同一张卡时直接中途续开（reopen），不叠加重复层；
 * - 旧卡收起中途点其他卡时立即并发展开新卡，不阻塞交互；
 * - 向底层 `LiveMirroredMorphBackdrop` 提供聚合缩放/模糊/压暗/遮盖状态。
 */
@Stable
class ConcurrentMorphController<T> {
    val entries = mutableStateListOf<ConcurrentMorphEntry<T>>()
    val transitions = mutableStateMapOf<Long, MorphTransition>()
    private var nextId: Long = 1L

    val hasOpenEntry: Boolean
        get() = entries.any { !it.isClosing }

    val topOpenEntryId: Long?
        get() = entries.lastOrNull { !it.isClosing }?.id

    val topRoute: T?
        get() = entries.lastOrNull { !it.isClosing }?.route

    /**
     * 尝试以卡片形变打开 [route]。
     * @return true 表示已接管（展开、续开或防重入拦截），false 表示尺寸不足需回退普通导航。
     */
    fun open(
        route: T,
        sourceId: String,
        cardRect: Rect,
        snapshot: TransitionLayerSnapshot?,
        rootWidthPx: Float,
        rootHeightPx: Float,
        hasHigherOverlay: Boolean,
    ): Boolean {
        if (hasHigherOverlay || hasOpenEntry) return true

        val closingSameIdx = entries.indexOfLast { it.isClosing && it.sourceId == sourceId }
        if (closingSameIdx >= 0) {
            val existing = entries[closingSameIdx]
            val existingMorph = transitions[existing.id]
            if (existingMorph != null && existingMorph.canReopen) {
                entries[closingSameIdx] = existing.copy(isClosing = false)
                existingMorph.reopen()
                return true
            }
        }

        if (rootWidthPx > 0f && rootHeightPx > 0f && cardRect.width > 0f && cardRect.height > 0f) {
            entries.add(
                ConcurrentMorphEntry(
                    id = nextId++,
                    route = route,
                    sourceId = sourceId,
                    cardRect = cardRect,
                    snapshot = snapshot,
                ),
            )
            return true
        }
        return false
    }

    fun closeTop(): Boolean {
        val targetId = topOpenEntryId ?: return false
        closeEntry(targetId)
        return true
    }

    fun closeEntry(entryId: Long) {
        markClosing(entryId)
        transitions[entryId]?.close()
    }

    fun markClosing(entryId: Long) {
        val idx = entries.indexOfFirst { it.id == entryId }
        if (idx >= 0 && !entries[idx].isClosing) {
            entries[idx] = entries[idx].copy(isClosing = true)
        }
    }

    fun markReopened(entryId: Long) {
        val idx = entries.indexOfFirst { it.id == entryId }
        if (idx >= 0 && entries[idx].isClosing) {
            entries[idx] = entries[idx].copy(isClosing = false)
        }
    }

    fun removeFinished(entryId: Long) {
        transitions.remove(entryId)
        entries.removeAll { it.id == entryId }
    }

    fun backdropShrink(): Float =
        transitions.values.minOfOrNull { it.backgroundScale.value } ?: 1f

    fun backdropBlurProgress(): Float =
        transitions.values.maxOfOrNull { it.backgroundBlur.value } ?: 0f

    fun backdropDimRaw(): Float =
        transitions.values.maxOfOrNull { it.state.value.bgAlpha } ?: 0f

    fun isOpaqueCovered(): Boolean =
        transitions.values.any { it.state.value.progress >= 1f && it.state.value.contentAlpha >= 1f }
}

@Composable
fun <T> rememberConcurrentMorphController(): ConcurrentMorphController<T> =
    remember { ConcurrentMorphController() }

/**
 * 独立隔离内部 `zIndex(morph.layerOrder)` 的跨端并发形变容器，
 * 保证任意高频开合后都不会遮挡位于其后的 `AppNavHost` / `NexioNavStack`。
 */
@Composable
fun <T> ConcurrentMorphOverlayHost(
    controller: ConcurrentMorphController<T>,
    rootWidthPx: Float,
    rootHeightPx: Float,
    screenCornerRadius: ScreenCornerRadiiPx,
    hasHigherOverlay: Boolean,
    modifier: Modifier = Modifier,
    startCornerRadiusDp: Float = 22f,
    speed: Float = 0.85f,
    content: @Composable (route: T, onBack: () -> Unit) -> Unit,
) {
    val morphCardShape = remember(startCornerRadiusDp) {
        ContinuousRoundedRectangle(startCornerRadiusDp.dp)
    }
    Box(modifier = modifier.fillMaxSize()) {
        controller.entries.forEach { entry ->
            key(entry.id) {
                val morph = rememberMorphTransition(
                    cardLeft = entry.cardRect.left,
                    cardTop = entry.cardRect.top,
                    cardWidth = entry.cardRect.width.coerceAtLeast(1f),
                    cardHeight = entry.cardRect.height.coerceAtLeast(1f),
                    screenWidth = rootWidthPx.coerceAtLeast(1f),
                    screenHeight = rootHeightPx.coerceAtLeast(1f),
                    screenCornerRadius = screenCornerRadius,
                    startCornerRadiusDp = startCornerRadiusDp,
                    onBackStart = { controller.markClosing(entry.id) },
                    onBack = { controller.removeFinished(entry.id) },
                    onReopen = { controller.markReopened(entry.id) },
                    backEnabled = !hasHigherOverlay,
                    autoStart = true,
                    speed = speed,
                    sourceIds = setOf<Any>(entry.sourceId),
                )
                DisposableEffect(entry.id, morph) {
                    controller.transitions[entry.id] = morph
                    onDispose { controller.transitions.remove(entry.id) }
                }
                // 有源卡片快照时，起手前 2 帧先仅展示快照形变，错开「点击起手动画」与「二级页冷组合」CPU 峰值。
                var mountContent by remember(entry.id) { mutableStateOf(entry.snapshot == null) }
                LaunchedEffect(entry.id) {
                    if (!mountContent) {
                        withFrameNanos { }
                        withFrameNanos { }
                        mountContent = true
                    }
                }
                MorphOverlayPage(
                    morph = morph,
                    snapshot = entry.snapshot,
                    sourceShape = morphCardShape,
                    backgroundColor = NexioTheme.colorScheme.surface,
                    exitPassthrough = entry.isClosing,
                ) {
                    if (mountContent) {
                        content(entry.route) {
                            controller.closeEntry(entry.id)
                        }
                    }
                }
            }
        }
    }
}

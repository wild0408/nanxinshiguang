package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

@Stable
class PageSwitchState(
    initialPage: Int = 0,
    initialPageCount: Int = (initialPage + 1).coerceAtLeast(1),
) {
    val position = Animatable(initialPage.coerceAtLeast(0).toFloat())
    var pageCount by mutableIntStateOf(initialPageCount.coerceAtLeast(initialPage + 1).coerceAtLeast(1))
    var dragging by mutableStateOf(false)

    val lastPage: Int get() = (pageCount - 1).coerceAtLeast(0)
    val last: Float get() = lastPage.toFloat()
    val visual: Float get() = position.value
    val currentPage: Int get() = position.value.roundToInt().coerceIn(0, lastPage)

    suspend fun snapTo(page: Int) {
        position.snapTo(page.coerceIn(0, lastPage).toFloat())
    }

    suspend fun animateTo(page: Int) {
        val target = page.coerceIn(0, lastPage).toFloat()
        position.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
}

@Composable
fun rememberPageSwitchState(
    initialPage: Int = 0,
    pageCount: Int = (initialPage + 1).coerceAtLeast(1),
): PageSwitchState =
    remember { PageSwitchState(initialPage = initialPage, initialPageCount = pageCount) }

/**
 * 零重组主 Tab 切换容器：所有主 Tab 常驻（beyondPageCount = tabs.size），
 * 切页动画期间不读取 currentPage，纯靠 graphicsLayer { translationX } 驱动位移。
 */
@Composable
fun HorizontalPageSwitch(
    state: PageSwitchState,
    pageCount: Int,
    modifier: Modifier = Modifier,
    beyondPageCount: Int = pageCount,
    pageKey: (Int) -> Any = { it },
    content: @Composable (Int) -> Unit,
) {
    state.pageCount = pageCount.coerceAtLeast(1)

    LaunchedEffect(state.pageCount) {
        if (!state.dragging && state.position.value > state.last) {
            state.snapTo(state.lastPage)
        }
    }

    BoxWithConstraints(modifier.clipToBounds()) {
        val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val pos: () -> Float = { state.visual }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = -pos() * pageWidthPx },
        ) {
            Pages(
                state = state,
                pageCount = pageCount.coerceAtLeast(1),
                beyond = beyondPageCount.coerceAtLeast(0),
                pageKey = pageKey,
                content = content,
            )
        }
    }
}

@Composable
private fun Pages(
    state: PageSwitchState,
    pageCount: Int,
    beyond: Int,
    pageKey: (Int) -> Any,
    content: @Composable (Int) -> Unit,
) {
    val lastPage = (pageCount - 1).coerceAtLeast(0)
    val first: Int
    val lastVisible: Int
    if (beyond >= lastPage) {
        first = 0
        lastVisible = lastPage
    } else {
        val anchor = state.currentPage.coerceIn(0, lastPage)
        first = (anchor - beyond).coerceAtLeast(0)
        lastVisible = (anchor + beyond).coerceAtMost(lastPage)
    }
    Layout(
        content = {
            for (index in first..lastVisible) {
                key(pageKey(index)) {
                    Box(Modifier.fillMaxSize()) {
                        content(index)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val pageWidth = constraints.maxWidth
        val unboundedHeight = constraints.maxHeight == Constraints.Infinity
        val placeables = measurables.map {
            if (unboundedHeight) {
                it.measure(Constraints(minWidth = pageWidth, maxWidth = pageWidth))
            } else {
                it.measure(Constraints.fixed(pageWidth, constraints.maxHeight))
            }
        }
        val h = if (unboundedHeight) {
            placeables.maxOfOrNull { it.height } ?: 0
        } else {
            constraints.maxHeight
        }
        layout(pageWidth, h) {
            placeables.forEachIndexed { i, placeable ->
                placeable.place((first + i) * pageWidth, 0)
            }
        }
    }
}

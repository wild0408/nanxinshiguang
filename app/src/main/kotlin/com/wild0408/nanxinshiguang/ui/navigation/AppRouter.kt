package com.wild0408.nanxinshiguang.ui.navigation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.isMainScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

enum class NavDirection { Push, Pop }

internal const val NAV_PARALLAX = 0.25f

@Stable
class AppRouter(initialTab: Destination.MainDestination) {
    var activeTab by mutableStateOf(initialTab)
        private set

    val routes = mutableStateListOf<Destination>()

    var lastDirection by mutableStateOf(NavDirection.Push)
        private set

    var lastPopped by mutableStateOf<Destination?>(null)
        private set

    val current: Destination?
        get() = routes.lastOrNull()

    val depth: Int
        get() = routes.size

    val hasOverlay: Boolean
        get() = routes.isNotEmpty()

    fun selectTab(tab: Destination.MainDestination) {
        activeTab = tab
        if (routes.isNotEmpty()) {
            lastDirection = NavDirection.Pop
            lastPopped = routes.lastOrNull()
            routes.clear()
        }
    }

    fun navigate(destination: Destination) {
        if (destination is Destination.MainDestination) {
            selectTab(destination)
            return
        }
        if (routes.lastOrNull() == destination) return
        lastDirection = NavDirection.Push
        lastPopped = null
        routes.add(destination)
    }

    fun popBack(): Boolean {
        if (routes.isEmpty()) return false
        lastDirection = NavDirection.Pop
        lastPopped = routes.removeAt(routes.lastIndex)
        return true
    }

    fun popToRoot() {
        if (routes.isEmpty()) return
        lastDirection = NavDirection.Pop
        lastPopped = routes.lastOrNull()
        routes.clear()
    }
}

@Serializable
private data class AppRouterSnapshot(
    val activeTab: Destination.MainDestination,
    val routes: List<Destination>,
)

private val routerJson = Json { ignoreUnknownKeys = true }

private fun appRouterSaver(fallbackTab: Destination.MainDestination): Saver<AppRouter, String> = Saver(
    save = { router ->
        runCatching {
            routerJson.encodeToString(
                AppRouterSnapshot(
                    activeTab = router.activeTab,
                    routes = router.routes.toList(),
                ),
            )
        }.getOrDefault("")
    },
    restore = { raw ->
        val snapshot = runCatching {
            if (raw.isBlank()) null else routerJson.decodeFromString<AppRouterSnapshot>(raw)
        }.getOrNull()
        AppRouter(snapshot?.activeTab ?: fallbackTab).apply {
            snapshot?.routes?.forEach { route ->
                if (route !is Destination.MainDestination) {
                    routes.add(route)
                }
            }
        }
    },
)

@Composable
fun rememberAppRouter(initialTab: Destination.MainDestination): AppRouter =
    rememberSaveable(saver = appRouterSaver(initialTab)) { AppRouter(initialTab) }

val LocalAppRouter = compositionLocalOf<AppRouter> {
    error("LocalAppRouter not provided")
}

@Stable
class NavTransitionState(initialValue: Float = 0f) {
    private val raw = mutableFloatStateOf(initialValue)
    val value: Float get() = raw.floatValue
    private var mutation = 0

    fun snapTo(target: Float) {
        mutation++
        raw.floatValue = target.coerceIn(0f, 1f)
    }

    suspend fun animateTo(target: Float, spec: AnimationSpec<Float>): Boolean {
        val token = ++mutation
        animate(
            initialValue = raw.floatValue,
            targetValue = target,
            initialVelocity = 0f,
            animationSpec = spec,
        ) { v, _ ->
            if (token == mutation) raw.floatValue = v
        }
        return token == mutation
    }
}

@Composable
fun rememberNavTransitionState(initialValue: Float = 0f): NavTransitionState =
    remember { NavTransitionState(initialValue) }

/** 主壳视差过渡层：二级页推入时主壳轻微左移并在完全遮挡后跳过绘制以省电。 */
@Composable
fun MainLayerTransition(
    state: NavTransitionState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .skipDrawWhen { state.value >= 1f }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val dx = (-NAV_PARALLAX * state.value * placeable.width).roundToInt()
                    placeable.place(dx, 0)
                }
            },
    ) {
        content()
    }
}

internal fun Modifier.skipDrawWhen(paused: () -> Boolean): Modifier =
    this.drawWithContent {
        if (!paused()) drawContent()
    }

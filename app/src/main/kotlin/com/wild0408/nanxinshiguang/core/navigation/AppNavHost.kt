package com.wild0408.nanxinshiguang.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NavTransitionState
import com.haooz.nexioui.navstack.NexioNavStack

/**
 * Android 二级页面栈：直接委托给 NexioUI 统一跨端 [NexioNavStack]，
 * 与 iOS / HarmonyOS / Desktop 共用同一套入退场曲线、预测性返回与 SaveableStateHolder 托管。
 */
@Composable
fun AppNavHost(
    router: AppRouter,
    mainTransition: NavTransitionState,
    modifier: Modifier = Modifier,
    content: @Composable (layerKey: String, Destination) -> Unit,
) {
    val predictiveBackEnabled = LocalNexioPredictiveBackEnabled.current
    NexioNavStack(
        routes = router.routes.toList(),
        current = router.current,
        direction = if (router.lastDirection == NavDirection.Pop) {
            NavStackDirection.Pop
        } else {
            NavStackDirection.Push
        },
        lastPopped = router.lastPopped,
        routeKey = { it.routeId },
        mainTransition = mainTransition,
        modifier = modifier,
        onBack = { router.popBack() },
        predictiveBackEnabled = { predictiveBackEnabled },
        content = content,
    )
}

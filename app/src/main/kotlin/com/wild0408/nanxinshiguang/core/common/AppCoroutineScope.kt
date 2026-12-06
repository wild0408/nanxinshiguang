package com.wild0408.nanxinshiguang.core.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.annotation.Single
import kotlin.coroutines.CoroutineContext

/**
 * 进程级协程作用域，用于应用生命周期级别的后台异步任务。
 */
@Single
class AppCoroutineScope(
    dispatchers: AppDispatchers,
) : CoroutineScope {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    override val coroutineContext: CoroutineContext
        get() = scope.coroutineContext
}

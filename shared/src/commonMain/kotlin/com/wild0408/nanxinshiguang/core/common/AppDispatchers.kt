package com.wild0408.nanxinshiguang.core.common

import kotlinx.coroutines.CoroutineDispatcher

/**
 * 跨平台协程调度器抽象，供 `:shared` 与 `:app` 的仓库层统一注入调度器。
 */
interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

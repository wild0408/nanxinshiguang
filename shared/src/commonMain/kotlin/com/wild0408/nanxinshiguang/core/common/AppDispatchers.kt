package com.wild0408.nanxinshiguang.core.common

import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * 跨平台协程调度器抽象，供 `:shared` 与各宿主仓库层统一注入调度器。
 */
interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

/**
 * 默认跨平台调度器实现（供 Desktop / iOS / 鸿蒙等无 Android Koin 装配的宿主直接使用）。
 */
object DefaultAppDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher get() = platformIoDispatcher
    override val default: CoroutineDispatcher get() = Dispatchers.Default
    override val main: CoroutineDispatcher get() = Dispatchers.Main
}

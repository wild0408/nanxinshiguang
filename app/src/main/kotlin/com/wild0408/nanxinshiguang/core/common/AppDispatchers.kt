package com.wild0408.nanxinshiguang.core.common

import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.core.annotation.Single

@Single(binds = [AppDispatchers::class])
class AndroidAppDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher = platformIoDispatcher
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val main: CoroutineDispatcher = Dispatchers.Main
}

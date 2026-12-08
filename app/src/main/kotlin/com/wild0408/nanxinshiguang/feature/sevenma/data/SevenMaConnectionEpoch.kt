package com.wild0408.nanxinshiguang.feature.sevenma.data

import java.util.concurrent.atomic.AtomicLong

/** Rejects delayed events and handshakes from a disconnected transport. */
internal class SevenMaConnectionEpoch {
    private val value = AtomicLong()

    fun current(): Long = value.get()

    fun invalidate(): Long = value.incrementAndGet()

    fun accepts(epoch: Long): Boolean = value.get() == epoch
}

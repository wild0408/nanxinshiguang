package com.wild0408.nanxinshiguang.feature.bus.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot

@Immutable
data class BusMapUiState(
    val snapshot: BusSnapshot? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val lastUpdatedMillis: Long? get() = snapshot?.fetchedAtMillis
}

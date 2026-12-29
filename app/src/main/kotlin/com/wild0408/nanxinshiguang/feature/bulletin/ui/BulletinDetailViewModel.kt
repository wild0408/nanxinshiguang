package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedBulletinDetailViewModel
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.core.annotation.KoinViewModel
import java.io.File

@Immutable
data class BulletinDetailUiState(
    val isLoading: Boolean = true,
    val detail: BulletinDetail? = null,
    val errorMessage: String? = null,
    val downloadingUrl: String? = null,
    val downloadError: String? = null,
    val imageFiles: Map<String, File> = emptyMap(),
    val failedImageUrls: Set<String> = emptySet(),
)

@KoinViewModel
class BulletinDetailViewModel(
    repository: BulletinRepository,
    campusVpnGateway: CampusVpnGateway,
) : SharedBulletinDetailViewModel<File, File>(
    dataSource = object : BulletinDetailControllerDataSource<File, File> {
        override suspend fun fetchDetail(item: BulletinItem): BulletinDetail =
            repository.fetchDetail(item)

        override suspend fun loadImage(imageUrl: String): File =
            repository.downloadImage(imageUrl)

        override suspend fun loadAttachment(attachment: BulletinAttachment): File =
            repository.downloadAttachment(attachment)
    },
) {

    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    val uiState: StateFlow<BulletinDetailUiState> = state
        .map { current ->
            BulletinDetailUiState(
                isLoading = current.isLoading,
                detail = current.detail,
                errorMessage = current.errorMessage,
                downloadingUrl = current.downloadingUrl,
                downloadError = current.downloadError,
                imageFiles = current.images,
                failedImageUrls = current.failedImageUrls,
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BulletinDetailUiState())
}

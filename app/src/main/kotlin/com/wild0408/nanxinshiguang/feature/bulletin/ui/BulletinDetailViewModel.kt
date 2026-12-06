package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    private val repository: BulletinRepository,
    campusVpnGateway: CampusVpnGateway,
) : ViewModel() {

    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    private val _uiState = MutableStateFlow(BulletinDetailUiState())
    val uiState: StateFlow<BulletinDetailUiState> = _uiState.asStateFlow()

    private var loadedUrl: String? = null

    fun load(item: BulletinItem, force: Boolean = false) {
        if (!force && loadedUrl == item.url && _uiState.value.detail != null) return
        val isNewArticle = loadedUrl != item.url
        loadedUrl = item.url
        viewModelScope.launch {
            // 切换公告时必须清空上一篇文章的详情与已下载图片，
            // 否则加载期间会继续显示上一篇的内容，等请求返回后才突然替换。
            _uiState.update { state ->
                if (isNewArticle) {
                    state.copy(
                        isLoading = true,
                        errorMessage = null,
                        detail = null,
                        downloadingUrl = null,
                        downloadError = null,
                        imageFiles = emptyMap(),
                        failedImageUrls = emptySet(),
                    )
                } else {
                    state.copy(isLoading = true, errorMessage = null)
                }
            }
            runCatching { repository.fetchDetail(item) }
                .onSuccess { detail ->
                    // 请求返回时用户可能已经切到别的公告，旧结果必须丢弃。
                    if (loadedUrl != item.url) return@onSuccess
                    _uiState.update {
                        it.copy(isLoading = false, detail = detail, errorMessage = null)
                    }
                    prefetchImages(detail)
                }
                .onFailure { err ->
                    if (loadedUrl != item.url) return@onFailure
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "公告详情加载失败")
                    }
                }
        }
    }

    private fun prefetchImages(detail: BulletinDetail) {
        val imageUrls = detail.blocks
            .filterIsInstance<BulletinBlock.Image>()
            .map { it.url }
            .distinct()
        imageUrls.forEach { url ->
            if (_uiState.value.imageFiles.containsKey(url)) return@forEach
            viewModelScope.launch {
                runCatching { repository.downloadImage(url) }
                    .onSuccess { file ->
                        _uiState.update { state ->
                            state.copy(
                                imageFiles = state.imageFiles + (url to file),
                                failedImageUrls = state.failedImageUrls - url,
                            )
                        }
                    }
                    .onFailure {
                        _uiState.update { state ->
                            state.copy(failedImageUrls = state.failedImageUrls + url)
                        }
                    }
            }
        }
    }

    fun downloadAttachment(
        attachment: BulletinAttachment,
        onDownloaded: (File) -> Unit,
    ) {
        if (_uiState.value.downloadingUrl != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingUrl = attachment.url, downloadError = null) }
            runCatching { repository.downloadAttachment(attachment) }
                .onSuccess { file ->
                    _uiState.update { it.copy(downloadingUrl = null, downloadError = null) }
                    onDownloaded(file)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            downloadingUrl = null,
                            downloadError = err.message ?: "附件下载失败",
                        )
                    }
                }
        }
    }

    fun clearDownloadError() {
        _uiState.update { it.copy(downloadError = null) }
    }
}

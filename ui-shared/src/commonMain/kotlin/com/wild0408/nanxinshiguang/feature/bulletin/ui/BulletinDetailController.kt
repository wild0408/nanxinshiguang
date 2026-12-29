package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Immutable
data class SharedBulletinDetailState<TImage>(
    val isLoading: Boolean = true,
    val detail: BulletinDetail? = null,
    val errorMessage: String? = null,
    val downloadingUrl: String? = null,
    val downloadError: String? = null,
    val images: Map<String, TImage> = emptyMap(),
    val failedImageUrls: Set<String> = emptySet(),
)

interface BulletinDetailControllerDataSource<TImage, TAttachment> {
    suspend fun fetchDetail(item: BulletinItem): BulletinDetail
    suspend fun loadImage(imageUrl: String): TImage
    suspend fun loadAttachment(attachment: BulletinAttachment): TAttachment
}

/**
 * 信息公告详情跨平台共享状态控制器（统一 Android `BulletinDetailViewModel` 与 KMP `LiveBulletinDetail`）：
 * - 切换公告时自动清空上一篇详情、图片与失败集合，并在请求返回时校验文章 URL 丢弃过期结果；
 * - 正文图片按 4 路并发限流预取，失败自动记入 `failedImageUrls` 且不阻塞正文展示；
 * - 附件下载单飞防重入，下载完成通过回调交给各宿主（Android FileProvider / iOS QuickLook / 鸿蒙 PreviewKit / Desktop open）。
 */
class BulletinDetailController<TImage, TAttachment>(
    private val scope: CoroutineScope,
    private val dataSource: BulletinDetailControllerDataSource<TImage, TAttachment>,
    private val formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
) {
    private val _state = MutableStateFlow(SharedBulletinDetailState<TImage>())
    val state: StateFlow<SharedBulletinDetailState<TImage>> = _state.asStateFlow()

    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGE_LOADS)
    private var loadedUrl: String? = null
    private var loadJob: Job? = null
    private var prefetchJob: Job? = null

    fun load(item: BulletinItem, force: Boolean = false) {
        if (!force && loadedUrl == item.url && _state.value.detail != null) return
        val isNewArticle = loadedUrl != item.url
        loadedUrl = item.url
        loadJob?.cancel()
        if (isNewArticle) {
            prefetchJob?.cancel()
        }
        loadJob = scope.launch {
            _state.update { current ->
                if (isNewArticle) {
                    current.copy(
                        isLoading = true,
                        errorMessage = null,
                        detail = null,
                        downloadingUrl = null,
                        downloadError = null,
                        images = emptyMap(),
                        failedImageUrls = emptySet(),
                    )
                } else {
                    current.copy(isLoading = true, errorMessage = null)
                }
            }
            safeCall { dataSource.fetchDetail(item) }
                .onSuccess { detail ->
                    if (loadedUrl != item.url) return@onSuccess
                    _state.update {
                        it.copy(isLoading = false, detail = detail, errorMessage = null)
                    }
                    prefetchImages(item.url, detail)
                }
                .onFailure { err ->
                    if (loadedUrl != item.url) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = formatError(err, "公告详情加载失败"),
                        )
                    }
                }
        }
    }

    private fun prefetchImages(articleUrl: String, detail: BulletinDetail) {
        val imageUrls = detail.blocks
            .filterIsInstance<BulletinBlock.Image>()
            .map { it.url }
            .distinct()
        if (imageUrls.isEmpty()) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            imageUrls.forEach { url ->
                if (_state.value.images.containsKey(url)) return@forEach
                launch {
                    imageSemaphore.withPermit {
                        if (loadedUrl != articleUrl) return@withPermit
                        safeCall { dataSource.loadImage(url) }
                            .onSuccess { image ->
                                if (loadedUrl != articleUrl) return@onSuccess
                                _state.update { current ->
                                    current.copy(
                                        images = current.images + (url to image),
                                        failedImageUrls = current.failedImageUrls - url,
                                    )
                                }
                            }
                            .onFailure {
                                if (loadedUrl != articleUrl) return@onFailure
                                _state.update { current ->
                                    current.copy(failedImageUrls = current.failedImageUrls + url)
                                }
                            }
                    }
                }
            }
        }
    }

    fun downloadAttachment(
        attachment: BulletinAttachment,
        onError: ((String) -> Unit)? = null,
        onDownloaded: (TAttachment) -> Unit,
    ) {
        if (_state.value.downloadingUrl != null) return
        scope.launch {
            _state.update { it.copy(downloadingUrl = attachment.url, downloadError = null) }
            safeCall { dataSource.loadAttachment(attachment) }
                .onSuccess { payload ->
                    _state.update { it.copy(downloadingUrl = null, downloadError = null) }
                    onDownloaded(payload)
                }
                .onFailure { err ->
                    val message = formatError(err, "附件下载失败")
                    _state.update {
                        it.copy(
                            downloadingUrl = null,
                            downloadError = message,
                        )
                    }
                    onError?.invoke(message)
                }
        }
    }

    fun clearDownloadError() {
        _state.update { it.copy(downloadError = null) }
    }

    private suspend inline fun <T> safeCall(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    private companion object {
        const val MAX_CONCURRENT_IMAGE_LOADS = 4
    }
}

package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail

/** 共享公告详情页状态（与 Android ViewModel 的 BulletinDetailUiState 解耦，避免同名类冲突）。 */
@Immutable
data class BulletinDetailScreenState(
    val isLoading: Boolean = true,
    val detail: BulletinDetail? = null,
    val errorMessage: String? = null,
    val downloadingAttachmentUrl: String? = null,
)

/** 共享公告详情页交互回调集合。 */
@Immutable
data class BulletinDetailActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onShareArticle: (title: String, url: String) -> Unit = { _, _ -> },
    val onOpenAttachment: (BulletinAttachment) -> Unit = {},
    val onShareAttachment: (BulletinAttachment) -> Unit = {},
)

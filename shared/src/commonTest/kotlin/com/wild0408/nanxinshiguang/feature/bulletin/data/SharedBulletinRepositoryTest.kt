package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedBulletinRepositoryTest {

    private val fs = FileSystem.SYSTEM

    private fun withTempDir(block: suspend CoroutineScope.(Path) -> Unit) = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_bulletin_repo_test_${randomUuidV4()}"
        fs.createDirectories(dir)
        try {
            block(dir)
        } finally {
            runCatching { fs.deleteRecursively(dir) }
        }
    }

    private class FakeBulletinSource : BulletinDataSource {
        val pages = mutableMapOf<String, BulletinPage>()
        val failingCategories = mutableSetOf<String>()
        val imageCalls = mutableListOf<String>()
        val attachmentCalls = mutableListOf<String>()
        var lastSearch: Pair<String, BulletinSearchScope>? = null

        override suspend fun fetch(category: BulletinCategory, page: String?): BulletinPage {
            if (category.id in failingCategories) error("加载失败")
            return pages[category.id] ?: BulletinPage(category.id, emptyList())
        }

        override suspend fun search(
            keyword: String,
            scope: BulletinSearchScope,
            pageUrl: String?,
        ): BulletinPage {
            lastSearch = keyword to scope
            return BulletinPage("search", listOf(item("s1", "搜索结果", "2026-12-01")))
        }

        override suspend fun fetchDetail(item: BulletinItem): BulletinDetail = detail(item)

        override suspend fun fetchDetail(
            url: String,
            fallbackTitle: String,
            fallbackPublisher: String,
            fallbackDate: String,
            fallbackCategory: String,
        ): BulletinDetail = detail(
            BulletinItem(
                id = url,
                title = fallbackTitle,
                url = url,
                categoryLabel = fallbackCategory,
                publisher = fallbackPublisher,
                publishDate = fallbackDate,
            ),
        )

        override suspend fun downloadImageBytes(imageUrl: String): ByteArray {
            imageCalls += imageUrl
            return byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        }

        override suspend fun downloadAttachmentBytes(attachment: BulletinAttachment): ByteArray {
            attachmentCalls += attachment.url
            return "attachment-bytes".encodeToByteArray()
        }

        private fun detail(item: BulletinItem) = BulletinDetail(
            url = item.url,
            title = item.title,
            publisher = item.publisher,
            publishDate = item.publishDate,
            categoryLabel = item.categoryLabel,
            blocks = listOf(BulletinBlock.Paragraph("正文")),
            attachments = emptyList(),
        )

        companion object {
            fun item(id: String, title: String, date: String, categoryId: String = "all") = BulletinItem(
                id = id,
                title = title,
                url = "https://bulletin.nuist.edu.cn/info/1/$id.htm",
                categoryLabel = "教学考试",
                publisher = "教务处",
                publishDate = date,
                categoryId = categoryId,
            )
        }
    }

    @Test
    fun persistsPagesReadIdsSubscriptionAndPreviewItems() = withTempDir { dir ->
        val filesDir = dir / "files"
        val cacheDir = dir / "cache"
        val source = FakeBulletinSource()
        source.pages[BulletinCategory.ALL.id] = BulletinPage(
            categoryId = BulletinCategory.ALL.id,
            items = listOf(
                FakeBulletinSource.item("1", "公告一", "2026-12-03"),
                FakeBulletinSource.item("2", "公告二", "2026-12-02"),
            ),
            totalCount = 2,
        )
        val repo = SharedBulletinRepository(source, filesDir, cacheDir)
        repo.ensureLoaded()
        repo.fetchCategoryPage(BulletinCategory.ALL)
        assertEquals(listOf("1", "2"), repo.previewItems.value.map { it.id })
        repo.markAsRead("1")
        repo.updateSubscription { it.copy(categoryIds = setOf(BulletinCategory.TEACHING_EXAM.id)) }

        val reloadedSource = FakeBulletinSource()
        val repo2 = SharedBulletinRepository(reloadedSource, filesDir, cacheDir)
        repo2.ensureLoaded()
        assertEquals(setOf(BulletinCategory.TEACHING_EXAM.id), repo2.subscription.value.categoryIds)
        assertTrue("1" in repo2.readIds.value)
        assertEquals(listOf("1", "2"), repo2.cachedPage(BulletinCategory.ALL.id)?.items?.map { it.id })
        assertEquals(listOf("1", "2"), repo2.previewItems.value.map { it.id })
    }

    @Test
    fun subscribedFeedMergesCachedCrossPageItemsAndReportsFailures() = withTempDir { dir ->
        val source = FakeBulletinSource()
        source.pages[BulletinCategory.TEACHING_EXAM.id] = BulletinPage(
            categoryId = BulletinCategory.TEACHING_EXAM.id,
            items = listOf(
                FakeBulletinSource.item("old", "旧缓存命中", "2026-12-10", BulletinCategory.TEACHING_EXAM.id),
                FakeBulletinSource.item("fresh", "最新命中", "2026-12-20", BulletinCategory.TEACHING_EXAM.id),
            ),
        )
        val repo = SharedBulletinRepository(source, dir / "files", dir / "cache")
        repo.updateSubscription {
            it.copy(categoryIds = setOf(BulletinCategory.TEACHING_EXAM.id, BulletinCategory.CAMPUS_ACTIVITY.id))
        }
        // 先缓存 jxks 页面，并移除其中最新命中，验证刷新后旧缓存不会丢失。
        repo.fetchCategoryPage(BulletinCategory.TEACHING_EXAM)
        source.pages[BulletinCategory.TEACHING_EXAM.id] = BulletinPage(
            categoryId = BulletinCategory.TEACHING_EXAM.id,
            items = listOf(
                FakeBulletinSource.item("fresh", "最新命中", "2026-12-20", BulletinCategory.TEACHING_EXAM.id),
            ),
        )
        source.failingCategories += BulletinCategory.CAMPUS_ACTIVITY.id

        val result = repo.fetchSubscribedFeedWithReport()
        assertEquals(listOf("fresh", "old"), result.items.map { it.id })
        assertEquals(setOf(BulletinCategory.TEACHING_EXAM.id), result.fetchedCategoryIds)
        assertEquals(setOf(BulletinCategory.CAMPUS_ACTIVITY.id), result.failedCategoryIds)
    }

    @Test
    fun imageAndAttachmentDiskCacheReusedAcrossInstances() = withTempDir { dir ->
        val filesDir = dir / "files"
        val cacheDir = dir / "cache"
        val source = FakeBulletinSource()
        val repo = SharedBulletinRepository(source, filesDir, cacheDir)
        val imageUrl = "http://bulletin.nuist.edu.cn/__local/A/B/test.png"
        val image = repo.loadImageBytes(imageUrl)
        assertContentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3), image)
        assertEquals(1, source.imageCalls.size)
        // 第二次命中磁盘缓存，不再请求远端；http 已升级为 https 作为缓存键。
        repo.loadImageBytes(imageUrl)
        assertEquals(1, source.imageCalls.size)
        assertEquals("https://bulletin.nuist.edu.cn/__local/A/B/test.png", source.imageCalls.single())

        val attachment = BulletinAttachment(
            name = "考试安排.pdf",
            url = "https://bulletin.nuist.edu.cn/files/plan.pdf",
            extension = "pdf",
        )
        val bytes = repo.loadAttachmentBytes(attachment)
        assertContentEquals("attachment-bytes".encodeToByteArray(), bytes)
        assertEquals(1, source.attachmentCalls.size)

        val repo2 = SharedBulletinRepository(FakeBulletinSource(), filesDir, cacheDir)
        assertContentEquals(image, repo2.loadImageBytes(imageUrl))
        assertContentEquals(bytes, repo2.loadAttachmentBytes(attachment))
    }

    @Test
    fun searchDelegatesAndFetchDetailMarksRead() = withTempDir { dir ->
        val source = FakeBulletinSource()
        val repo = SharedBulletinRepository(source, dir / "files", dir / "cache")
        val page = repo.search("数学", BulletinSearchScope.TITLE)
        assertEquals("s1", page.items.single().id)
        assertEquals("数学" to BulletinSearchScope.TITLE, source.lastSearch)

        val item = FakeBulletinSource.item("9", "公告九", "2026-12-09")
        val detail = repo.fetchDetail(item)
        assertEquals("公告九", detail.title)
        assertTrue(item.id in repo.readIds.value)
    }
}

package com.wild0408.nanxinshiguang.feature

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPage
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BULLETIN_TAB_SUBSCRIBED
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinController
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinControllerDataSource
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapController
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapControllerDataSource
import com.wild0408.nanxinshiguang.feature.campusmap.ui.NextCourseMapTarget
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CampusMapAndBulletinControllerTest {

    private fun samplePoi(
        id: Long = 1L,
        title: String = "明德楼",
        thumbImg: String = "https://example.test/thumb.jpg",
        img: String = "",
    ) = CampusPoi(
        id = id,
        title = title,
        x = CampusMapProjection.DEFAULT_CENTER_X,
        y = CampusMapProjection.DEFAULT_CENTER_Y,
        category = "教学楼",
        img = img,
        thumbImg = thumbImg,
    )

    @Test
    fun campusMapControllerResolvesNextCourseGuardsSevenMaAndFallsBackToThumbPhoto() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val poi = samplePoi()
        var downloadedPhotoUrl: String? = null
        val controller = CampusMapController(
            scope = scope,
            dataSource = object : CampusMapControllerDataSource {
                override val expressState: StateFlow<ExpressState> = MutableStateFlow(ExpressState())
                override suspend fun loadCachedPois(): List<CampusPoi> = listOf(poi)
                override suspend fun refreshPois(): List<CampusPoi> = listOf(poi)
                override suspend fun downloadPoiPhotoBytes(url: String): ByteArray {
                    downloadedPhotoUrl = url
                    return byteArrayOf(1, 2, 3)
                }
                override suspend fun fetchWalkRoute(
                    start: CampusMapPoint,
                    startLabel: String,
                    target: CampusPoi,
                ): CampusWalkRoute? = null
                override suspend fun fetchBusSnapshot(): BusSnapshot = BusSnapshot(emptyList(), 0L)
                override suspend fun isSevenMaLoggedIn(): Boolean = false
                override suspend fun fetchNearbySevenMa(
                    gcjLng: Double,
                    gcjLat: Double,
                ): SevenMaResult<List<SevenMaSurroundingCar>> = SevenMaResult.Success(emptyList())
                override suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? = null
                override suspend fun resolveNextCourseTarget(pois: List<CampusPoi>): NextCourseMapTarget? =
                    pois.firstOrNull()?.let {
                        NextCourseMapTarget(
                            courseName = "高等数学 A",
                            rawPosition = "明德楼 N101",
                            startTime = "08:00",
                            matchedPoi = it,
                        )
                    }
            },
        )

        controller.start()
        assertEquals(1, controller.uiState.value.allPois.size)
        assertEquals("高等数学 A", controller.uiState.value.nextCourseTarget?.courseName)

        // Unauthenticated 7MA toggle should not enable layer and should emit guidance toast.
        controller.toggleSevenMaLayer()
        assertFalse(controller.uiState.value.showSevenMaLayer)
        assertNotNull(controller.uiState.value.toastMessage)

        // Selecting a POI with null fullImageUrl should fall back to thumbUrl.
        controller.selectPoi(poi)
        assertEquals("https://example.test/thumb.jpg", downloadedPhotoUrl)
        assertEquals(3, controller.uiState.value.selectedPoiPhotoBytes?.size)

        scope.cancel()
    }

    @Test
    fun campusMapControllerPlansWalkRouteWithDefaultStartFallbackAndLongRouteSevenMaProbe() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val target = samplePoi(id = 2L, title = "图书馆")
        var capturedStartLabel: String? = null
        var sevenMaProbed = false

        val controller = CampusMapController(
            scope = scope,
            dataSource = object : CampusMapControllerDataSource {
                override val expressState: StateFlow<ExpressState> = MutableStateFlow(ExpressState())
                override suspend fun loadCachedPois(): List<CampusPoi> = listOf(target)
                override suspend fun refreshPois(): List<CampusPoi> = listOf(target)
                override suspend fun downloadPoiPhotoBytes(url: String): ByteArray? = null
                override suspend fun fetchWalkRoute(
                    start: CampusMapPoint,
                    startLabel: String,
                    target: CampusPoi,
                ): CampusWalkRoute {
                    capturedStartLabel = startLabel
                    return CampusWalkRoute(
                        fromLabel = startLabel,
                        toPoi = target,
                        points = listOf(start, CampusMapPoint(target.x, target.y)),
                        distanceMeters = 680,
                    )
                }
                override suspend fun fetchBusSnapshot(): BusSnapshot = BusSnapshot(emptyList(), 0L)
                override suspend fun isSevenMaLoggedIn(): Boolean = true
                override suspend fun fetchNearbySevenMa(
                    gcjLng: Double,
                    gcjLat: Double,
                ): SevenMaResult<List<SevenMaSurroundingCar>> {
                    sevenMaProbed = true
                    return SevenMaResult.Success(emptyList())
                }
                override suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? = null
            },
        )

        var readyRoute: CampusWalkRoute? = null
        controller.planWalkRouteTo(target) { readyRoute = it }

        assertEquals("校本部中心", capturedStartLabel)
        assertNotNull(readyRoute)
        assertEquals(680, controller.uiState.value.activeRoute?.distanceMeters)
        assertTrue(sevenMaProbed, "Routes >= 500m should probe nearby 7MA vehicles when logged in")

        controller.clearRoute()
        assertNull(controller.uiState.value.activeRoute)

        scope.cancel()
    }

    @Test
    fun bulletinControllerHandlesSubscriptionCallbackPaginationDedupAndSearchToggle() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val subscriptionFlow = MutableStateFlow(BulletinSubscriptionConfig())
        val readIdsFlow = MutableStateFlow(emptySet<String>())
        var subscriptionCallbackCount = 0
        var lastRulesChanged = false

        val item1 = BulletinItem("a1", "选课通知", "https://example.test/a1", "教务处", "2026-12-28", "教学")
        val item2 = BulletinItem("a2", "奖学金公示", "https://example.test/a2", "学工处", "2026-12-27", "资助")
        val item3 = BulletinItem("a3", "寒假安排", "https://example.test/a3", "校办", "2026-12-26", "通知")

        val controller = BulletinController(
            scope = scope,
            dataSource = object : BulletinControllerDataSource {
                override val subscription: StateFlow<BulletinSubscriptionConfig> = subscriptionFlow
                override val readIds: StateFlow<Set<String>> = readIdsFlow
                override suspend fun cachedPage(categoryId: String): BulletinPage? = null
                override suspend fun cachedSubscribedItems(): List<BulletinItem> = emptyList()
                override suspend fun fetchCategoryPage(category: BulletinCategory, pageUrl: String?): BulletinPage =
                    if (pageUrl == null) {
                        BulletinPage(categoryId = category.id, items = listOf(item1, item2), totalCount = 3, nextPageUrl = "page2")
                    } else {
                        // Intentionally overlap item2 to verify deduplication.
                        BulletinPage(categoryId = category.id, items = listOf(item2, item3), totalCount = 3, nextPageUrl = null)
                    }
                override suspend fun fetchSubscribedFeed(): List<BulletinItem> = listOf(item1)
                override suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?): BulletinPage =
                    BulletinPage(categoryId = "search", items = listOf(item2), totalCount = 1, nextPageUrl = null)
                override suspend fun updateSubscription(
                    transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
                ): BulletinSubscriptionConfig {
                    val updated = transform(subscriptionFlow.value)
                    subscriptionFlow.value = updated
                    return updated
                }
                override suspend fun onSubscriptionUpdated(
                    updated: BulletinSubscriptionConfig,
                    rulesChanged: Boolean,
                    isOnSubscribedTab: Boolean,
                ) {
                    subscriptionCallbackCount++
                    lastRulesChanged = rulesChanged
                }
                override suspend fun markAsRead(articleId: String) {
                    readIdsFlow.value = readIdsFlow.value + articleId
                }
            },
        )

        // Load first page + paginate with overlap deduplication.
        controller.refreshCurrentTab()
        assertEquals(listOf("a1", "a2"), controller.listState.value.items.map { it.id })
        controller.loadMore()
        assertEquals(listOf("a1", "a2", "a3"), controller.listState.value.items.map { it.id })
        assertNull(controller.listState.value.nextPageUrl)

        // Add keyword triggers subscription callback with rulesChanged = true.
        controller.addKeyword("选课")
        assertEquals(1, subscriptionCallbackCount)
        assertTrue(lastRulesChanged)

        // Subscribed tab loads subscribed feed.
        controller.selectTab(BULLETIN_TAB_SUBSCRIBED)
        assertEquals(BULLETIN_TAB_SUBSCRIBED, controller.listState.value.selectedTabId)
        assertEquals(listOf("a1"), controller.listState.value.items.map { it.id })

        // Search mode enters and clears cleanly.
        controller.updateSearchQuery("奖学金")
        controller.submitSearch()
        assertTrue(controller.listState.value.isSearchMode)
        assertEquals(listOf("a2"), controller.listState.value.items.map { it.id })
        controller.clearSearch()
        assertFalse(controller.listState.value.isSearchMode)

        scope.cancel()
    }
}

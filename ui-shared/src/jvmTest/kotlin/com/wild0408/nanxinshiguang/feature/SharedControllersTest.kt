package com.wild0408.nanxinshiguang.feature

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPage
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinController
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinControllerDataSource
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailController
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailControllerDataSource
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import com.wild0408.nanxinshiguang.feature.bus.data.BusVehicle
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapController
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapController
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapControllerDataSource
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomController
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomDataSource
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomLoadOutcome
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookDetail
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.data.LibraryHolding
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPage
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryController
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryControllerDataSource
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryLoansOutcome
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedControllersTest {

    @Test
    fun busMapControllerPreservesSnapshotOnErrorAndRecovers() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var fail = false
        val sampleSnapshot = BusSnapshot(
            vehicles = listOf(BusVehicle("NXD5", true, 118.715, 32.202, 90.0, 12.0, "2026-12-26 10:00:00")),
            fetchedAtMillis = 1_700_000_000_000L,
        )
        val controller = BusMapController(
            scope = scope,
            fetchSnapshot = {
                if (fail) error("网络超时") else sampleSnapshot
            },
        )

        controller.refreshNow()
        assertFalse(controller.uiState.value.loading)
        assertNull(controller.uiState.value.error)
        assertEquals(sampleSnapshot, controller.uiState.value.snapshot)

        fail = true
        controller.refreshNow()
        assertFalse(controller.uiState.value.loading)
        assertEquals("网络超时", controller.uiState.value.error)
        assertEquals(sampleSnapshot, controller.uiState.value.snapshot)

        fail = false
        controller.refreshNow()
        assertNull(controller.uiState.value.error)
        assertEquals(sampleSnapshot, controller.uiState.value.snapshot)
        scope.cancel()
    }

    @Test
    fun freeClassroomControllerPreservesRoomsOnNetworkErrorAndClearsOnBusinessError() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val b1 = CampusBuilding(code = "MINGDE", name = "明德楼")
        val b2 = CampusBuilding(code = "WENDE", name = "文德楼")
        val room1 = ClassroomOccupancy(
            name = "明德楼N101",
            floor = 1,
            seats = 80,
            roomType = "多媒体教室",
            occupiedPeriods = setOf(3, 4),
        )
        var nextRoomOutcome: FreeClassroomLoadOutcome<FreeClassroomDayData> =
            FreeClassroomLoadOutcome.Success(
                FreeClassroomDayData(
                    date = "2026-12-26",
                    termCode = "2026-2027-1",
                    week = 12,
                    weekday = 6,
                    periodGroups = emptyList(),
                    building = b1,
                    classrooms = listOf(room1),
                ),
            )
        var loggedIn = false

        val controller = FreeClassroomController(
            scope = scope,
            dataSource = object : FreeClassroomDataSource {
                override suspend fun isLoggedIn(): Boolean = loggedIn
                override suspend fun fetchBuildings() = FreeClassroomLoadOutcome.Success(listOf(b1, b2))
                override suspend fun fetchClassrooms(dateKey: String, building: CampusBuilding) = nextRoomOutcome
            },
        )

        controller.loadBuildings()
        assertTrue(controller.uiState.value.notLoggedIn)

        loggedIn = true
        controller.loadBuildings()
        assertFalse(controller.uiState.value.notLoggedIn)
        assertEquals(b1, controller.uiState.value.selectedBuilding)
        assertEquals(listOf(room1), controller.uiState.value.classrooms)

        controller.selectFloor(1)
        assertEquals(1, controller.uiState.value.selectedFloor)

        // NetworkError preserves previously loaded rooms
        nextRoomOutcome = FreeClassroomLoadOutcome.NetworkError("连接超时")
        controller.selectDate(LocalDate(2026, 12, 27))
        assertNull(controller.uiState.value.selectedFloor)
        assertEquals("连接超时", controller.uiState.value.error)
        assertEquals(listOf(room1), controller.uiState.value.classrooms)

        // Business Error clears rooms
        nextRoomOutcome = FreeClassroomLoadOutcome.Error("该日期暂无排课")
        controller.selectBuilding(b2)
        assertEquals("该日期暂无排课", controller.uiState.value.error)
        assertTrue(controller.uiState.value.classrooms.isEmpty())

        controller.togglePeriodGroup(2)
        assertEquals(setOf(2), controller.uiState.value.selectedPeriodGroupIndices)
        controller.togglePeriodGroup(2)
        assertTrue(controller.uiState.value.selectedPeriodGroupIndices.isEmpty())
        scope.cancel()
    }

    @Test
    fun libraryControllerHandlesSearchPaginationLoansAndBookDetail() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val searchQueries = mutableListOf<Triple<String, LibrarySearchField, Int>>()
        val book1 = LibraryBookSummary(
            bibId = "b1",
            title = "算法导论",
            author = "CLRS",
            publisher = "机械工业",
            pubYear = "2022",
            callNumber = "TP301",
            totalCopies = 5,
            availableCopies = 3,
        )
        val book2 = LibraryBookSummary(
            bibId = "b2",
            title = "深入理解计算机系统",
            author = "Bryant",
            publisher = "机械工业",
            pubYear = "2021",
            callNumber = "TP302",
            totalCopies = 4,
            availableCopies = 2,
        )
        val loan1 = LibraryLoanItem(
            bibId = "b1",
            title = "算法导论",
            author = "CLRS",
            location = "总馆",
            loanDate = "2026-12-01",
            dueDate = "2026-12-31",
            statusCode = "1",
            statusLabel = "借出",
        )
        var loansFetchCount = 0

        val controller = LibraryController(
            scope = scope,
            dataSource = object : LibraryControllerDataSource {
                override fun isLoansLoggedIn(): Boolean = true

                override suspend fun search(keyword: String, field: LibrarySearchField, page: Int): Result<LibraryPage<LibraryBookSummary>> {
                    searchQueries += Triple(keyword, field, page)
                    return if (page == 1) {
                        Result.success(LibraryPage(items = listOf(book1), total = 2))
                    } else {
                        Result.success(LibraryPage(items = listOf(book1, book2), total = 2))
                    }
                }

                override suspend fun fetchLoans(page: Int): LibraryLoansOutcome {
                    loansFetchCount++
                    return LibraryLoansOutcome.Success(LibraryPage(items = listOf(loan1), total = 1))
                }

                override suspend fun fetchBookDetail(bibId: String) = Result.success(
                    LibraryBookDetail(
                        bibId = bibId,
                        title = "算法导论",
                        author = "CLRS",
                        publisher = "机械工业",
                        isbns = listOf("9787111407010"),
                        price = "128.00",
                        pageCount = "780",
                        summary = "经典算法教材",
                        fields = emptyMap(),
                    ),
                )

                override suspend fun fetchHoldings(bibId: String) = Result.success(
                    listOf(
                        LibraryHolding(
                            libraryName = "总馆",
                            location = "三楼理工借阅区",
                            callNumber = "TP301",
                            shelfMark = "A-01",
                            status = "在馆",
                        ),
                    ),
                )

                override suspend fun fetchCover(bibId: String, isbns: List<String>) = byteArrayOf(1, 2, 3)
            },
        )

        // Blank search validation
        controller.submitSearch()
        assertNotNull(controller.uiState.value.searchError)

        // Search page 1, then edit input without submitting, loadMore still uses submitted query & dedupes
        controller.updateQuery("算法")
        controller.submitSearch()
        assertEquals(listOf(book1), controller.uiState.value.searchResults)
        controller.updateQuery("未提交的新词")
        controller.loadMoreSearch()
        assertEquals(listOf(book1, book2), controller.uiState.value.searchResults)
        assertEquals("算法", searchQueries.last().first)
        assertEquals(2, searchQueries.last().third)

        // Loans auto-load once on tab switch
        controller.selectTab(LibraryTab.LOANS)
        assertEquals(1, loansFetchCount)
        assertEquals(listOf(loan1), controller.uiState.value.loans)
        controller.selectTab(LibraryTab.SEARCH)
        controller.selectTab(LibraryTab.LOANS)
        assertEquals(1, loansFetchCount)

        // Detail + holdings + cover
        controller.openBookDetail("b1", "算法导论")
        val sheet = assertNotNull(controller.uiState.value.detailSheet)
        assertFalse(sheet.loading)
        assertFalse(sheet.loadingCover)
        assertEquals(1, sheet.holdings.size)
        assertEquals(3, sheet.coverBytes?.size)

        controller.dismissBookDetail()
        assertNull(controller.uiState.value.detailSheet)
        scope.cancel()
    }

    @Test
    fun bulletinControllerHandlesTabRefreshLoadMoreDedupeAndSubscriptions() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val subFlow = MutableStateFlow(BulletinSubscriptionConfig())
        val readFlow = MutableStateFlow(emptySet<String>())
        val item1 = BulletinItem("1", "关于放假的通知", "https://www.nuist.edu.cn/1.htm", "教务处", "2026-12-26", "教学")
        val item2 = BulletinItem("2", "期末考试安排", "https://www.nuist.edu.cn/2.htm", "教务处", "2026-12-25", "教学")
        val subCallbackLog = mutableListOf<Pair<Boolean, Boolean>>()

        val controller = BulletinController(
            scope = scope,
            dataSource = object : BulletinControllerDataSource {
                override val subscription: StateFlow<BulletinSubscriptionConfig> = subFlow
                override val readIds: StateFlow<Set<String>> = readFlow
                override suspend fun cachedPage(categoryId: String): BulletinPage? = null
                override suspend fun cachedSubscribedItems(): List<BulletinItem> = emptyList()
                override suspend fun fetchCategoryPage(category: BulletinCategory, pageUrl: String?): BulletinPage =
                    if (pageUrl == null) {
                        BulletinPage(
                            categoryId = category.id,
                            items = listOf(item1),
                            nextPageUrl = "https://www.nuist.edu.cn/p2.htm",
                            totalCount = 2,
                        )
                    } else {
                        BulletinPage(
                            categoryId = category.id,
                            items = listOf(item1, item2),
                            nextPageUrl = null,
                            totalCount = 2,
                        )
                    }

                override suspend fun fetchSubscribedFeed(): List<BulletinItem> = listOf(item2)
                override suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?): BulletinPage =
                    BulletinPage(categoryId = "search", items = listOf(item2), nextPageUrl = null, totalCount = 1)

                override suspend fun updateSubscription(
                    transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
                ): BulletinSubscriptionConfig {
                    val next = transform(subFlow.value)
                    subFlow.value = next
                    return next
                }

                override suspend fun onSubscriptionUpdated(
                    updated: BulletinSubscriptionConfig,
                    rulesChanged: Boolean,
                    isOnSubscribedTab: Boolean,
                ) {
                    subCallbackLog += rulesChanged to isOnSubscribedTab
                }

                override suspend fun markAsRead(articleId: String) {
                    readFlow.value = readFlow.value + articleId
                }
            },
        )

        controller.selectTab(BulletinCategory.ALL.id)
        assertEquals(listOf(item1), controller.listState.value.items)
        assertEquals("https://www.nuist.edu.cn/p2.htm", controller.listState.value.nextPageUrl)

        controller.loadMore()
        assertEquals(listOf(item1, item2), controller.listState.value.items)
        assertFalse(controller.listState.value.isLoadingMore)
        assertNull(controller.listState.value.nextPageUrl)

        controller.updateSearchQuery("考试")
        controller.submitSearch()
        assertEquals(listOf(item2), controller.listState.value.items)
        controller.clearSearch()
        assertEquals("", controller.listState.value.activeSearchQuery)

        controller.addKeyword("奖学金")
        assertEquals(listOf("奖学金"), subFlow.value.keywords)
        assertEquals(true to false, subCallbackLog.last())

        controller.setNotifyEnabled(true)
        assertTrue(subFlow.value.notifyEnabled)
        assertEquals(false to false, subCallbackLog.last())

        controller.markRead("1")
        assertTrue("1" in controller.listState.value.readIds)
        scope.cancel()
    }

    @Test
    fun campusMapControllerHandlesPoisSevenMaLoginGuardAndRouting() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val expressFlow = MutableStateFlow(ExpressState())
        val mingde = CampusPoi(id = 1L, title = "明德楼", x = 1200f, y = 1400f, category = "教学楼")
        val wende = CampusPoi(id = 2L, title = "文德楼", x = 1500f, y = 1600f, category = "教学楼")
        var sevenMaLoggedIn = false
        var routeReadyCalled = false

        val controller = CampusMapController(
            scope = scope,
            initialQuery = "明德",
            dataSource = object : CampusMapControllerDataSource {
                override val expressState: StateFlow<ExpressState> = expressFlow
                override suspend fun loadCachedPois(): List<CampusPoi> = listOf(mingde)
                override suspend fun refreshPois(): List<CampusPoi> = listOf(mingde, wende)
                override suspend fun downloadPoiPhotoBytes(url: String): ByteArray? = null
                override suspend fun fetchWalkRoute(
                    start: CampusMapPoint,
                    startLabel: String,
                    target: CampusPoi,
                ): CampusWalkRoute = CampusWalkRoute(
                    fromLabel = startLabel,
                    toPoi = target,
                    points = listOf(start, CampusMapPoint(target.x, target.y)),
                    distanceMeters = 320,
                )

                override suspend fun fetchBusSnapshot(): BusSnapshot = BusSnapshot(emptyList(), 0L)
                override suspend fun isSevenMaLoggedIn(): Boolean = sevenMaLoggedIn
                override suspend fun fetchNearbySevenMa(gcjLng: Double, gcjLat: Double): SevenMaResult<List<SevenMaSurroundingCar>> =
                    SevenMaResult.Success(emptyList())

                override suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint =
                    CampusMapPoint(wende.x, wende.y)
            },
        )

        controller.start()
        assertEquals(2, controller.uiState.value.allPois.size)
        assertEquals(mingde, controller.uiState.value.selectedPoi)

        // 7MA layer requires login
        controller.toggleSevenMaLayer()
        assertFalse(controller.uiState.value.showSevenMaLayer)
        assertNotNull(controller.uiState.value.toastMessage)
        controller.consumeToast()

        sevenMaLoggedIn = true
        controller.toggleSevenMaLayer()
        assertTrue(controller.uiState.value.showSevenMaLayer)

        // Walk route works even without explicit start point (auto fallback)
        controller.planWalkRouteTo(wende) { routeReadyCalled = true }
        assertTrue(routeReadyCalled)
        assertNotNull(controller.uiState.value.activeRoute)
        assertEquals(320, controller.uiState.value.remainingDistanceMeters)

        // Start navigation & arrive at destination
        controller.startNavigation()
        assertTrue(controller.uiState.value.isNavigating)
        controller.updateMyGpsLocation(118.715, 32.202, silent = true)
        assertFalse(controller.uiState.value.isNavigating)

        controller.clearRoute()
        assertNull(controller.uiState.value.activeRoute)
        scope.cancel()
    }

    @Test
    fun bulletinDetailControllerHandlesPrefetchArticleSwitchAndAttachmentDownload() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val item1 = BulletinItem("1", "公告一", "https://www.nuist.edu.cn/1.htm", "教务处", "2026-12-26", "教学")
        val item2 = BulletinItem("2", "公告二", "https://www.nuist.edu.cn/2.htm", "学工处", "2026-12-25", "通知")
        val attachment = BulletinAttachment(name = "附件.pdf", url = "https://www.nuist.edu.cn/a.pdf", extension = "pdf")
        var downloadedPayload: String? = null

        val controller = BulletinDetailController(
            scope = scope,
            dataSource = object : BulletinDetailControllerDataSource<String, String> {
                override suspend fun fetchDetail(item: BulletinItem): BulletinDetail = BulletinDetail(
                    title = item.title,
                    publisher = item.publisher,
                    publishDate = item.publishDate,
                    categoryLabel = item.categoryLabel,
                    url = item.url,
                    blocks = if (item.id == "1") {
                        listOf(
                            BulletinBlock.Image("https://www.nuist.edu.cn/ok.png"),
                            BulletinBlock.Image("https://www.nuist.edu.cn/fail.png"),
                        )
                    } else {
                        emptyList()
                    },
                    attachments = listOf(attachment),
                )

                override suspend fun loadImage(imageUrl: String): String {
                    if (imageUrl.endsWith("fail.png")) error("404")
                    return "img:$imageUrl"
                }

                override suspend fun loadAttachment(attachment: BulletinAttachment): String =
                    "file:${attachment.name}"
            },
        )

        controller.load(item1)
        assertFalse(controller.state.value.isLoading)
        assertEquals("公告一", controller.state.value.detail?.title)
        assertEquals("img:https://www.nuist.edu.cn/ok.png", controller.state.value.images["https://www.nuist.edu.cn/ok.png"])
        assertTrue("https://www.nuist.edu.cn/fail.png" in controller.state.value.failedImageUrls)

        // Switching article clears previous images and failures
        controller.load(item2)
        assertEquals("公告二", controller.state.value.detail?.title)
        assertTrue(controller.state.value.images.isEmpty())
        assertTrue(controller.state.value.failedImageUrls.isEmpty())

        // Attachment download invokes callback and resets downloadingUrl
        controller.downloadAttachment(attachment) { downloadedPayload = it }
        assertEquals("file:附件.pdf", downloadedPayload)
        assertNull(controller.state.value.downloadingUrl)
        scope.cancel()
    }
}

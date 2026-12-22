package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveWindowTier
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinViewModel
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalAccountViewModel
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowBriefInput
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBriefEngine
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
fun ServiceScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    isTabActive: Boolean = true,
    portalViewModel: PortalAccountViewModel = koinViewModel(),
    bulletinViewModel: BulletinViewModel = koinViewModel(),
    overviewViewModel: ServiceOverviewViewModel = koinViewModel(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val bulletinPreview by bulletinViewModel.previewState.collectAsStateWithLifecycle()
    val overviewState by overviewViewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var showQrScanSheet by remember { mutableStateOf(false) }
    var showWeatherDetailSheet by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var selectedEditItemId by remember { mutableStateOf<String?>(null) }
    var showCardPickerSheet by remember { mutableStateOf(false) }
    var renamingSectionItem by remember { mutableStateOf<ServiceLayoutItem?>(null) }

    // 仅加载本地缓存，不触发额外业务网络请求
    LaunchedEffect(Unit) {
        overviewViewModel.loadLocalCaches()
    }

    BackHandler(enabled = isEditMode) {
        isEditMode = false
        selectedEditItemId = null
    }

    val upcomingExams = remember(overviewState.examState.snapshot) {
        val exams = overviewState.examState.snapshot?.exams.orEmpty()
        if (exams.isEmpty()) return@remember emptyList()
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        exams.mapNotNull { record ->
            val date = runCatching { LocalDate.parse(record.date.trim()) }.getOrNull() ?: return@mapNotNull null
            val delta = today.daysUntil(date)
            if (delta >= 0) UpcomingExamBrief(record, delta) else null
        }.sortedBy { it.daysUntil }
    }

    val pendingExpress = remember(overviewState.expressState.parcels) {
        overviewState.expressState.pendingParcels
    }

    val nowBrief = remember(
        overviewState.todayCourses,
        overviewState.tomorrowCourses,
        overviewState.weatherState.snapshot,
        pendingExpress,
        overviewState.sevenMaAuthState,
        overviewState.sevenMaOverviewState,
        overviewState.electricityConfig,
    ) {
        val nowLocal = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        val nowMinute = nowLocal.hour * 60 + nowLocal.minute
        val sevenMaLoggedIn = overviewState.sevenMaAuthState is SevenMaAuthState.LoggedIn
        val sevenMaAuth = overviewState.sevenMaOverviewState.authority
        ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = nowMinute,
                todayCourses = overviewState.todayCourses,
                tomorrowCourses = overviewState.tomorrowCourses,
                weather = overviewState.weatherState.snapshot,
                pendingParcels = pendingExpress,
                sevenMaRiding = sevenMaLoggedIn && sevenMaAuth?.isRiding == true,
                sevenMaRidingCar = sevenMaAuth?.order?.carNumber,
                sevenMaUnpaidAmount = if (sevenMaLoggedIn && sevenMaAuth?.hasUnpaidOrder == true) {
                    sevenMaAuth.order?.orderAmount
                } else {
                    null
                },
                electricityBalance = overviewState.electricityConfig?.cachedBalance,
            ),
        )
    }

    val renderData = ServiceBentoRenderData(
        portalState = portalState,
        cardSummary = overviewState.cardSummary,
        electricityConfig = overviewState.electricityConfig,
        academicSummary = overviewState.academicSummary,
        upcomingExams = upcomingExams,
        puAuthState = overviewState.puAuthState,
        puCreditSummary = overviewState.puCreditSummary,
        sevenMaAuthState = overviewState.sevenMaAuthState,
        sevenMaOverviewState = overviewState.sevenMaOverviewState,
        pendingExpressParcels = pendingExpress,
        weatherState = overviewState.weatherState,
        nowBrief = nowBrief,
        bulletinItems = bulletinPreview.items,
        bulletinReadIds = bulletinPreview.readIds,
        bulletinLoading = bulletinPreview.isLoading,
        bulletinError = bulletinPreview.errorMessage,
        bulletinHasSubscription = bulletinPreview.hasSubscription,
    )

    val portalBound = portalState is PortalBindingState.Bound
    val removedToastText = stringResource(R.string.service_bento_removed_toast)
    val expressPickedToast = stringResource(R.string.service_bento_express_picked_toast)
    val surfaceColor = NexioTheme.colorScheme.surface
    val scrollState = rememberScrollState()
    val anySheetOpen = showCardPickerSheet || showWeatherDetailSheet || showQrScanSheet
    val backdropRecordKey = remember(
        surfaceColor.value,
        isEditMode,
        selectedEditItemId,
        overviewState.layoutItems,
        overviewState.weatherState.snapshot,
        overviewState.cardSummary,
        overviewState.electricityConfig,
        overviewState.academicSummary,
        overviewState.expressState.parcels.size,
        overviewState.sevenMaOverviewState,
        bulletinPreview.items.size,
        portalBound,
    ) {
        listOf(
            surfaceColor.value,
            isEditMode,
            selectedEditItemId,
            overviewState.layoutItems,
            overviewState.weatherState.snapshot,
            overviewState.cardSummary,
            overviewState.electricityConfig,
            overviewState.academicSummary,
            overviewState.expressState.parcels.size,
            overviewState.sevenMaOverviewState,
            bulletinPreview.items.size,
            portalBound,
        )
    }
    val scrollRecordPredicate = remember(scrollState) {
        var lastScrollValue = Int.MIN_VALUE
        {
            val cur = scrollState.value
            (cur != lastScrollValue).also { lastScrollValue = cur }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MainTabScaffold(
            title = if (isEditMode) {
                stringResource(R.string.service_bento_edit_title)
            } else {
                stringResource(R.string.nav_service)
            },
            contentBackdrop = contentBackdrop,
            backdropRecordKey = backdropRecordKey,
            extraMustRecord = scrollRecordPredicate,
            endAction = when {
                isEditMode -> {
                    { backdropAlpha, shadowAlpha, backdrop ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = {
                                    selectedEditItemId = null
                                    showCardPickerSheet = true
                                },
                                backdrop = backdrop,
                                icon = NexioIcons.Add,
                                contentDescription = stringResource(R.string.service_bento_action_add_card),
                                backdropAlpha = backdropAlpha,
                                shadowAlpha = shadowAlpha,
                            )
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    isEditMode = false
                                    selectedEditItemId = null
                                },
                                backdrop = backdrop,
                                icon = NexioIcons.Ok,
                                contentDescription = stringResource(R.string.service_bento_action_done),
                                backdropAlpha = backdropAlpha,
                                shadowAlpha = shadowAlpha,
                            )
                        }
                    }
                }
                portalBound -> {
                    { backdropAlpha, shadowAlpha, backdrop ->
                        IconButton(
                            onClick = { showQrScanSheet = true },
                            backdrop = backdrop,
                            icon = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                            contentDescription = stringResource(R.string.service_qr_scan_a11y),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
                else -> null
            },
        ) { contentPadding, scrollBehavior, _ ->
            val windowMetrics = rememberAdaptiveWindowMetrics()
            val columns = when (windowMetrics.tier) {
                AdaptiveWindowTier.FREEFORM_COMPACT,
                AdaptiveWindowTier.PHONE,
                -> 4
                AdaptiveWindowTier.MEDIUM_EXPANDED -> 6
                AdaptiveWindowTier.LARGE_TABLET -> 8
            }

            var viewportHeightPx by remember { mutableFloatStateOf(0f) }

            val tabReselectFlow = LocalTabReselectFlow.current
            LaunchedEffect(tabReselectFlow, scrollBehavior, scrollState) {
                tabReselectFlow.collect { tab ->
                    if (tab == Destination.Service) {
                        if (isEditMode) {
                            isEditMode = false
                            selectedEditItemId = null
                        }
                        scrollBehavior.state.heightOffset = 0f
                        scrollState.animateScrollTo(0)
                    }
                }
            }

            AdaptiveContentContainer(metrics = windowMetrics) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size -> viewportHeightPx = size.height.toFloat() },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(scrollState)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = contentPadding.calculateTopPadding() + 6.dp,
                                bottom = contentPadding.calculateBottomPadding() + 12.dp,
                            ),
                    ) {
                        AnimatedVisibility(
                            visible = isEditMode,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            EditModeHintBanner(
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }

                        if (overviewState.layoutItems.isEmpty()) {
                            ServiceBentoEmptyCanvas(
                                onOpenPicker = { showCardPickerSheet = true },
                                onResetDefault = overviewViewModel::resetLayoutToDefault,
                            )
                        } else {
                            ServiceBentoGrid(
                                items = overviewState.layoutItems,
                                columns = columns,
                                isEditMode = isEditMode,
                                pauseAnimations = !isTabActive || anySheetOpen,
                                selectedEditItemId = selectedEditItemId,
                                scrollState = scrollState,
                                viewportHeightPx = viewportHeightPx,
                                lastAddedCardEvent = overviewState.lastAddedCardEvent,
                                onConsumeAddedCardEvent = overviewViewModel::consumeLastAddedCardEvent,
                                onEnterEditMode = {
                                    isEditMode = true
                                    selectedEditItemId = null
                                },
                                onSelectEditItem = { selectedEditItemId = it },
                                onCardClick = { clicked ->
                                    when {
                                        clicked.type.isSectionHeader -> Unit
                                        clicked.type == ServiceCardType.WEATHER -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            if (overviewState.weatherState.snapshot == null) {
                                                overviewViewModel.refreshWeather()
                                            }
                                            showWeatherDetailSheet = true
                                        }
                                        clicked.type == ServiceCardType.NOW_ACTION -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onNavigate(destinationForNowChip(nowBrief.primaryAction))
                                        }
                                        else -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onNavigate(destinationForCardType(clicked.type))
                                        }
                                    }
                                },
                                onSectionRenameRequest = { sectionItem ->
                                    renamingSectionItem = sectionItem
                                },
                                onOrderChange = overviewViewModel::saveLayoutOrder,
                                onResizeItem = overviewViewModel::resizeLayoutItem,
                                onRemoveItem = { removed ->
                                    overviewViewModel.removeLayoutItem(removed.id)
                                    ToastManager.show(removedToastText)
                                },
                                cardContent = { item, editMode, _ ->
                                    ServiceBentoCardContent(
                                        item = item,
                                        data = renderData,
                                        isEditMode = editMode,
                                        animateWeather = isTabActive && !anySheetOpen && !editMode,
                                        onNavigate = onNavigate,
                                        onMarkExpressPickedUp = { parcelId ->
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            overviewViewModel.markExpressParcelPickedUp(parcelId)
                                            ToastManager.show(expressPickedToast)
                                        },
                                        onBulletinItemClick = { bulletin ->
                                            bulletinViewModel.markRead(bulletin.id)
                                            onNavigate(
                                                Destination.BulletinDetail(
                                                    id = bulletin.id,
                                                    title = bulletin.title,
                                                    url = bulletin.url,
                                                    publisher = bulletin.publisher,
                                                    publishDate = bulletin.publishDate,
                                                    categoryLabel = bulletin.categoryLabel,
                                                ),
                                            )
                                        },
                                        onBulletinRetry = bulletinViewModel::refreshPreview,
                                    )
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        PortalQrScanBottomSheet(
            show = showQrScanSheet,
            onDismiss = { showQrScanSheet = false },
        )

        ServiceCardPickerSheet(
            show = showCardPickerSheet,
            currentItems = overviewState.layoutItems,
            renderData = renderData,
            onDismiss = { showCardPickerSheet = false },
            onAddFunctionalCard = overviewViewModel::addFunctionalCard,
            onResizeExistingCard = overviewViewModel::resizeLayoutItem,
            onRemoveExistingCard = overviewViewModel::removeLayoutItem,
            onAddSectionHeader = overviewViewModel::addSectionHeader,
            onApplyPreset = overviewViewModel::applyLayoutPreset,
            onExportShareCode = overviewViewModel::exportLayoutShareCode,
            onImportShareCode = overviewViewModel::importLayoutShareCode,
            onResetDefault = overviewViewModel::resetLayoutToDefault,
        )

        ServiceWeatherDetailSheet(
            show = showWeatherDetailSheet,
            weatherState = overviewState.weatherState,
            onDismiss = { showWeatherDetailSheet = false },
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                overviewViewModel.refreshWeather()
            },
            onEnsureRadarLoaded = overviewViewModel::ensureWeatherRadarLoaded,
            onFetchRadarTileBytes = overviewViewModel::fetchRadarTileBytes,
        )

        val sectionToRename = renamingSectionItem
        NexioInputDialog(
            show = sectionToRename != null,
            title = stringResource(R.string.service_bento_rename_section_title),
            initialValue = sectionToRename?.let { resolveSectionTitle(it) }.orEmpty(),
            label = stringResource(R.string.service_bento_custom_section_hint),
            onConfirm = { newTitle ->
                if (sectionToRename != null && newTitle.isNotBlank()) {
                    overviewViewModel.renameSectionHeader(sectionToRename.id, newTitle)
                }
            },
            onDismiss = { renamingSectionItem = null },
        )
    }
}

@Composable
private fun EditModeHintBanner(
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(12.dp) }
    val primary = NexioTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(primary.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        NexioText(
            text = stringResource(R.string.service_bento_edit_hint),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = primary,
        )
    }
}

private fun destinationForCardType(type: ServiceCardType): Destination = when (type) {
    ServiceCardType.CAMPUS_CARD -> Destination.CampusCard
    ServiceCardType.ELECTRICITY -> Destination.ElectricityCenter
    ServiceCardType.GRADE -> Destination.GradeCenter
    ServiceCardType.EXAM -> Destination.ExamSchedule
    ServiceCardType.FREE_CLASSROOM -> Destination.FreeClassroom
    ServiceCardType.POCKET_UNI -> Destination.PocketUni
    ServiceCardType.SEVEN_MA -> Destination.SevenMa()
    ServiceCardType.EXPRESS -> Destination.ExpressDelivery
    ServiceCardType.CAMPUS_MAP -> Destination.CampusMap()
    ServiceCardType.BUS_MAP -> Destination.BusMap
    ServiceCardType.BOOKING -> Destination.CampusBooking
    ServiceCardType.LIBRARY -> Destination.Library
    ServiceCardType.WEATHER -> Destination.Service
    ServiceCardType.NOW_ACTION -> Destination.TodaySchedule
    ServiceCardType.BULLETIN -> Destination.Bulletin()
    ServiceCardType.SECTION_HEADER -> Destination.Service
}

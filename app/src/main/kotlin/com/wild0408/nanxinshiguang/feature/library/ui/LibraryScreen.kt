package com.wild0408.nanxinshiguang.feature.library.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.data.LibraryHolding
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import org.koin.compose.viewmodel.koinViewModel
import com.wild0408.nanxinshiguang.feature.bulletin.ui.CampusTunnelConnectingHintCard

private val AvailableGreen = Color(0xFF2E9E5B)
private val WarningAmber = Color(0xFFD9822B)

@Composable
fun LibraryScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    DocumentPageScaffold(
        title = stringResource(R.string.library_title),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    if (uiState.activeTab == LibraryTab.LOANS) {
                        viewModel.refreshLoans()
                    } else if (uiState.query.isNotBlank()) {
                        viewModel.submitSearch()
                    }
                },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(R.string.a11y_refresh),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        val isRefreshing = if (uiState.activeTab == LibraryTab.LOANS) {
            uiState.loadingLoans
        } else {
            uiState.searching
        }
        NexioPullRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (uiState.activeTab == LibraryTab.LOANS) {
                    viewModel.refreshLoans()
                } else if (uiState.query.isNotBlank()) {
                    viewModel.submitSearch()
                }
            },
            indicatorTopPadding = paddingValues.calculateTopPadding(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // 顶部两栏切换：馆藏检索 / 我的借阅
            item(key = "library_tab_switcher") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LibraryTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            val bg by animateColorAsState(
                                targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                                label = "libTabBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                label = "libTabFg",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .clickable {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        viewModel.selectTab(tab)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = when (tab) {
                                        LibraryTab.SEARCH -> stringResource(R.string.library_tab_search)
                                        LibraryTab.LOANS -> stringResource(R.string.library_tab_loans)
                                    },
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.activeTab == LibraryTab.SEARCH) {
                item(key = "library_search_box") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextField(
                                    value = uiState.query,
                                    onValueChange = viewModel::updateQuery,
                                    label = stringResource(R.string.library_search_placeholder, uiState.field.label),
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = if (uiState.searching) {
                                        stringResource(R.string.library_action_searching)
                                    } else {
                                        stringResource(R.string.library_action_search)
                                    },
                                    onClick = { viewModel.submitSearch() },
                                    enabled = !uiState.searching && uiState.query.isNotBlank(),
                                    primary = true,
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(LibrarySearchField.entries, key = { it.name }) { field ->
                                    val selected = uiState.field == field
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else NexioTheme.colorScheme.secondaryContainer,
                                        label = "fieldPillBg",
                                    )
                                    val fg by animateColorAsState(
                                        targetValue = if (selected) NexioTheme.colorScheme.primary
                                        else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        label = "fieldPillFg",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .clickable {
                                                if (!selected) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                viewModel.selectField(field)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = field.label,
                                            style = NexioTheme.textStyles.footnote1,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!uiState.searchError.isNullOrBlank()) {
                    item(key = "library_search_error") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            NexioText(
                                text = uiState.searchError.orEmpty(),
                                modifier = Modifier.padding(16.dp),
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (uiState.hasSearched && !uiState.searching) {
                    item(key = "library_search_header") {
                        SmallTitle(text = stringResource(R.string.library_search_results_header, uiState.searchTotal))
                    }
                }

                if (uiState.searching) {
                    if (vpnState is CampusVpnGateway.State.Connecting) {
                        item(key = "library_search_vpn_connecting") {
                            CampusTunnelConnectingHintCard()
                        }
                    }
                    item(key = "library_search_loading") {
                        NexioSkeletonListCard(rows = 4)
                    }
                } else if (!uiState.hasSearched) {
                    item(key = "library_search_hint") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                NexioText(
                                    text = stringResource(R.string.library_search_hint_title),
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = stringResource(R.string.library_search_hint_desc),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                } else if (!uiState.searching && uiState.searchResults.isEmpty() && uiState.searchError == null) {
                    item(key = "library_search_empty") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            NexioText(
                                text = stringResource(R.string.library_search_empty),
                                modifier = Modifier.padding(16.dp),
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.searchResults,
                        key = { "book_${it.bibId}_${it.callNumber}" },
                    ) { book ->
                        LibraryBookCard(
                            book = book,
                            onClick = { viewModel.openBookDetail(book.bibId, book.title) },
                        )
                    }

                    if (uiState.searchResults.size < uiState.searchTotal) {
                        item(key = "library_search_load_more") {
                            NexioTextButton(
                                text = if (uiState.loadingMoreSearch) {
                                    stringResource(R.string.library_loading_more)
                                } else {
                                    stringResource(R.string.library_search_load_more, uiState.searchResults.size, uiState.searchTotal)
                                },
                                onClick = { viewModel.loadMoreSearch() },
                                enabled = !uiState.loadingMoreSearch,
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            } else {
                // 我的借阅
                if (uiState.loansNotLoggedIn) {
                    item(key = "library_loans_not_logged_in") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = stringResource(R.string.library_loans_unbound_title),
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = uiState.loansError ?: stringResource(R.string.library_loans_unbound_desc),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = stringResource(R.string.library_loans_unbound_action),
                                    onClick = { onNavigate(Destination.PortalBind) },
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else {
                    if (!uiState.loansError.isNullOrBlank()) {
                        item(key = "library_loans_error") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                NexioText(
                                    text = uiState.loansError.orEmpty(),
                                    modifier = Modifier.padding(16.dp),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    item(key = "library_loans_header") {
                        SmallTitle(
                            text = if (uiState.loadingLoans) {
                                stringResource(R.string.library_loans_loading)
                            } else {
                                stringResource(R.string.library_loans_header, uiState.loansTotal)
                            },
                        )
                    }

                    if (uiState.loadingLoans && uiState.loans.isEmpty()) {
                        item(key = "library_loans_skeleton") {
                            NexioSkeletonListCard(rows = 4)
                        }
                    } else if (!uiState.loadingLoans && uiState.loans.isEmpty() && uiState.loansError == null) {
                        item(key = "library_loans_empty") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                NexioText(
                                    text = stringResource(R.string.library_loans_empty),
                                    modifier = Modifier.padding(16.dp),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    } else {
                        items(
                            items = uiState.loans,
                            key = { "loan_${it.bibId}_${it.dueDate}_${it.title}" },
                        ) { loan ->
                            LibraryLoanCard(
                                loan = loan,
                                onClick = {
                                    if (loan.bibId.isNotBlank()) {
                                        viewModel.openBookDetail(loan.bibId, loan.title)
                                    }
                                },
                            )
                        }

                        if (uiState.loans.size < uiState.loansTotal) {
                            item(key = "library_loans_load_more") {
                                NexioTextButton(
                                    text = if (uiState.loadingMoreLoans) {
                                        stringResource(R.string.library_loading_more)
                                    } else {
                                        stringResource(R.string.library_loans_load_more)
                                    },
                                    onClick = { viewModel.loadMoreLoans() },
                                    enabled = !uiState.loadingMoreLoans,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    LibraryDetailBottomSheet(
        viewModel = viewModel,
        onDismiss = viewModel::dismissBookDetail,
    )
}

@Composable
private fun LibraryBookCard(
    book: LibraryBookSummary,
    onClick: () -> Unit,
) {
    val available = book.availableCopies
    val total = book.totalCopies
    val hasAvailable = (available ?: 0) > 0
    val badgeBg = if (hasAvailable) AvailableGreen.copy(alpha = 0.14f)
    else NexioTheme.colorScheme.secondaryContainer
    val badgeFg = if (hasAvailable) AvailableGreen
    else NexioTheme.colorScheme.onSurfaceVariantSummary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = book.title,
                    modifier = Modifier.weight(1f),
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (available != null || total != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = when {
                                available != null && total != null -> stringResource(R.string.library_copies_available_total, available, total)
                                available != null -> stringResource(R.string.library_copies_available, available)
                                else -> stringResource(R.string.library_copies_total, total ?: 0)
                            },
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = badgeFg,
                        )
                    }
                }
            }

            val meta = listOf(book.author, book.publisher, book.pubYear)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotBlank()) {
                NexioText(
                    text = meta,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (book.callNumber.isNotBlank()) {
                NexioText(
                    text = stringResource(R.string.library_call_number_format, book.callNumber),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun LibraryLoanCard(
    loan: LibraryLoanItem,
    onClick: () -> Unit,
) {
    val (badgeBg, badgeFg) = when (loan.statusCode.lowercase()) {
        "overdue" -> NexioTheme.colorScheme.error.copy(alpha = 0.14f) to NexioTheme.colorScheme.error
        "soon" -> WarningAmber.copy(alpha = 0.16f) to WarningAmber
        else -> AvailableGreen.copy(alpha = 0.14f) to AvailableGreen
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = loan.title,
                    modifier = Modifier.weight(1f),
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = loan.statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeFg,
                    )
                }
            }

            val sub = listOf(loan.author, loan.location)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (sub.isNotBlank()) {
                NexioText(
                    text = sub,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = stringResource(
                    R.string.library_loan_dates_format,
                    loan.loanDate.ifBlank { "-" },
                    loan.dueDate.ifBlank { "-" },
                ),
                style = TextStyle(
                    fontSize = 12.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LibraryDetailBottomSheet(
    viewModel: LibraryViewModel,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val outerSheet = uiState.detailSheet
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = outerSheet != null,
        title = stringResource(R.string.library_detail_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val innerUiState by viewModel.uiState.collectAsStateWithLifecycle()
        val sheet = innerUiState.detailSheet ?: return@BlurBottomSheet
        val scrollState = rememberScrollState()
        val coverBitmap = remember(sheet.coverBytes) {
            sheet.coverBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            if (sheet.loading) {
                NexioText(
                    text = stringResource(R.string.library_detail_loading),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                if (!sheet.error.isNullOrBlank()) {
                    NexioText(
                        text = sheet.error,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                }

                sheet.detail?.let { detail ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = detail.title.ifBlank { sheet.fallbackTitle },
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(82.dp)
                                        .height(114.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NexioTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (coverBitmap != null) {
                                        Image(
                                            bitmap = coverBitmap,
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        NexioText(
                                            text = if (sheet.loadingCover) {
                                                stringResource(R.string.library_cover_loading)
                                            } else {
                                                stringResource(R.string.library_cover_empty)
                                            },
                                            fontSize = 11.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (detail.author.isNotBlank()) DetailMetaRow(stringResource(R.string.library_meta_author), detail.author)
                                    if (detail.publisher.isNotBlank()) DetailMetaRow(stringResource(R.string.library_meta_publisher), detail.publisher)
                                    if (detail.isbns.isNotEmpty()) DetailMetaRow(stringResource(R.string.library_meta_isbn), detail.isbns.joinToString(" / "))
                                    if (detail.price.isNotBlank()) DetailMetaRow(stringResource(R.string.library_meta_price), detail.price)
                                    if (!detail.pageCount.isNullOrBlank()) DetailMetaRow(stringResource(R.string.library_meta_pages), detail.pageCount)
                                }
                            }
                            if (detail.summary.isNotBlank()) {
                                NexioText(
                                    text = detail.summary,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                SmallTitle(text = stringResource(R.string.library_holdings_header, sheet.holdings.size))
                if (sheet.holdings.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        NexioText(
                            text = stringResource(R.string.library_holdings_empty),
                            modifier = Modifier.padding(14.dp),
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sheet.holdings.forEach { holding ->
                            LibraryHoldingRow(holding)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            modifier = Modifier.weight(1f),
            style = NexioTheme.textStyles.footnote1.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LibraryHoldingRow(holding: LibraryHolding) {
    val badgeBg = if (holding.isAvailable) AvailableGreen.copy(alpha = 0.14f)
    else NexioTheme.colorScheme.secondaryContainer
    val badgeFg = if (holding.isAvailable) AvailableGreen
    else NexioTheme.colorScheme.onSurfaceVariantSummary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val unknownPlace = stringResource(R.string.library_holding_unknown_place)
                val place = listOf(holding.libraryName, holding.location)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · ")
                    .ifBlank { unknownPlace }
                NexioText(
                    text = place,
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                )
                val shelfInfo = listOfNotNull(
                    holding.callNumber.takeIf { it.isNotBlank() }?.let { stringResource(R.string.library_call_number_format, it) },
                    holding.shelfMark.takeIf { it.isNotBlank() }?.let { stringResource(R.string.library_holding_shelf_format, it) },
                ).joinToString(" · ")
                if (shelfInfo.isNotBlank()) {
                    NexioText(
                        text = shelfInfo,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                NexioText(
                    text = holding.status,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = badgeFg,
                )
            }
        }
    }
}

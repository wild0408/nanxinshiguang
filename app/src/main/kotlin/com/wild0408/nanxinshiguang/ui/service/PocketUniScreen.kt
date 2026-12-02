package com.wild0408.nanxinshiguang.ui.service

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniActivityItem
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniActivitySort
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniAuthState
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniConstants
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniCreditActivityRecord
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniCreditApplyRecord
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniCreditCategory
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniMyActivityType
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniUserProfile
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.portal.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.ui.viewmodel.service.PocketUniCreditSubTab
import com.wild0408.nanxinshiguang.ui.viewmodel.service.PocketUniLoginMode
import com.wild0408.nanxinshiguang.ui.viewmodel.service.PocketUniTab
import com.wild0408.nanxinshiguang.ui.viewmodel.service.PocketUniUiState
import com.wild0408.nanxinshiguang.ui.viewmodel.service.PocketUniViewModel
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale

private val PuGreen = Color(0xFF2E9E5B)
private val PuRed = Color(0xFFE05252)
private val PuAmber = Color(0xFFD9822B)

@Composable
fun PocketUniScreen(
    onBack: () -> Unit,
    viewModel: PocketUniViewModel = koinViewModel(),
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val creditSummary by viewModel.creditSummary.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showAccountSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopQrPolling() }
    }

    val isLoggedIn = authState is PocketUniAuthState.LoggedIn

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = "PU 第二课堂",
            onBack = onBack,
            endAction = if (isLoggedIn) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { showAccountSheet = true },
                            backdrop = backdrop,
                            icon = ImageVector.vectorResource(R.drawable.person_24px),
                            contentDescription = "PU 账号管理",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                viewModel.refreshCurrentTab()
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = "刷新",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            } else {
                null
            },
        ) { paddingValues, scrollBehavior, _ ->
            when (val auth = authState) {
                PocketUniAuthState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "正在读取 PU 登录状态…",
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                PocketUniAuthState.LoggedOut,
                is PocketUniAuthState.Invalid,
                -> {
                    PocketUniLoginContent(
                        uiState = uiState,
                        invalidHint = (auth as? PocketUniAuthState.Invalid)?.message,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        viewModel = viewModel,
                    )
                }

                is PocketUniAuthState.LoggedIn -> {
                    PocketUniDashboardContent(
                        uiState = uiState,
                        profile = profile,
                        creditSummary = creditSummary,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        viewModel = viewModel,
                        onOpenAccountSheet = { showAccountSheet = true },
                    )
                }
            }
        }

        PocketUniActivityDetailSheet(
            viewModel = viewModel,
            onDismiss = viewModel::dismissActivityDetail,
        )

        PocketUniAccountSheet(
            show = showAccountSheet && isLoggedIn,
            auth = authState as? PocketUniAuthState.LoggedIn,
            profile = profile,
            onDismiss = { showAccountSheet = false },
            onLogout = {
                showAccountSheet = false
                viewModel.logout()
            },
        )
    }
}

@Composable
private fun PocketUniLoginContent(
    uiState: PocketUniUiState,
    invalidHint: String?,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    viewModel: PocketUniViewModel,
) {
    val primary = NexioTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 顶部说明卡片
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = PocketUniConstants.NUIST_SCHOOL_NAME,
                        style = NexioTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = "独立登录",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
                NexioText(
                    text = "PU 口袋校园不经过学校统一身份认证，也无需校园网 VPN。凭据与令牌仅加密保存在本机。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (!invalidHint.isNullOrBlank()) {
                    NexioText(
                        text = invalidHint,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                }
            }
        }

        // 登录方式切换（账号密码 / PU App 扫码）
        if (uiState.smsChallenge == null) {
            SegmentedCardSwitcher(
                items = PocketUniLoginMode.entries,
                selected = uiState.loginMode,
                labelOf = { it.label },
                onSelect = viewModel::selectLoginMode,
            )
        }

        when {
            uiState.smsChallenge != null -> {
                val challenge = uiState.smsChallenge
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NexioText(
                            text = "短信安全验证",
                            style = NexioTheme.textStyles.title4,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "PU 账号开启了手机号二次验证，验证码将发送至 ${challenge.maskedPhone}。",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextField(
                                value = uiState.smsCodeInput,
                                onValueChange = viewModel::updateSmsCode,
                                label = "短信验证码",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                enabled = !uiState.loginLoading,
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = when {
                                    uiState.smsSending -> "发送中"
                                    uiState.smsCooldownSec > 0 -> "${uiState.smsCooldownSec}s"
                                    else -> "重新发送"
                                },
                                onClick = viewModel::sendSmsVerificationCode,
                                enabled = !uiState.smsSending && uiState.smsCooldownSec == 0,
                                primary = false,
                            )
                        }
                        if (!uiState.loginError.isNullOrBlank()) {
                            NexioText(
                                text = uiState.loginError,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                        NexioTextButton(
                            text = if (uiState.loginLoading) "验证中…" else "验证并登录",
                            onClick = viewModel::submitSmsVerification,
                            enabled = !uiState.loginLoading && uiState.smsCodeInput.isNotBlank(),
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioTextButton(
                            text = "返回账号密码登录",
                            onClick = viewModel::cancelSmsChallenge,
                            enabled = !uiState.loginLoading,
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            uiState.loginMode == PocketUniLoginMode.PASSWORD -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextField(
                            value = uiState.usernameInput,
                            onValueChange = viewModel::updateUsername,
                            label = "PU 账号（学号）",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            enabled = !uiState.loginLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioPasswordTextField(
                            value = uiState.passwordInput,
                            onValueChange = viewModel::updatePassword,
                            label = "PU 密码",
                            enabled = !uiState.loginLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = "本地加密记住密码",
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "令牌过期时自动无感续期",
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Switch(
                                checked = uiState.rememberPassword,
                                onCheckedChange = viewModel::updateRememberPassword,
                                enabled = !uiState.loginLoading,
                            )
                        }
                        if (!uiState.loginError.isNullOrBlank()) {
                            NexioText(
                                text = uiState.loginError,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                        NexioTextButton(
                            text = if (uiState.loginLoading) "登录中…" else "登录 PU 第二课堂",
                            onClick = viewModel::submitPasswordLogin,
                            enabled = !uiState.loginLoading &&
                                uiState.usernameInput.isNotBlank() &&
                                uiState.passwordInput.isNotBlank(),
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            else -> {
                val qrBitmap = remember(uiState.qrImageBytes) {
                    uiState.qrImageBytes?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                    }
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(204.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .clickable { viewModel.startQrLogin() }
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                qrBitmap != null && !uiState.qrExpired -> {
                                    Image(
                                        bitmap = qrBitmap,
                                        contentDescription = "PU 扫码登录二维码",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                uiState.qrLoading -> {
                                    NexioText(
                                        text = "加载中…",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = Color(0xFF666666),
                                    )
                                }

                                else -> {
                                    NexioText(
                                        text = "点击刷新二维码",
                                        style = NexioTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        color = primary,
                                    )
                                }
                            }
                        }
                        NexioText(
                            text = if (!uiState.qrExpired && uiState.qrCountdownSec > 0) {
                                "${uiState.qrStatusText}（${uiState.qrCountdownSec}s）"
                            } else {
                                uiState.qrStatusText
                            },
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                        NexioTextButton(
                            text = "刷新二维码",
                            onClick = viewModel::startQrLogin,
                            enabled = !uiState.qrLoading,
                            primary = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PocketUniDashboardContent(
    uiState: PocketUniUiState,
    profile: PocketUniUserProfile?,
    creditSummary: PocketUniCreditSummary?,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    viewModel: PocketUniViewModel,
    onOpenAccountSheet: () -> Unit,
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
            bottom = paddingValues.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "pu_tab_switcher") {
            SegmentedCardSwitcher(
                items = PocketUniTab.entries,
                selected = uiState.activeTab,
                labelOf = { it.label },
                onSelect = viewModel::selectTab,
            )
        }

        when (uiState.activeTab) {
            PocketUniTab.CREDIT -> {
                item(key = "pu_credit_hero") {
                    CreditHeroCard(
                        profile = profile,
                        summary = creditSummary,
                        refreshing = uiState.refreshingOverview,
                        error = uiState.overviewError,
                        onOpenAccount = onOpenAccountSheet,
                    )
                }

                item(key = "pu_credit_sub_tabs") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallTitle(text = "学分明细")
                        SegmentedCardSwitcher(
                            items = PocketUniCreditSubTab.entries,
                            selected = uiState.creditSubTab,
                            labelOf = { it.label },
                            onSelect = viewModel::selectCreditSubTab,
                        )
                    }
                }

                val categories = if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                    uiState.activityCategories
                } else {
                    uiState.applyCategories
                }
                val selectedCategoryId = if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                    uiState.selectedActivityCategoryId
                } else {
                    uiState.selectedApplyCategoryId
                }
                if (categories.isNotEmpty()) {
                    item(key = "pu_credit_categories") {
                        CreditCategoryFilterRow(
                            categories = categories,
                            selectedId = selectedCategoryId,
                            onSelect = viewModel::selectCreditCategory,
                        )
                    }
                }

                if (!uiState.creditDetailError.isNullOrBlank()) {
                    item(key = "pu_credit_error") {
                        ErrorRetryCard(
                            message = uiState.creditDetailError,
                            onRetry = { viewModel.loadCreditDetails(reset = true) },
                        )
                    }
                }

                if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                    if (uiState.activityCreditRecords.isEmpty()) {
                        item(key = "pu_credit_act_empty") {
                            EmptyStateCard(
                                text = if (uiState.creditDetailLoading) "正在加载活动学分明细…" else "暂无活动学分记录",
                            )
                        }
                    } else {
                        items(
                            items = uiState.activityCreditRecords,
                            key = { "credit_act_${it.id}_${it.name}" },
                        ) { record ->
                            CreditActivityRecordCard(record = record)
                        }
                        if (uiState.activityCreditHasMore) {
                            item(key = "pu_credit_act_more") {
                                LoadMoreRow(
                                    loading = uiState.creditDetailLoading,
                                    onLoadMore = { viewModel.loadCreditDetails(reset = false) },
                                )
                            }
                        }
                    }
                } else {
                    if (uiState.applyCreditRecords.isEmpty()) {
                        item(key = "pu_credit_apply_empty") {
                            EmptyStateCard(
                                text = if (uiState.creditDetailLoading) "正在加载成果认定明细…" else "暂无成果认定记录",
                            )
                        }
                    } else {
                        items(
                            items = uiState.applyCreditRecords,
                            key = { "credit_apply_${it.id}_${it.name}" },
                        ) { record ->
                            CreditApplyRecordCard(record = record)
                        }
                        if (uiState.applyCreditHasMore) {
                            item(key = "pu_credit_apply_more") {
                                LoadMoreRow(
                                    loading = uiState.creditDetailLoading,
                                    onLoadMore = { viewModel.loadCreditDetails(reset = false) },
                                )
                            }
                        }
                    }
                }
            }

            PocketUniTab.ACTIVITIES -> {
                item(key = "pu_activity_search_bar") {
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
                                    value = uiState.activityQuery,
                                    onValueChange = viewModel::updateActivityQuery,
                                    label = "搜索校园活动名称",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = "搜索",
                                    onClick = { viewModel.loadActivities(reset = true) },
                                    primary = true,
                                )
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(PocketUniActivitySort.entries) { sort ->
                                    FilterPill(
                                        label = sort.label,
                                        selected = uiState.activitySort == sort,
                                        onClick = { viewModel.selectActivitySort(sort) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (!uiState.activitiesError.isNullOrBlank()) {
                    item(key = "pu_act_err") {
                        ErrorRetryCard(
                            message = uiState.activitiesError,
                            onRetry = { viewModel.loadActivities(reset = true) },
                        )
                    }
                }

                if (uiState.activities.isEmpty()) {
                    item(key = "pu_act_empty") {
                        EmptyStateCard(
                            text = if (uiState.activitiesLoading) "正在加载校园活动…" else "暂无符合条件的校园活动",
                        )
                    }
                } else {
                    if (uiState.activitiesTotal > 0) {
                        item(key = "pu_act_count") {
                            SmallTitle(text = "共 ${uiState.activitiesTotal} 场活动")
                        }
                    }
                    items(
                        items = uiState.activities,
                        key = { "act_${it.id}" },
                    ) { item ->
                        ActivityItemCard(
                            item = item,
                            creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" },
                            onClick = { viewModel.openActivityDetail(item.id, item.name) },
                        )
                    }
                    if (uiState.activitiesHasMore) {
                        item(key = "pu_act_more") {
                            LoadMoreRow(
                                loading = uiState.activitiesLoading,
                                onLoadMore = { viewModel.loadActivities(reset = false) },
                            )
                        }
                    }
                }
            }

            PocketUniTab.MY_ACTIVITIES -> {
                item(key = "pu_my_filter") {
                    SegmentedCardSwitcher(
                        items = PocketUniMyActivityType.entries,
                        selected = uiState.myActivityType,
                        labelOf = { it.label },
                        onSelect = viewModel::selectMyActivityType,
                    )
                }

                if (!uiState.myActivitiesError.isNullOrBlank()) {
                    item(key = "pu_my_err") {
                        ErrorRetryCard(
                            message = uiState.myActivitiesError,
                            onRetry = { viewModel.loadMyActivities(reset = true) },
                        )
                    }
                }

                if (uiState.myActivities.isEmpty()) {
                    item(key = "pu_my_empty") {
                        EmptyStateCard(
                            text = if (uiState.myActivitiesLoading) {
                                "正在加载我的活动…"
                            } else {
                                "暂无「${uiState.myActivityType.label}」活动"
                            },
                        )
                    }
                } else {
                    if (uiState.myActivitiesTotal > 0) {
                        item(key = "pu_my_count") {
                            SmallTitle(text = "${uiState.myActivityType.label}（${uiState.myActivitiesTotal}）")
                        }
                    }
                    items(
                        items = uiState.myActivities,
                        key = { "my_act_${uiState.myActivityType.code}_${it.id}" },
                    ) { item ->
                        ActivityItemCard(
                            item = item,
                            creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" },
                            onClick = { viewModel.openActivityDetail(item.id, item.name) },
                        )
                    }
                    if (uiState.myActivitiesHasMore) {
                        item(key = "pu_my_more") {
                            LoadMoreRow(
                                loading = uiState.myActivitiesLoading,
                                onLoadMore = { viewModel.loadMyActivities(reset = false) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditHeroCard(
    profile: PocketUniUserProfile?,
    summary: PocketUniCreditSummary?,
    refreshing: Boolean,
    error: String?,
    onOpenAccount: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenAccount)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val avatarChar = profile?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = avatarChar,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = profile?.displayName?.ifBlank { "PU 用户" } ?: "PU 用户",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        val meta = listOfNotNull(
                            profile?.username?.takeIf { it.isNotBlank() },
                            profile?.degreeName?.takeIf { it.isNotBlank() },
                            profile?.roleAliasName?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            NexioText(
                                text = meta,
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                NexioText(
                    text = if (refreshing) "同步中…" else "账号",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                )
            }

            // 三项核心学分指标
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "总$creditUnit",
                    value = formatCredit(summary?.totalCredit),
                    accent = primary,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "活动$creditUnit",
                    value = formatCredit(summary?.activityCredit),
                    accent = PuGreen,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "成果认定",
                    value = formatCredit(summary?.applyCredit),
                    accent = PuAmber,
                    modifier = Modifier.weight(1f),
                )
            }

            if (summary != null && (summary.rank > 0 || summary.level.isNotBlank())) {
                val rankInfo = buildList {
                    if (summary.rank > 0) add("全校排名 #${summary.rank}")
                    if (summary.overPercent > 0.0) add("超越 ${formatCredit(summary.overPercent)}%")
                    if (summary.level.isNotBlank()) add("等级 ${summary.level}")
                }.joinToString(" · ")
                if (rankInfo.isNotBlank()) {
                    NexioText(
                        text = rankInfo,
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                NexioText(
                    text = error,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.09f))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NexioText(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
        )
        NexioText(
            text = label,
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CreditCategoryFilterRow(
    categories: List<PocketUniCreditCategory>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "cat_all") {
            FilterPill(
                label = "全部",
                selected = selectedId == null,
                onClick = { onSelect(null) },
            )
        }
        items(
            items = categories.filter { !it.isOther && it.id != null },
            key = { "cat_${it.id}_${it.name}" },
        ) { cat ->
            FilterPill(
                label = "${cat.name} (${formatCredit(cat.credit)})",
                selected = selectedId == cat.id,
                onClick = { onSelect(cat.id) },
            )
        }
    }
}

@Composable
private fun CreditActivityRecordCard(record: PocketUniCreditActivityRecord) {
    val primary = NexioTheme.colorScheme.primary
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = record.name.ifBlank { "未命名活动" },
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "+${formatCredit(record.credit)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                }
            }
            val meta = buildList {
                if (record.startTime.isNotBlank()) add(record.startTime.take(16))
                if (record.isSignIn.isNotBlank()) add("签到:${record.isSignIn}")
                if (record.isSignOut.isNotBlank()) add("签退:${record.isSignOut}")
                if (record.statusName.isNotBlank()) add(record.statusName)
            }.joinToString(" · ")
            if (meta.isNotBlank()) {
                NexioText(
                    text = meta,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CreditApplyRecordCard(record: PocketUniCreditApplyRecord) {
    val statusColor = when (record.status) {
        1 -> PuGreen
        -1 -> PuRed
        0 -> PuAmber
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = record.name.ifBlank { record.formName.ifBlank { "成果认定" } },
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = if (record.status == 1) "+${formatCredit(record.credit)}" else record.statusText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                    )
                }
            }
            val meta = buildList {
                if (record.formName.isNotBlank() && record.formName != record.name) add(record.formName)
                add(record.statusText)
                val time = record.auditTime.ifBlank { record.createdAt }.take(16)
                if (time.isNotBlank()) add(time)
            }.joinToString(" · ")
            NexioText(
                text = meta,
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActivityItemCard(
    item: PocketUniActivityItem,
    creditUnit: String,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val statusColor = when (item.statusName) {
        "进行中" -> PuGreen
        "未开始" -> PuRed
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = item.name.ifBlank { "未命名活动" },
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.statusName.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.13f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = item.statusName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = statusColor,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.11f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    NexioText(
                        text = "${formatCredit(item.credit)} $creditUnit",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = primary,
                    )
                }
                if (item.allowUserCount > 0) {
                    NexioText(
                        text = "限 ${item.allowUserCount} 人",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (item.startTimeValue.isNotBlank()) {
                    NexioText(
                        text = item.startTimeValue,
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val timeRange = listOf(item.startTime.take(16), item.endTime.take(16))
                .filter { it.isNotBlank() }
                .joinToString(" ~ ")
            if (timeRange.isNotBlank()) {
                NexioText(
                    text = timeRange,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun PocketUniActivityDetailSheet(
    viewModel: PocketUniViewModel,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val outerSheet = uiState.detailSheet
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = outerSheet != null,
        title = "活动详情",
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
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val innerUiState by viewModel.uiState.collectAsStateWithLifecycle()
        val sheet = innerUiState.detailSheet ?: return@BlurBottomSheet
        var confirmDirectCancel by remember(sheet.activityId) { mutableStateOf(false) }
        var showCancelReasonInput by remember(sheet.activityId) { mutableStateOf(false) }
        var cancelReason by remember(sheet.activityId) { mutableStateOf("") }

        AnimatedContent(
            targetState = sheet.successFeedback,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "puActionSuccessAnim",
        ) { success ->
            if (success != null) {
                PocketUniSuccessStage(
                    title = success.title,
                    subtitle = success.subtitle,
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                            else Modifier,
                        )
                        .overScrollVertical()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

            when {
                sheet.loading -> {
                    NexioText(
                        text = "正在加载活动详情…",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                !sheet.error.isNullOrBlank() -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NexioText(
                                text = sheet.error,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                            NexioTextButton(
                                text = "重新加载",
                                onClick = { viewModel.openActivityDetail(sheet.activityId, sheet.fallbackTitle) },
                                primary = false,
                            )
                        }
                    }
                }

                sheet.detail != null -> {
                    val detail = sheet.detail
                    val primary = NexioTheme.colorScheme.primary

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = detail.name.ifBlank { sheet.fallbackTitle },
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (detail.statusName.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(primary.copy(alpha = 0.12f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        NexioText(
                                            text = detail.statusName,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = primary,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PuGreen.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    NexioText(
                                        text = "${formatCredit(detail.credit)} 学分",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PuGreen,
                                    )
                                }
                            }

                            // 报名与签到计数
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val allowLabel = if (detail.allowUserCount > 0) detail.allowUserCount.toString() else "不限"
                                MetricTile(
                                    label = "已报名 / 上限",
                                    value = "${detail.joinUserCount}/$allowLabel",
                                    accent = primary,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricTile(
                                    label = "已签到",
                                    value = detail.signInUserCount.toString(),
                                    accent = PuGreen,
                                    modifier = Modifier.weight(1f),
                                )
                                if (detail.needSignOut) {
                                    MetricTile(
                                        label = "已签退",
                                        value = detail.signOutUserCount.toString(),
                                        accent = PuAmber,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (detail.startTime.isNotBlank()) {
                                DetailRow("活动时间", "${detail.startTime} ~ ${detail.endTime}")
                            }
                            if (detail.joinStartTime.isNotBlank()) {
                                DetailRow("报名时间", "${detail.joinStartTime} ~ ${detail.joinEndTime}")
                            }
                            if (detail.address.isNotBlank()) {
                                DetailRow("活动地点", detail.address)
                            }
                            if (detail.categoryName.isNotBlank()) {
                                DetailRow("活动分类", detail.categoryName)
                            }
                            if (detail.sponsor.isNotBlank()) {
                                DetailRow("主办单位", detail.sponsor)
                            }
                        }
                    }

                    if (detail.description.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = "活动简介",
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = detail.description,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    if (!sheet.actionMessage.isNullOrBlank()) {
                        NexioText(
                            text = sheet.actionMessage,
                            style = NexioTheme.textStyles.footnote1,
                            color = if (sheet.actionIsError) NexioTheme.colorScheme.error else PuGreen,
                        )
                    }

                    // 报名 / 取消报名操作区
                    when {
                        detail.canJoin -> {
                            NexioTextButton(
                                text = if (sheet.actionLoading) "正在报名…" else detail.buttonName.ifBlank { "立即报名" },
                                onClick = viewModel::joinCurrentActivity,
                                enabled = !sheet.actionLoading,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        detail.canDirectCancel -> {
                            if (!confirmDirectCancel) {
                                NexioTextButton(
                                    text = detail.buttonName.ifBlank { "取消报名" },
                                    onClick = { confirmDirectCancel = true },
                                    enabled = !sheet.actionLoading,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioText(
                                            text = "确定要取消本次活动报名吗？",
                                            style = NexioTheme.textStyles.body2,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            NexioTextButton(
                                                text = "暂不取消",
                                                onClick = { confirmDirectCancel = false },
                                                enabled = !sheet.actionLoading,
                                                primary = false,
                                                modifier = Modifier.weight(1f),
                                            )
                                            NexioTextButton(
                                                text = if (sheet.actionLoading) "提交中…" else "确认取消",
                                                onClick = {
                                                    confirmDirectCancel = false
                                                    viewModel.cancelDirectCurrentActivity()
                                                },
                                                enabled = !sheet.actionLoading,
                                                primary = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        detail.canApplyCancel -> {
                            if (!showCancelReasonInput) {
                                NexioTextButton(
                                    text = detail.buttonName.ifBlank { "申请取消报名" },
                                    onClick = { showCancelReasonInput = true },
                                    enabled = !sheet.actionLoading,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioText(
                                            text = "该活动取消报名需要审核，请填写取消原因（最多 50 字）：",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        TextField(
                                            value = cancelReason,
                                            onValueChange = { if (it.length <= 50) cancelReason = it },
                                            label = "取消原因",
                                            useLabelAsPlaceholder = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            NexioTextButton(
                                                text = "返回",
                                                onClick = { showCancelReasonInput = false },
                                                enabled = !sheet.actionLoading,
                                                primary = false,
                                                modifier = Modifier.weight(1f),
                                            )
                                            NexioTextButton(
                                                text = if (sheet.actionLoading) "提交中…" else "提交申请",
                                                onClick = { viewModel.cancelApplyCurrentActivity(cancelReason) },
                                                enabled = !sheet.actionLoading && cancelReason.isNotBlank(),
                                                primary = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        detail.buttonEvent == "signIn" || detail.buttonEvent == "signOut" -> {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                NexioText(
                                    text = "当前处于「${detail.buttonName.ifBlank { "签到/签退" }}」阶段，请前往 PU 口袋校园 App 完成现场定位或扫码签到。",
                                    modifier = Modifier.padding(14.dp),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        detail.buttonName.isNotBlank() -> {
                            NexioTextButton(
                                text = detail.buttonName,
                                onClick = {},
                                enabled = false,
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
}

@Composable
private fun PocketUniSuccessStage(
    title: String,
    subtitle: String,
    bottomInset: androidx.compose.ui.unit.Dp,
    onFinished: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(1100)
        onFinished()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                else Modifier,
            )
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 88.dp,
                bottom = bottomInset + 28.dp,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCheckmarkBadge(
            color = PuGreen,
            modifier = Modifier.size(76.dp),
        )
        Spacer(modifier = Modifier.height(18.dp))
        NexioText(
            text = title,
            style = NexioTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PocketUniAccountSheet(
    show: Boolean,
    auth: PocketUniAuthState.LoggedIn?,
    profile: PocketUniUserProfile?,
    onDismiss: () -> Unit,
    onLogout: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show,
        title = "PU 账号管理",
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
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailRow("姓名", profile?.displayName.orEmpty().ifBlank { "-" })
                    DetailRow("学号", profile?.username.orEmpty().ifBlank { auth?.username.orEmpty().ifBlank { "-" } })
                    DetailRow("学校", profile?.schoolName.orEmpty().ifBlank { PocketUniConstants.NUIST_SCHOOL_NAME })
                    DetailRow("自动续期", if (auth?.hasPassword == true) "已开启（本地加密存储）" else "未开启（扫码登录或未记住密码）")
                }
            }
            NexioTextButton(
                text = "退出 PU 登录",
                onClick = onLogout,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun <T> SegmentedCardSwitcher(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) NexioTheme.colorScheme.primary else Color.Transparent,
                    label = "puSegBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    label = "puSegFg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelect(item) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = labelOf(item),
                        style = NexioTheme.textStyles.body2,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.secondaryContainer
    val fg = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(64.dp),
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EmptyStateCard(text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = text,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = message,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            NexioText(
                text = "重试",
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onRetry)
                    .padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun LoadMoreRow(
    loading: Boolean,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        NexioTextButton(
            text = if (loading) "加载中…" else "加载更多",
            onClick = onLoadMore,
            enabled = !loading,
            primary = false,
        )
    }
}

private fun formatCredit(value: Double?): String {
    if (value == null) return "--"
    return String.format(Locale.US, "%.2f", value)
}

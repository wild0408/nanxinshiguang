package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun SevenMaSessionKickedBanner(kickedMessage: String) {
    val bannerShape = remember { ContinuousRoundedRectangle(16.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(SevenMaAmber.copy(alpha = 0.12f))
            .border(1.dp, SevenMaAmber.copy(alpha = 0.24f), bannerShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NexioText(
            text = stringResource(R.string.sevenma_session_kicked_title),
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = SevenMaAmber,
        )
        NexioText(
            text = kickedMessage,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/**
 * State D: Logged-out / session-kicked hero stage with ambient radial halo,
 * centered 76dp squircle bike emblem, capability card, and primary SMS login CTA.
 */
@Composable
internal fun SevenMaLoggedOutHeroStage(
    kickedMessage: String?,
    onOpenLogin: () -> Unit,
) {
    val isDark = NexioTheme.isDark
    val iconShape = remember { ContinuousRoundedRectangle(22.dp) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!kickedMessage.isNullOrBlank()) SevenMaSessionKickedBanner(kickedMessage)

        Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
            Canvas(modifier = Modifier.fillMaxWidth().height(210.dp)) {
                val radius = (size.width * 0.48f).coerceIn(130.dp.toPx(), 210.dp.toPx())
                val center = Offset(size.width * 0.5f, 66.dp.toPx())
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to SevenMaBlue.copy(alpha = if (isDark) 0.24f else 0.16f),
                            0.52f to SevenMaBlue.copy(alpha = if (isDark) 0.08f else 0.05f),
                            1.0f to Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(
                            elevation = if (isDark) 14.dp else 10.dp,
                            shape = iconShape,
                            ambientColor = SevenMaBlue.copy(alpha = 0.26f),
                            spotColor = SevenMaBlue.copy(alpha = 0.30f),
                        )
                        .clip(iconShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .border(0.75.dp, SevenMaBlue.copy(alpha = if (isDark) 0.34f else 0.22f), iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.pedal_bike_24px),
                        contentDescription = null,
                        tint = SevenMaBlue,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                NexioText(
                    text = stringResource(R.string.sevenma_hero_title),
                    style = NexioTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    color = NexioTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                NexioText(
                    text = stringResource(R.string.sevenma_hero_subtitle),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    R.string.sevenma_feature_scan_and_control,
                    R.string.sevenma_feature_cards_and_orders,
                    R.string.sevenma_feature_balance_and_alipay,
                ).forEach { resId ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(SevenMaBlue))
                        NexioText(
                            text = stringResource(resId),
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                NexioTextButton(
                    text = stringResource(R.string.sevenma_sms_login_cta),
                    onClick = onOpenLogin,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * State A: Top-priority unpaid trip hero card with warm-red soft tint,
 * tabular amount display, and balance / direct Alipay actions.
 */
@Composable
internal fun SevenMaUnpaidOrderHeroCard(
    order: SevenMaCyclingOrder,
    isPaying: Boolean,
    onPayBalance: () -> Unit,
    onPayAlipay: () -> Unit,
) {
    val cardShape = remember { ContinuousRoundedRectangle(18.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SevenMaRed.copy(alpha = 0.07f))
                .border(1.dp, SevenMaRed.copy(alpha = 0.18f), cardShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SevenMaBadgePill(text = stringResource(R.string.sevenma_unpaid_title), color = SevenMaRed)
                NexioText(
                    text = "¥${order.orderAmount}",
                    style = NexioTheme.textStyles.title2.copy(fontSize = 28.sp, fontFeatureSettings = TabularNumberFontFeature),
                    fontWeight = FontWeight.Bold,
                    color = SevenMaRed,
                )
            }
            val tripInfo = listOfNotNull(
                order.carNumber.takeIf { it.isNotBlank() }?.let { stringResource(R.string.sevenma_car_number_prefix, it) },
                order.createdAt.ifBlank { order.carStartTime }.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (tripInfo.isNotBlank()) {
                NexioText(
                    text = tripInfo,
                    style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = TabularNumberFontFeature),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NexioTextButton(
                    text = stringResource(R.string.sevenma_pay_balance),
                    onClick = onPayBalance,
                    enabled = !isPaying,
                    primary = false,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(if (isPaying) R.string.sevenma_action_processing else R.string.sevenma_pay_alipay),
                    onClick = onPayAlipay,
                    enabled = !isPaying,
                    primary = true,
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}

/**
 * State B: Live active riding cockpit with ticking MM:SS elapsed timer,
 * battery bar, primary lock/return CTA, 3-tile auxiliary controls, and subtle force-finish link.
 */
@Composable
internal fun SevenMaActiveRidingHeroCard(
    order: SevenMaCyclingOrder,
    isActionLoading: Boolean,
    onTempLock: () -> Unit,
    onUnlockCar: () -> Unit,
    onToggleHelmet: () -> Unit,
    onRingCar: () -> Unit,
    onRequestReturn: () -> Unit,
    onRequestFinish: () -> Unit,
    onRefreshStatus: () -> Unit,
) {
    val isTempLocked = order.temporaryLock == 1
    val cardShape = remember { ContinuousRoundedRectangle(18.dp) }
    val elapsedText = rememberElapsedRideTimer(order.carStartTime)
    val batteryPercent = remember(order.electricity) { parseBatteryPercent(order.electricity) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SevenMaGreen.copy(alpha = 0.07f))
                .border(1.dp, SevenMaGreen.copy(alpha = 0.18f), cardShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SevenMaLiveStatusPill(
                        text = stringResource(if (isTempLocked) R.string.sevenma_status_temp_locked else R.string.sevenma_status_riding),
                        color = if (isTempLocked) SevenMaAmber else SevenMaGreen,
                    )
                    NexioText(
                        text = order.carNumber,
                        style = NexioTheme.textStyles.title4.copy(fontFeatureSettings = TabularNumberFontFeature),
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (elapsedText.isNotBlank()) {
                        NexioText(
                            text = elapsedText,
                            style = NexioTheme.textStyles.title3.copy(fontFeatureSettings = TabularNumberFontFeature),
                            fontWeight = FontWeight.Bold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                    NexioText(
                        text = "¥${order.estimatedCost.ifBlank { order.orderAmount }}",
                        style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = TabularNumberFontFeature),
                        fontWeight = FontWeight.SemiBold,
                        color = SevenMaGreen,
                    )
                }
            }

            if (batteryPercent != null) SevenMaBatteryProgressRow(percent = batteryPercent)

            val metaParts = buildList {
                if (batteryPercent == null && order.electricity.isNotBlank()) {
                    val elec = if (order.electricity.endsWith("%")) order.electricity else "${order.electricity}%"
                    add(stringResource(R.string.sevenma_riding_battery_compact, elec))
                }
                if (order.mileage.isNotBlank()) add(stringResource(R.string.sevenma_riding_mileage_compact, order.mileage))
                if (order.carStartTime.isNotBlank()) add(order.carStartTime)
            }
            if (metaParts.isNotEmpty()) {
                NexioText(
                    text = metaParts.joinToString(" · "),
                    style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = TabularNumberFontFeature),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (order.backCarMode == 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(SevenMaAmber.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    NexioText(
                        text = stringResource(R.string.sevenma_riding_manual_return_banner),
                        style = NexioTheme.textStyles.footnote1,
                        color = SevenMaAmber,
                    )
                }
            }

            NexioTextButton(
                text = stringResource(
                    if (order.backCarMode == 2) R.string.sevenma_action_refresh_status else R.string.sevenma_action_return_lock,
                ),
                onClick = if (order.backCarMode == 2) onRefreshStatus else onRequestReturn,
                enabled = !isActionLoading,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (order.showOpenCloseHelmetBtn) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SevenMaAuxControlTile(
                            label = stringResource(R.string.sevenma_action_temp_lock),
                            iconRes = R.drawable.schedule_24px,
                            tint = if (isTempLocked) SevenMaAmber else NexioTheme.colorScheme.onSurface,
                            containerColor = if (isTempLocked) SevenMaAmber.copy(alpha = 0.14f) else NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            enabled = !isActionLoading,
                            onClick = onTempLock,
                            modifier = Modifier.weight(1f),
                        )
                        SevenMaAuxControlTile(
                            label = stringResource(R.string.sevenma_action_unlock),
                            iconRes = R.drawable.pedal_bike_24px,
                            tint = SevenMaGreen,
                            containerColor = SevenMaGreen.copy(alpha = 0.12f),
                            enabled = !isActionLoading,
                            onClick = onUnlockCar,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SevenMaAuxControlTile(
                            label = stringResource(R.string.sevenma_action_helmet),
                            iconRes = R.drawable.check_circle_24px,
                            tint = NexioTheme.colorScheme.onSurface,
                            containerColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            enabled = !isActionLoading,
                            onClick = onToggleHelmet,
                            modifier = Modifier.weight(1f),
                        )
                        SevenMaAuxControlTile(
                            label = stringResource(R.string.sevenma_action_ring),
                            iconRes = R.drawable.ic_notification,
                            tint = NexioTheme.colorScheme.onSurface,
                            containerColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            enabled = !isActionLoading,
                            onClick = onRingCar,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SevenMaAuxControlTile(
                        label = stringResource(R.string.sevenma_action_temp_lock),
                        iconRes = R.drawable.schedule_24px,
                        tint = if (isTempLocked) SevenMaAmber else NexioTheme.colorScheme.onSurface,
                        containerColor = if (isTempLocked) SevenMaAmber.copy(alpha = 0.14f) else NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        enabled = !isActionLoading,
                        onClick = onTempLock,
                        modifier = Modifier.weight(1f),
                    )
                    SevenMaAuxControlTile(
                        label = stringResource(R.string.sevenma_action_unlock),
                        iconRes = R.drawable.pedal_bike_24px,
                        tint = SevenMaGreen,
                        containerColor = SevenMaGreen.copy(alpha = 0.12f),
                        enabled = !isActionLoading,
                        onClick = onUnlockCar,
                        modifier = Modifier.weight(1f),
                    )
                    SevenMaAuxControlTile(
                        label = stringResource(R.string.sevenma_action_ring),
                        iconRes = R.drawable.ic_notification,
                        tint = NexioTheme.colorScheme.onSurface,
                        containerColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        enabled = !isActionLoading,
                        onClick = onRingCar,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isActionLoading, onClick = onRequestFinish)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = stringResource(R.string.sevenma_riding_force_finish_hint),
                    style = NexioTheme.textStyles.footnote2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * State C: Default logged-in flagship cockpit combining wallet balance, account pill,
 * 3-metric strip (credit / points / active passes), and primary scan + lookup + nearby bar.
 */
@Composable
internal fun SevenMaIdleMobilityHeroCard(
    auth: SevenMaAuthState.LoggedIn,
    overviewState: SevenMaOverviewState,
    onScanQr: () -> Unit,
    onOpenCarInput: () -> Unit,
    onOpenNearby: () -> Unit,
) {
    val profile = overviewState.profile
    val schoolLabel = profile?.schoolName?.ifBlank { auth.schoolName } ?: auth.schoolName
    val phoneLabel = auth.phoneMasked.ifBlank { stringResource(R.string.sevenma_account_default_name) }
    val balanceText = profile?.balance?.ifBlank { "0.00" } ?: "0.00"
    val creditScore = profile?.creditScore ?: 0
    val points = profile?.points ?: 0
    val activeCardCount = remember(overviewState.cards) { overviewState.cards.count { !isSevenMaCardExpired(it) } }
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val actionShape = remember { ContinuousRoundedRectangle(14.dp) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = stringResource(R.string.sevenma_stat_balance),
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "¥$balanceText",
                        style = NexioTheme.textStyles.title2.copy(fontSize = 28.sp, fontFeatureSettings = TabularNumberFontFeature),
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                val accountPillText = listOfNotNull(
                    schoolLabel.takeIf { it.isNotBlank() },
                    phoneLabel.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .border(0.5.dp, NexioTheme.colorScheme.outline.copy(alpha = 0.14f), pillShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = accountPillText,
                        style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = TabularNumberFontFeature),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SevenMaStripMetric(
                    label = stringResource(R.string.sevenma_stat_credit),
                    value = stringResource(R.string.sevenma_stat_credit_format, creditScore),
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(0.5.dp).height(24.dp).background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)))
                SevenMaStripMetric(
                    label = stringResource(R.string.sevenma_stat_points),
                    value = points.toString(),
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(0.5.dp).height(24.dp).background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)))
                SevenMaStripMetric(
                    label = stringResource(R.string.sevenma_stat_active_cards),
                    value = stringResource(R.string.sevenma_stat_active_cards_format, activeCardCount),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1.45f)
                        .height(48.dp)
                        .clip(actionShape)
                        .background(NexioTheme.colorScheme.primary)
                        .pressSpringClickable(pressedScale = 0.96f, hapticOnClick = true, onClick = onScanQr)
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    NexioText(
                        text = stringResource(R.string.sevenma_action_scan_bike),
                        style = NexioTheme.textStyles.body2,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onPrimary,
                        maxLines = 1,
                    )
                }
                SevenMaCompactActionTile(
                    label = stringResource(R.string.sevenma_action_input_number),
                    iconRes = R.drawable.search_24px,
                    onClick = onOpenCarInput,
                    modifier = Modifier.weight(0.78f),
                )
                SevenMaCompactActionTile(
                    label = stringResource(R.string.sevenma_action_nearby_bikes),
                    iconRes = R.drawable.location_on_24px,
                    onClick = onOpenNearby,
                    modifier = Modifier.weight(0.78f),
                )
            }
        }
    }
}

@Composable
private fun SevenMaLiveStatusPill(text: String, color: Color) {
    val transition = rememberInfiniteTransition(label = "sevenma_live_dot")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sevenma_live_dot_alpha",
    )
    Row(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(6.dp).alpha(dotAlpha).clip(CircleShape).background(color))
        NexioText(text = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun SevenMaBatteryProgressRow(percent: Int) {
    val clamped = percent.coerceIn(0, 100)
    val barColor = when {
        clamped >= 50 -> SevenMaGreen
        clamped >= 20 -> SevenMaAmber
        else -> SevenMaRed
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NexioText(
            text = stringResource(R.string.sevenma_riding_battery_compact, "$clamped%"),
            style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = TabularNumberFontFeature),
            fontWeight = FontWeight.Medium,
            color = barColor,
        )
        Box(modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(999.dp)).background(barColor.copy(alpha = 0.16f))) {
            Box(modifier = Modifier.fillMaxWidth(clamped / 100f).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(barColor))
        }
    }
}

@Composable
private fun SevenMaAuxControlTile(
    label: String,
    iconRes: Int,
    tint: Color,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = remember { ContinuousRoundedRectangle(12.dp) }
    val effectiveTint = if (enabled) tint else tint.copy(alpha = 0.4f)
    Column(
        modifier = modifier
            .clip(tileShape)
            .background(containerColor)
            .pressSpringClickable(pressedScale = 0.96f, hapticOnClick = true, enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NexioIcon(imageVector = ImageVector.vectorResource(iconRes), contentDescription = null, tint = effectiveTint, modifier = Modifier.size(18.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            fontWeight = FontWeight.Medium,
            color = effectiveTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SevenMaStripMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        NexioText(
            text = value,
            style = NexioTheme.textStyles.body1.copy(fontFeatureSettings = TabularNumberFontFeature),
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        NexioText(text = label, style = NexioTheme.textStyles.footnote2, color = NexioTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
    }
}

@Composable
private fun SevenMaCompactActionTile(label: String, iconRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tileShape = remember { ContinuousRoundedRectangle(14.dp) }
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(tileShape)
            .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .pressSpringClickable(pressedScale = 0.96f, hapticOnClick = true, onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NexioIcon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = null,
            tint = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.size(17.dp),
        )
        NexioText(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun rememberElapsedRideTimer(carStartTime: String): String {
    val startMs = remember(carStartTime) { parseRideStartTimeMs(carStartTime) }
    var elapsedSeconds by remember(startMs) {
        mutableLongStateOf(if (startMs != null) ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L) else -1L)
    }
    LaunchedEffect(startMs) {
        if (startMs == null) {
            elapsedSeconds = -1L
            return@LaunchedEffect
        }
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    if (elapsedSeconds < 0L) return ""
    val hours = elapsedSeconds / 3600L
    val minutes = (elapsedSeconds % 3600L) / 60L
    val seconds = elapsedSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun parseRideStartTimeMs(raw: String): Long? =
    raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(it)?.time }.getOrNull()
    }

private fun parseBatteryPercent(raw: String): Int? =
    raw.replace("%", "").trim().toDoubleOrNull()?.toInt()?.coerceIn(0, 100)

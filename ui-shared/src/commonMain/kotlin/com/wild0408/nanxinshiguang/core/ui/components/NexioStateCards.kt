package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

/**
 * OpenType tabular-nums feature tag for aligned numeric metrics, countdowns, and timestamps.
 */
const val TabularNumberFontFeature = "tnum"

/**
 * Returns a copy of this [TextStyle] with OpenType tabular figures enabled (`tnum`).
 */
fun TextStyle.withTabularNumbers(): TextStyle = copy(fontFeatureSettings = TabularNumberFontFeature)

/**
 * Smooth infinite shimmer placeholder block built on Compose Foundation + NexioUI tokens.
 */
@Composable
fun NexioShimmerBox(
    modifier: Modifier,
    shape: Shape = ContinuousRoundedRectangle(10.dp),
) {
    val isDark = NexioTheme.isDark
    val baseColor = NexioTheme.colorScheme.surfaceContainerHigh
    val highlightColor = NexioTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.07f)

    val transition = rememberInfiniteTransition(label = "nexio_shimmer")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "nexio_shimmer_progress",
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseColor)
            .drawBehind {
                val width = size.width.coerceAtLeast(1f)
                val height = size.height.coerceAtLeast(1f)
                val startX = width * shimmerProgress
                val bandWidth = width * 0.55f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            baseColor.copy(alpha = 0f),
                            highlightColor,
                            baseColor.copy(alpha = 0f),
                        ),
                        start = Offset(startX - bandWidth, 0f),
                        end = Offset(startX + bandWidth, height),
                    ),
                )
            },
    )
}

/**
 * Reusable skeleton placeholder card matching NexioUI [Card] geometry.
 */
@Composable
fun NexioSkeletonListCard(
    modifier: Modifier = Modifier,
    rows: Int = 3,
) {
    val rowCount = rows.coerceAtLeast(1)
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(rowCount) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NexioShimmerBox(
                        modifier = Modifier.size(36.dp),
                        shape = ContinuousRoundedRectangle(10.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        val titleFraction = when (index % 3) {
                            0 -> 0.62f
                            1 -> 0.50f
                            else -> 0.72f
                        }
                        val subFraction = when (index % 3) {
                            0 -> 0.40f
                            1 -> 0.56f
                            else -> 0.34f
                        }
                        NexioShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(titleFraction)
                                .height(14.dp),
                            shape = ContinuousRoundedRectangle(6.dp),
                        )
                        NexioShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(subFraction)
                                .height(11.dp),
                            shape = ContinuousRoundedRectangle(5.dp),
                        )
                    }
                    NexioShimmerBox(
                        modifier = Modifier
                            .width(44.dp)
                            .height(20.dp),
                        shape = ContinuousCapsule,
                    )
                }
            }
        }
    }
}

/**
 * Unified empty state card with optional call-to-action button.
 */
@Composable
fun NexioEmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                NexioTextButton(
                    text = actionLabel,
                    onClick = onAction,
                    primary = false,
                )
            }
        }
    }
}

/**
 * Unified error + retry card for failed data fetches.
 */
@Composable
fun NexioErrorRetryCard(
    title: String = "加载失败",
    message: String,
    retryLabel: String = "重试",
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(ContinuousCapsule)
                        .background(NexioTheme.colorScheme.error),
                )
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
            NexioText(
                text = message,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            NexioTextButton(
                text = retryLabel,
                onClick = onRetry,
                primary = true,
            )
        }
    }
}

/**
 * Unified prompt card guiding unbound users to bind their unified portal account.
 */
@Composable
fun NexioPortalBindCard(
    title: String,
    subtitle: String,
    actionLabel: String = "前往绑定",
    onBind: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            NexioTextButton(
                text = actionLabel,
                onClick = onBind,
                primary = true,
            )
        }
    }
}

/**
 * Lightweight freshness indicator pill ("同步中…" / "刚刚更新" / "缓存于 MM-dd HH:mm").
 */
@Composable
fun NexioFreshnessChip(
    text: String,
    isRefreshing: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(ContinuousCapsule)
            .background(NexioTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(size = 11.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(ContinuousCapsule)
                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.75f)),
            )
        }
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

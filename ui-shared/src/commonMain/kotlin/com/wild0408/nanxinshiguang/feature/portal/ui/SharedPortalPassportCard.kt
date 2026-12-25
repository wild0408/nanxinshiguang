package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.haooz.softglass.shape.ContinuousCapsule

private val SharedPassportGreen = Color(0xFF2E9E5B)

/**
 * 跨平台统一门户数字身份通行证入口卡（供 Android / Desktop / iOS / HarmonyOS 设置页顶部插槽共用）。
 */
@Composable
fun SharedPortalPassportCard(
    portalState: PortalBindingState,
    profile: PortalUserProfile?,
    statusPillText: String? = null,
    statusPillColor: Color = SharedPassportGreen,
    onStatusPillClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = NexioTheme.colorScheme.primary
    val bound = portalState as? PortalBindingState.Bound
    val safeProfileName = profile?.name
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    val safeDepartment = profile?.departmentName
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    val displayName = when {
        bound != null -> safeProfileName
            ?: bound.bundle.studentId?.ifBlank { null }
            ?: "南信大统一门户"
        portalState == PortalBindingState.Loading -> "正在加载…"
        else -> "南信大统一身份认证"
    }
    val displaySub = when {
        bound != null -> listOfNotNull(
            bound.bundle.studentId?.takeIf { it.isNotBlank() }?.let { "学号 $it" },
            safeDepartment,
        ).joinToString(" · ").ifBlank { "统一身份认证已绑定" }
        portalState == PortalBindingState.Loading -> "正在读取认证状态…"
        else -> "未绑定，点击登录南信大统一门户"
    }
    val avatarText = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.975f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ContinuousCapsule)
                    .background(primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = avatarText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioText(
                        text = displayName,
                        style = NexioTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(ContinuousCapsule)
                            .background(
                                if (bound != null) SharedPassportGreen
                                else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                            ),
                    )
                    if (!statusPillText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousCapsule)
                                .background(statusPillColor.copy(alpha = 0.13f))
                                .then(
                                    if (onStatusPillClick != null) {
                                        Modifier.clickable(onClick = onStatusPillClick)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = statusPillText,
                                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = statusPillColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
                NexioText(
                    text = displaySub,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

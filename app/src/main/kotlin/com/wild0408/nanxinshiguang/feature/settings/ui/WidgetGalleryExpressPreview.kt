package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers

/**
 * 8. 快递取件码（4×2）— 与 `widget_express.xml` + `widget_item_express_node.xml` 保持 1:1 视觉一致。
 */
@Composable
internal fun ExpressWidgetPreviewContent() {
    val isDark = NexioTheme.isDark
    val textPrimary = if (isDark) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)
    val textSecondary = if (isDark) Color(0xFFA8A8AE) else Color(0xFF666666)
    val textHint = if (isDark) Color(0xFF7E7E85) else Color(0xFF9499A0)
    val divider = if (isDark) Color(0x1AFFFFFF) else Color(0x12000000)
    val neutralPillBg = if (isDark) Color(0xFF2E2E32) else Color(0xFFF0F2F5)
    val surfaceSubtle = if (isDark) Color(0xFF2B2B2E) else Color(0xFFF3F5F8)
    val warnColor = if (isDark) Color(0xFFF5A642) else Color(0xFFE08A1E)
    val warnBg = if (isDark) Color(0x24F5A642) else Color(0x1AE08A1E)
    val okColor = if (isDark) Color(0xFF4CD980) else Color(0xFF2E9E5B)
    val okBg = if (isDark) Color(0x244CD980) else Color(0x1A2E9E5B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
    ) {
        // 顶栏：包裹图标 + 标题 + 琥珀色待取胶囊 + 驿站数 + 圆形刷新按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.inventory_2_24px),
                contentDescription = null,
                colorFilter = ColorFilter.tint(warnColor),
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            NexioText(
                text = stringResource(R.string.express_title),
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 12.5.sp, lineHeight = 14.sp),
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(warnBg)
                    .padding(horizontal = 7.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(warnColor),
                )
                NexioText(
                    text = stringResource(R.string.widget_express_pending_badge, 2),
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.sp, lineHeight = 11.sp)
                        .withTabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = warnColor,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            NexioText(
                text = stringResource(R.string.widget_express_station_count, 2),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.5.sp, lineHeight = 11.sp)
                    .withTabularNumbers(),
                color = textHint,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(surfaceSubtle),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(textSecondary),
                    modifier = Modifier.size(11.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 两行快递取件码示例
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            ExpressPreviewParcelRow(
                code = "213-1-7599",
                carrier = stringResource(R.string.widget_gallery_preview_express_carrier_1),
                station = stringResource(R.string.widget_gallery_preview_express_station_1),
                warnColor = warnColor,
                okColor = okColor,
                okBg = okBg,
                neutralPillBg = neutralPillBg,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(divider),
            )
            ExpressPreviewParcelRow(
                code = "53-5-8238",
                carrier = stringResource(R.string.widget_gallery_preview_express_carrier_2),
                station = stringResource(R.string.widget_gallery_preview_express_station_2),
                warnColor = warnColor,
                okColor = okColor,
                okBg = okBg,
                neutralPillBg = neutralPillBg,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
            )
        }
    }
}

@Composable
private fun ExpressPreviewParcelRow(
    code: String,
    carrier: String,
    station: String,
    warnColor: Color,
    okColor: Color,
    okBg: Color,
    neutralPillBg: Color,
    textPrimary: Color,
    textSecondary: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(warnColor),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioText(
                    text = code,
                    style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.5.sp, lineHeight = 15.sp)
                        .withTabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(neutralPillBg)
                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                ) {
                    NexioText(
                        text = carrier,
                        style = NexioTheme.textStyles.footnote2.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                        color = textSecondary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.5.dp))
            NexioText(
                text = station,
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(okBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            NexioText(
                text = stringResource(R.string.widget_express_pick_action),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                fontWeight = FontWeight.Bold,
                color = okColor,
                maxLines = 1,
            )
        }
    }
}

package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature

val BentoBoundGreen = Color(0xFF2E9E5B)
val BentoAlertRed = Color(0xFFD93F3C)
val BentoWarmAmber = Color(0xFFE0821D)
val BentoAcademicIndigo = Color(0xFF4A6CF7)
val BentoExamViolet = Color(0xFF7B5CE6)
val BentoRoomTeal = Color(0xFF0E9AA7)
val BentoPocketUniRose = Color(0xFFDC547A)
val BentoBusBlue = Color(0xFF2B8AE2)
val BentoExpressAmber = Color(0xFFCF7A1E)
val BentoBookingOrange = Color(0xFFE07528)
val BentoLibraryEmerald = Color(0xFF1F8A70)
val BentoBulletinBlue = Color(0xFF3A7BD5)

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        NexioText(
            text = text,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun QuickActionPill(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
        )
    }
}

package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_tunnel_connecting_hint
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
fun CampusTunnelConnectingHintCard(
    text: String = stringResource(Res.string.bulletin_tunnel_connecting_hint),
) {
    val primary = NexioTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(ContinuousCapsule)
                    .background(primary),
            )
            NexioText(
                text = text,
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = primary,
            )
        }
    }
}

package com.wild0408.nanxinshiguang.feature.settings.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import java.util.Locale
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
internal fun StructuredChangelogCard(blocks: List<ChangelogBlock>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = "更新内容",
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            if (blocks.isEmpty()) {
                NexioText(
                    text = "包含体验优化与问题修复。",
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                ChangelogBlockList(blocks = blocks)
            }
        }
    }
}

@Composable
internal fun ChangelogBlockList(blocks: List<ChangelogBlock>) {
    blocks.forEachIndexed { index, block ->
        when (block) {
            is ChangelogBlock.Section -> {
                if (index > 0) Spacer(modifier = Modifier.height(4.dp))
                NexioText(
                    text = block.title,
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            is ChangelogBlock.Bullet -> {
                ChangelogBulletRow(
                    text = block.text,
                    indented = block.indented,
                )
            }

            is ChangelogBlock.Paragraph -> {
                NexioText(
                    text = block.text,
                    style = NexioTheme.textStyles.body2,
                    lineHeight = 20.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun ChangelogBulletRow(
    text: String,
    indented: Boolean,
) {
    val onSurface = NexioTheme.colorScheme.onSurface
    val summaryColor = NexioTheme.colorScheme.onSurfaceVariantSummary
    val primary = NexioTheme.colorScheme.primary

    val annotated = remember(text, onSurface, summaryColor) {
        val colonIdx = text.indexOf('：').takeIf { it in 2..28 }
            ?: text.indexOf(": ").takeIf { it in 2..28 }
        buildAnnotatedString {
            if (colonIdx != null) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = onSurface)) {
                    append(text.substring(0, colonIdx + 1))
                }
                withStyle(SpanStyle(color = summaryColor)) {
                    append(text.substring(colonIdx + 1))
                }
            } else {
                withStyle(SpanStyle(color = summaryColor)) {
                    append(text)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indented) 14.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(if (indented) 4.dp else 5.dp)
                .clip(ContinuousCapsule)
                .background(if (indented) summaryColor.copy(alpha = 0.55f) else primary.copy(alpha = 0.85f)),
        )
        NexioText(
            text = annotated,
            style = NexioTheme.textStyles.body2,
            lineHeight = 20.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun DockSecondaryActionRow(
    actions: List<Pair<String, () -> Unit>>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, (label, onClick) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(width = 1.dp, height = 10.dp)
                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.25f)),
                )
            }
            DockTextAction(
                text = label,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun DockTextAction(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(8.dp))
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

@Composable
internal fun UpdateMetaBadge(
    text: String,
    highlight: Boolean = false,
) {
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(8.dp))
            .background(
                if (highlight) NexioTheme.colorScheme.primary.copy(alpha = 0.12f)
                else NexioTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

internal data class ParsedChangelog(
    val releaseDate: String?,
    val blocks: List<ChangelogBlock>,
)

internal sealed class ChangelogBlock {
    data class Section(val title: String) : ChangelogBlock()
    data class Bullet(val text: String, val indented: Boolean) : ChangelogBlock()
    data class Paragraph(val text: String) : ChangelogBlock()
}

private val RELEASE_DATE_REGEX = Regex("""(\d{4}-\d{2}-\d{2})""")
private val SECTION_EMOJI_PREFIXES = listOf("✨", "🐛", "🎨", "🔧", "📌", "⚡", "🚀", "🔒", "📝", "🎉")

internal fun parseChangelogBlocks(raw: String, versionName: String): ParsedChangelog {
    val lines = raw.lineSequence().toList()
    var releaseDate: String? = null
    val blocks = mutableListOf<ChangelogBlock>()
    val cleanVersion = versionName.removePrefix("v").removePrefix("V")

    lines.forEachIndexed { index, originalLine ->
        val trimmed = originalLine.trim()
        if (trimmed.isEmpty()) return@forEachIndexed

        if (index == 0 && (trimmed.contains(cleanVersion, ignoreCase = true) || trimmed.startsWith("v", ignoreCase = true))) {
            releaseDate = RELEASE_DATE_REGEX.find(trimmed)?.groupValues?.get(1)
            if (releaseDate != null || trimmed.length <= 32) {
                return@forEachIndexed
            }
        }

        val leadingSpaces = originalLine.takeWhile { it == ' ' || it == '\t' }.length
        when {
            trimmed.startsWith("• ") -> {
                blocks += ChangelogBlock.Bullet(
                    text = trimmed.removePrefix("• ").trim(),
                    indented = leadingSpaces >= 2,
                )
            }
            SECTION_EMOJI_PREFIXES.any { trimmed.startsWith(it) } ||
                (trimmed.length <= 20 && !trimmed.endsWith("。") && !trimmed.contains("：") && !trimmed.contains(":")) -> {
                blocks += ChangelogBlock.Section(trimmed)
            }
            else -> {
                blocks += ChangelogBlock.Paragraph(trimmed)
            }
        }
    }

    return ParsedChangelog(releaseDate = releaseDate, blocks = blocks)
}

internal fun formatApkSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.0f KB", kb)
    }
}

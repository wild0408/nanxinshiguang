package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private data class LicenseItem(
    val id: String,
    val name: String,
    val version: String,
    val license: String,
)

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val libraries = remember(context) {
        runCatching {
            val text = context.assets.open("aboutlibraries.json").bufferedReader().use { it.readText() }
            val root = Json.parseToJsonElement(text).jsonObject
            val licenseMap = root["licenses"]?.jsonObject?.mapValues { (_, v) ->
                v.jsonObject["name"]?.jsonPrimitive?.content ?: ""
            }.orEmpty()
            root["libraries"]?.jsonArray.orEmpty().mapNotNull { elem ->
                val obj = elem.jsonObject
                val id = obj["uniqueId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.content ?: id
                val version = obj["artifactVersion"]?.jsonPrimitive?.content.orEmpty()
                val licNames = obj["licenses"]?.jsonArray.orEmpty()
                    .mapNotNull { licenseMap[it.jsonPrimitive.content] ?: it.jsonPrimitive.content }
                    .distinct()
                    .joinToString(" / ")
                LicenseItem(id = id, name = name, version = version, license = licNames)
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    DocumentPageScaffold(
        title = stringResource(R.string.item_open_source_licenses),
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "license_summary") {
                SmallTitle(text = "共 ${libraries.size} 项第三方开源组件")
            }
            items(libraries, key = { it.id }) { lib ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = lib.name,
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (lib.version.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NexioTheme.colorScheme.surfaceContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    NexioText(
                                        text = lib.version,
                                        style = NexioTheme.textStyles.footnote2,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                        if (lib.license.isNotBlank()) {
                            NexioText(
                                text = lib.license,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

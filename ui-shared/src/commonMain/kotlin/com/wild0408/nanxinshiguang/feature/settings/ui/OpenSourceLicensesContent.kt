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
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_open_source_licenses
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_LICENSES_FOOTNOTE =
    "以上为跨平台共享代码使用的第三方开源组件；Android 端还包括 AndroidX、CameraX、支付宝 SDK 等宿主专属依赖，请在 Android 端「查看开源许可证」中查看完整清单。"

/**
 * 单条第三方开源许可信息，对应 Android 端 `aboutlibraries.json` 中 `libraries` 条目的精简字段。
 */
@Immutable
data class OpenSourceLicenseItem(
    val id: String,
    val name: String,
    val version: String = "",
    val license: String = "",
)

/**
 * 跨平台可用的精炼开源许可目录（不依赖 Android assets / 资源系统，iOS / Desktop / Android 共享）。
 *
 * 版本号与 `gradle/libs.versions.toml` 中跨平台共享依赖保持一致；若后续升级共享依赖，
 * 请同步更新此目录（Android 端仍使用 `aboutlibraries.json` 完整清单，两边互不影响）。
 */
object SharedOpenSourceLicenses {
    val defaultLibraries: List<OpenSourceLicenseItem> = listOf(
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlin:kotlin-stdlib",
            name = "Kotlin Stdlib",
            version = "2.5.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlinx:kotlinx-coroutines-core",
            name = "kotlinx-coroutines-core",
            version = "1.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlinx:kotlinx-serialization-core",
            name = "kotlinx-serialization-core",
            version = "1.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlinx:kotlinx-serialization-json",
            name = "kotlinx-serialization-json",
            version = "1.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlinx:kotlinx-serialization-cbor",
            name = "kotlinx-serialization-cbor",
            version = "1.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.kotlinx:kotlinx-datetime",
            name = "kotlinx-datetime",
            version = "0.8.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "com.squareup.okio:okio",
            name = "Okio",
            version = "3.18.1",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "io.ktor:ktor-client-core",
            name = "Ktor Client Core",
            version = "3.5.2",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "io.ktor:ktor-client-content-negotiation",
            name = "Ktor Client Content Negotiation",
            version = "3.5.2",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "io.ktor:ktor-serialization-kotlinx-json",
            name = "Ktor Serialization Kotlinx JSON",
            version = "3.5.2",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "io.ktor:ktor-client-cio",
            name = "Ktor Client CIO（JVM / Desktop）",
            version = "3.5.2",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "io.ktor:ktor-client-darwin",
            name = "Ktor Client Darwin（iOS）",
            version = "3.5.2",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.compose.runtime:runtime",
            name = "Compose Multiplatform Runtime",
            version = "1.13.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.compose.foundation:foundation",
            name = "Compose Multiplatform Foundation",
            version = "1.13.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.compose.ui:ui",
            name = "Compose Multiplatform UI",
            version = "1.13.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.compose.animation:animation",
            name = "Compose Multiplatform Animation",
            version = "1.13.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.compose.components:components-resources",
            name = "Compose Multiplatform Components Resources",
            version = "1.13.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose",
            name = "JetBrains Lifecycle Runtime Compose",
            version = "2.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel",
            name = "JetBrains Lifecycle ViewModel",
            version = "2.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose",
            name = "JetBrains Lifecycle ViewModel Compose",
            version = "2.11.0",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "com.github.HaoZai000.NexioUI:nexioui",
            name = "NexioUI",
            version = "0.1.14",
            license = "Apache-2.0",
        ),
        OpenSourceLicenseItem(
            id = "com.github.HaoZai000.SoftGlass:softglass",
            name = "SoftGlass",
            version = "0.1.12",
            license = "Apache-2.0",
        ),
    ).sortedBy { it.name.lowercase() }
}

/**
 * 共享开源许可页（对齐 Android `OpenSourceLicensesScreen`）：
 * 默认展示 [SharedOpenSourceLicenses.defaultLibraries]，也支持宿主通过 [libraries] 注入自定义清单。
 */
@Composable
fun OpenSourceLicensesContent(
    onBack: () -> Unit,
    libraries: List<OpenSourceLicenseItem> = SharedOpenSourceLicenses.defaultLibraries,
    title: String? = null,
    summary: String? = null,
    footerNote: String = DEFAULT_LICENSES_FOOTNOTE,
) {
    val resolvedTitle = title ?: stringResource(Res.string.item_open_source_licenses)
    val resolvedSummary = summary ?: "共 ${libraries.size} 项第三方开源组件"

    DocumentPageScaffold(
        title = resolvedTitle,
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
                SmallTitle(text = resolvedSummary)
            }
            if (libraries.isEmpty()) {
                item(key = "license_empty") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        NexioText(
                            text = "暂无开源许可信息",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            } else {
                items(libraries, key = { it.id }) { lib ->
                    OpenSourceLicenseCard(lib)
                }
            }
            if (footerNote.isNotBlank()) {
                item(key = "license_footer") {
                    NexioText(
                        text = footerNote,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenSourceLicenseCard(lib: OpenSourceLicenseItem) {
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

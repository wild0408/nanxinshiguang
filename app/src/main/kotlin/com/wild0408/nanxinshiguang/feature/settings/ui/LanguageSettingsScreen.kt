package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.checkboxpreference.CheckboxPreference
import com.haooz.nexioui.overscroll.overScrollVertical
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold

private data class LanguageOption(val tag: String, val label: String)

@Composable
fun LanguageSettingsScreen(
    onBack: () -> Unit,
) {
    val options = remember {
        listOf(
            LanguageOption("", "跟随系统 / Follow System"),
            LanguageOption("zh-CN", "简体中文"),
            LanguageOption("zh-TW", "繁體中文"),
            LanguageOption("en", "English"),
        )
    }
    var selectedTag by remember {
        mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    DocumentPageScaffold(
        title = stringResource(R.string.item_language_settings),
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "language_list") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    options.forEach { opt ->
                        val isSelected = if (opt.tag.isEmpty()) {
                            selectedTag.isBlank()
                        } else {
                            selectedTag.equals(opt.tag, ignoreCase = true)
                        }
                        CheckboxPreference(
                            checked = isSelected,
                            onCheckedChange = {
                                selectedTag = opt.tag
                                val locales = if (opt.tag.isEmpty()) {
                                    LocaleListCompat.getEmptyLocaleList()
                                } else {
                                    LocaleListCompat.forLanguageTags(opt.tag)
                                }
                                AppCompatDelegate.setApplicationLocales(locales)
                            },
                            title = opt.label,
                        )
                    }
                }
            }
        }
    }
}

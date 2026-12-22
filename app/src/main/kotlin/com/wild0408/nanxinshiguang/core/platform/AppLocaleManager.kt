package com.wild0408.nanxinshiguang.core.platform

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.io.File
import java.util.Locale

/**
 * 纯 Android 原生应用内语言切换器，替代 `androidx.appcompat.app.AppCompatDelegate`。
 * - Android 13+ (API 33+)：直接调用系统 `LocaleManager`（与系统「应用语言」双向同步）。
 * - Android 8–12 (API 26–32)：本地单行文本持久化并通过 `attachBaseContext` 应用配置。
 */
object AppLocaleManager {

    private const val LEGACY_LOCALE_FILE = "app_locale_tag.txt"

    fun getLanguageTag(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            val locales = lm?.applicationLocales
            return if (locales == null || locales.isEmpty) "" else locales.toLanguageTags()
        }
        return readLegacyTag(context)
    }

    fun setLanguageTag(context: Context, tag: String) {
        val normalized = tag.trim()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java) ?: return
            lm.applicationLocales = if (normalized.isEmpty()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(normalized)
            }
            return
        }
        writeLegacyTag(context, normalized)
        (context as? Activity)?.recreate()
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = readLegacyTag(base)
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        if (locale.language.isNullOrEmpty()) return base
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    private fun readLegacyTag(context: Context): String = runCatching {
        val file = File(context.filesDir, LEGACY_LOCALE_FILE)
        if (file.exists()) file.readText(Charsets.UTF_8).trim() else ""
    }.getOrDefault("")

    private fun writeLegacyTag(context: Context, tag: String) {
        runCatching {
            val file = File(context.filesDir, LEGACY_LOCALE_FILE)
            if (tag.isEmpty()) {
                if (file.exists()) file.delete()
            } else {
                file.writeText(tag, Charsets.UTF_8)
            }
        }
    }
}

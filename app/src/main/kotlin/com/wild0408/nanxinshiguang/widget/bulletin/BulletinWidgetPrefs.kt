package com.wild0408.nanxinshiguang.widget.bulletin

import android.content.Context

enum class BulletinWidgetMode(val raw: String) {
    AUTO("auto"),
    ALL("all"),
    SUBSCRIBED("subscribed");

    companion object {
        fun fromRaw(raw: String?): BulletinWidgetMode =
            entries.firstOrNull { it.raw == raw } ?: AUTO
    }
}

/**
 * 轻量本地存储：按 appWidgetId 记住每个公告小组件的「全部 / 已订阅」模式，以及全局上次拉取时间戳。
 */
object BulletinWidgetPrefs {

    private const val PREFS_NAME = "nanxinshiguang_bulletin_widget_prefs"
    private const val KEY_MODE_PREFIX = "mode_"
    private const val KEY_LAST_FETCH_MS = "last_fetch_ms"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getRawMode(context: Context, appWidgetId: Int): BulletinWidgetMode =
        BulletinWidgetMode.fromRaw(prefs(context).getString("$KEY_MODE_PREFIX$appWidgetId", null))

    /**
     * 解析实际生效模式（返回 ALL 或 SUBSCRIBED）：
     * - AUTO 时：若用户已配置订阅规则默认展示 SUBSCRIBED，否则展示 ALL。
     */
    @Synchronized
    fun resolveEffectiveMode(
        context: Context,
        appWidgetId: Int,
        hasSubscriptionRules: Boolean,
    ): BulletinWidgetMode = when (getRawMode(context, appWidgetId)) {
        BulletinWidgetMode.ALL -> BulletinWidgetMode.ALL
        BulletinWidgetMode.SUBSCRIBED -> BulletinWidgetMode.SUBSCRIBED
        BulletinWidgetMode.AUTO -> {
            if (hasSubscriptionRules) BulletinWidgetMode.SUBSCRIBED else BulletinWidgetMode.ALL
        }
    }

    @Synchronized
    fun setMode(
        context: Context,
        appWidgetId: Int,
        mode: BulletinWidgetMode,
    ): BulletinWidgetMode {
        val normalized = if (mode == BulletinWidgetMode.SUBSCRIBED) {
            BulletinWidgetMode.SUBSCRIBED
        } else {
            BulletinWidgetMode.ALL
        }
        prefs(context).edit().putString("$KEY_MODE_PREFIX$appWidgetId", normalized.raw).commit()
        return normalized
    }

    @Synchronized
    fun toggleMode(
        context: Context,
        appWidgetId: Int,
        hasSubscriptionRules: Boolean,
    ): BulletinWidgetMode {
        val current = resolveEffectiveMode(context, appWidgetId, hasSubscriptionRules)
        val next = if (current == BulletinWidgetMode.SUBSCRIBED) {
            BulletinWidgetMode.ALL
        } else {
            BulletinWidgetMode.SUBSCRIBED
        }
        return setMode(context, appWidgetId, next)
    }

    @Synchronized
    fun removeWidget(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("$KEY_MODE_PREFIX$appWidgetId").apply()
    }

    @Synchronized
    fun getLastFetchMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_FETCH_MS, 0L)

    @Synchronized
    fun setLastFetchMs(context: Context, timestampMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_FETCH_MS, timestampMs).apply()
    }
}

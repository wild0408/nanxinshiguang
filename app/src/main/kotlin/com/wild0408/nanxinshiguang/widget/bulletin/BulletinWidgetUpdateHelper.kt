package com.wild0408.nanxinshiguang.widget.bulletin

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import android.widget.Toast
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinCategory
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.data.bulletin.BulletinRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object BulletinWidgetDeps : KoinComponent {
    val repository: BulletinRepository by inject()
}

object BulletinWidgetUpdateHelper {

    private const val TAG = "BulletinWidgetUpdate"
    const val MAX_WIDGET_ITEMS = 20
    private const val BACKGROUND_FETCH_INTERVAL_MS = 60L * 60L * 1000L

    fun loadCachedItemsForMode(
        repository: BulletinRepository,
        effectiveMode: BulletinWidgetMode,
    ): List<BulletinItem> = when (effectiveMode) {
        BulletinWidgetMode.SUBSCRIBED -> repository.getCachedSubscribedItems().take(MAX_WIDGET_ITEMS)
        else -> repository.getCachedPage(BulletinCategory.ALL.id)?.items?.take(MAX_WIDGET_ITEMS).orEmpty()
    }

    /**
     * 更新全部（或指定）信息公告小组件。
     * @param allowBackgroundFetch 为 true 时，若已联网且缓存为空或距上次拉取 >= 60 分钟，会顺带静默拉取一次最新公告。
     */
    suspend fun updateWidgets(
        context: Context,
        allowBackgroundFetch: Boolean = false,
        explicitIds: IntArray? = null,
    ) {
        try {
            val appContext = context.applicationContext
            val appWidgetManager = AppWidgetManager.getInstance(appContext)
            val componentName = ComponentName(appContext, BulletinWidgetProvider::class.java)
            val ids = explicitIds?.takeIf { it.isNotEmpty() }
                ?: appWidgetManager.getAppWidgetIds(componentName)
            if (ids.isEmpty()) return

            val repository = BulletinWidgetDeps.repository

            if (allowBackgroundFetch && isNetworkAvailable(appContext)) {
                val now = System.currentTimeMillis()
                val lastFetch = BulletinWidgetPrefs.getLastFetchMs(appContext)
                val hasRules = repository.subscription.value.hasRules
                val needsInitialCache = ids.any { id ->
                    val mode = BulletinWidgetPrefs.resolveEffectiveMode(appContext, id, hasRules)
                    val cached = loadCachedItemsForMode(repository, mode)
                    cached.isEmpty() && (mode == BulletinWidgetMode.ALL || hasRules)
                }
                if (needsInitialCache || now - lastFetch >= BACKGROUND_FETCH_INTERVAL_MS) {
                    quietlyFetchForActiveModes(appContext, repository, ids)
                }
            }

            renderInstances(appContext, appWidgetManager, repository, ids)
        } catch (e: Exception) {
            Log.e(TAG, "更新信息公告小组件异常", e)
        }
    }

    /**
     * 用户点击右上角刷新按钮：强制联网拉取最新公告并给出轻提示，失败时保留本地缓存。
     */
    suspend fun forceRefresh(context: Context) {
        val appContext = context.applicationContext
        val repository = BulletinWidgetDeps.repository
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val ids = appWidgetManager.getAppWidgetIds(ComponentName(appContext, BulletinWidgetProvider::class.java))

        try {
            val hasRules = repository.subscription.value.hasRules
            val activeModes = ids.mapTo(mutableSetOf()) { id ->
                BulletinWidgetPrefs.resolveEffectiveMode(appContext, id, hasRules)
            }.ifEmpty { mutableSetOf(BulletinWidgetMode.ALL) }

            var fetchedCount = 0
            var anySuccess = false

            if (BulletinWidgetMode.SUBSCRIBED in activeModes && hasRules) {
                val report = repository.fetchSubscribedFeedWithReport()
                if (report.fetchedCategoryIds.isNotEmpty()) {
                    anySuccess = true
                    fetchedCount = report.items.size
                }
            }
            if (BulletinWidgetMode.ALL in activeModes || !anySuccess) {
                val page = repository.fetchCategoryPage(BulletinCategory.ALL, null)
                if (page.items.isNotEmpty()) {
                    anySuccess = true
                    if (fetchedCount == 0) fetchedCount = page.items.size
                }
            }

            if (anySuccess) {
                BulletinWidgetPrefs.setLastFetchMs(appContext, System.currentTimeMillis())
                showToast(appContext, "公告已更新（最新 $fetchedCount 条）")
            } else {
                showToast(appContext, "暂未获取到新公告，已保留本地缓存")
            }
        } catch (e: Exception) {
            Log.e(TAG, "手动刷新信息公告失败", e)
            showToast(appContext, "刷新失败：${e.message ?: "请检查网络"}")
        } finally {
            if (ids.isNotEmpty()) {
                renderInstances(appContext, appWidgetManager, repository, ids)
            }
        }
    }

    /**
     * 桌面点击模式胶囊：原地切换该实例的「已订阅 ↔ 全部」，若目标模式尚无缓存则自动联网补拉一次。
     */
    suspend fun toggleModeAndRefresh(context: Context, appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val appContext = context.applicationContext
        val repository = BulletinWidgetDeps.repository
        val hasRules = repository.subscription.value.hasRules
        val nextMode = BulletinWidgetPrefs.toggleMode(appContext, appWidgetId, hasRules)

        // 先立即用本地缓存重绘，保证交互零卡顿
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val ids = intArrayOf(appWidgetId)
        renderInstances(appContext, appWidgetManager, repository, ids)

        // 若目标模式尚无缓存且联网，补拉一次
        val cached = loadCachedItemsForMode(repository, nextMode)
        if (cached.isEmpty() && isNetworkAvailable(appContext)) {
            if (nextMode == BulletinWidgetMode.ALL) {
                runCatching {
                    val page = repository.fetchCategoryPage(BulletinCategory.ALL, null)
                    if (page.items.isNotEmpty()) {
                        BulletinWidgetPrefs.setLastFetchMs(appContext, System.currentTimeMillis())
                    }
                }
            } else if (hasRules) {
                runCatching {
                    val report = repository.fetchSubscribedFeedWithReport()
                    if (report.fetchedCategoryIds.isNotEmpty()) {
                        BulletinWidgetPrefs.setLastFetchMs(appContext, System.currentTimeMillis())
                    }
                }
            }
            renderInstances(appContext, appWidgetManager, repository, ids)
        }
    }

    private suspend fun quietlyFetchForActiveModes(
        context: Context,
        repository: BulletinRepository,
        ids: IntArray,
    ) {
        val hasRules = repository.subscription.value.hasRules
        val modes = ids.mapTo(mutableSetOf()) { id ->
            BulletinWidgetPrefs.resolveEffectiveMode(context, id, hasRules)
        }
        var anySuccess = false

        if (BulletinWidgetMode.ALL in modes) {
            runCatching {
                val page = repository.fetchCategoryPage(BulletinCategory.ALL, null)
                if (page.items.isNotEmpty()) anySuccess = true
            }
        }
        if (BulletinWidgetMode.SUBSCRIBED in modes && hasRules) {
            runCatching {
                val report = repository.fetchSubscribedFeedWithReport()
                if (report.fetchedCategoryIds.isNotEmpty()) anySuccess = true
            }
        }
        if (anySuccess) {
            BulletinWidgetPrefs.setLastFetchMs(context, System.currentTimeMillis())
        }
    }

    private fun renderInstances(
        context: Context,
        appWidgetManager: AppWidgetManager,
        repository: BulletinRepository,
        ids: IntArray,
    ) {
        val readIds = repository.readIds.value
        val hasRules = repository.subscription.value.hasRules
        val lastFetchMs = BulletinWidgetPrefs.getLastFetchMs(context)

        ids.forEach { widgetId ->
            val effectiveMode = BulletinWidgetPrefs.resolveEffectiveMode(context, widgetId, hasRules)
            val items = loadCachedItemsForMode(repository, effectiveMode)
            val rv = BulletinWidgetRenderer.render(
                context = context,
                appWidgetId = widgetId,
                effectiveMode = effectiveMode,
                items = items,
                readIds = readIds,
                hasSubscriptionRules = hasRules,
                lastFetchMs = lastFetchMs,
            )
            appWidgetManager.updateAppWidget(widgetId, rv)
        }
        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(ids, R.id.lv_bulletins)
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun showToast(context: Context, text: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
        }
    }
}

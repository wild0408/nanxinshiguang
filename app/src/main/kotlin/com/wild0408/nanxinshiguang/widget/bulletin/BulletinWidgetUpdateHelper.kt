package com.wild0408.nanxinshiguang.widget.bulletin

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import android.widget.Toast
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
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
            AppLog.e(TAG, "更新信息公告小组件异常", e)
        }
    }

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
            AppLog.e(TAG, "手动刷新信息公告失败", e)
            showToast(appContext, "刷新失败：${e.message ?: "请检查网络"}")
        } finally {
            if (ids.isNotEmpty()) {
                renderInstances(appContext, appWidgetManager, repository, ids)
            }
        }
    }

    /**
     * 桌面点击模式胶囊：切换到显式目标模式（若未指定则取反），先立即用本地缓存原子重绘，无缓存时再联网补拉。
     */
    suspend fun switchModeAndRefresh(
        context: Context,
        appWidgetId: Int,
        explicitTargetMode: BulletinWidgetMode? = null,
    ) {
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val targetIds = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            intArrayOf(appWidgetId)
        } else {
            appWidgetManager.getAppWidgetIds(ComponentName(appContext, BulletinWidgetProvider::class.java))
        }
        if (targetIds.isEmpty()) return

        val repository = BulletinWidgetDeps.repository
        val hasRules = repository.subscription.value.hasRules

        var finalMode = BulletinWidgetMode.ALL
        targetIds.forEach { id ->
            finalMode = if (explicitTargetMode != null && explicitTargetMode != BulletinWidgetMode.AUTO) {
                BulletinWidgetPrefs.setMode(appContext, id, explicitTargetMode)
            } else {
                BulletinWidgetPrefs.toggleMode(appContext, id, hasRules)
            }
        }
        AppLog.d(TAG, "切换公告小组件模式: ids=${targetIds.joinToString()}, target=${finalMode.raw}")

        // 立即用本地缓存原子重绘（API 31+ 同步携带列表数据，零滞后）
        renderInstances(appContext, appWidgetManager, repository, targetIds)

        // 若目标模式尚无缓存且联网，补拉一次
        val cached = loadCachedItemsForMode(repository, finalMode)
        if (cached.isEmpty() && isNetworkAvailable(appContext)) {
            if (finalMode == BulletinWidgetMode.ALL) {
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
            renderInstances(appContext, appWidgetManager, repository, targetIds)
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
            AppLog.d(TAG, "渲染公告小组件 id=$widgetId mode=${effectiveMode.raw} count=${items.size}")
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            appWidgetManager.notifyAppWidgetViewDataChanged(ids, R.id.lv_bulletins)
        }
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

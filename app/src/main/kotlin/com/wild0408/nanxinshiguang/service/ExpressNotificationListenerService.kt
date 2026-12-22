package com.wild0408.nanxinshiguang.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * 免短信权限的本地通知栏监听服务：
 * 仅在本地解析菜鸟、微信服务通知、淘宝/拼多多/京东或快递驿站推送中的取件码与驿站地点，
 * 不上传任何通知内容，可绕过国产 ROM 限制「读取通知类短信」的问题。
 */
class ExpressNotificationListenerService : NotificationListenerService(), KoinComponent {

    private val expressRepository: ExpressRepository by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName) return
        if (posted.isOngoing) return

        val extras = posted.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()

        val body = listOf(bigText, text, subText)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" ")
        if (body.isBlank() && title.isBlank()) return

        // 快速预检：不包含任何取件/驿站/快递特征词时直接跳过，避免无谓开销
        val quickSample = "$title $body"
        if (!QUICK_KEYWORD_REGEX.containsMatchIn(quickSample)) return

        val postTime = posted.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        serviceScope.launch {
            runCatching {
                val added = expressRepository.importFromNotification(
                    title = title,
                    body = body,
                    packageName = pkg,
                    receivedAtMillis = postTime,
                )
                if (added > 0) {
                    AppLog.d(TAG, "从通知栏自动解析新增 $added 条取件码 (pkg=$pkg)")
                    onExpressDataChangedCallback?.invoke(applicationContext)
                }
            }.onFailure { err ->
                AppLog.w(TAG, "解析通知栏取件码异常: ${err.message}")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "ExpressNotifListener"
        private val QUICK_KEYWORD_REGEX = Regex("""取件|取货|提货|快递|驿站|丰巢|菜鸟|包裹|快递柜|速递易|妈妈驿站|兔喜|驿小哥""")

        @Volatile
        internal var onExpressDataChangedCallback: ((Context) -> Unit)? = null

        fun isEnabled(context: Context): Boolean {
            val enabled = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners",
                )
            }.getOrNull().orEmpty()
            if (enabled.isBlank()) return false
            val target = ComponentName(context, ExpressNotificationListenerService::class.java)
            val flat = target.flattenToString()
            val shortFlat = target.flattenToShortString()
            return enabled.split(':').any { token ->
                val trimmed = token.trim()
                trimmed.equals(flat, ignoreCase = true) ||
                    trimmed.equals(shortFlat, ignoreCase = true) ||
                    trimmed.endsWith("/${ExpressNotificationListenerService::class.java.name}", ignoreCase = true)
            }
        }

        fun openSettings(context: Context): Boolean {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}

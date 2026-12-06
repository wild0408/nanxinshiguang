package com.wild0408.nanxinshiguang.core.platform.oem

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.wild0408.nanxinshiguang.MainActivity

/**
 * 国产 ROM 桌面图标未读角标（Launcher Badge）统一适配器。
 *
 * - 小米 HyperOS / MIUI：通过反射注入 `Notification.extraNotification.setMessageCount(count)`，
 *   由系统通知中心联动桌面角标。
 * - 华为 HarmonyOS / EMUI & 荣耀 MagicOS：通过官方 `change_badge` ContentProvider 同步角标数字。
 * - vivo / iQOO OriginOS：通过 `launcher.action.CHANGE_APPLICATION_NOTIFICATION_NUM` 广播同步角标。
 * - OPPO / 一加 ColorOS：优先依赖标准通知 `setNumber(count)`，同时兼容 `com.oppo.unsettledevent` 广播。
 * - 其余系统依赖 Android 8+ 原生 `NotificationCompat.Builder.setNumber(count)`。
 */
object OemLauncherBadgeManager {

    private const val MAX_BADGE_COUNT = 99

    /**
     * 在通知发送前按需附加厂商角标元数据（小米 HyperOS / MIUI 专用）。
     */
    fun applyToNotification(notification: Notification, count: Int) {
        val rom = RomDetector.current().type
        if (rom != RomType.HYPER_OS && rom != RomType.MIUI) return
        val clamped = count.coerceIn(0, MAX_BADGE_COUNT)
        runCatching {
            val extraNotificationField = notification.javaClass.getDeclaredField("extraNotification")
            val extraNotification = extraNotificationField.get(notification) ?: return
            val setMessageCount = extraNotification.javaClass.getDeclaredMethod(
                "setMessageCount",
                Int::class.javaPrimitiveType,
            )
            setMessageCount.invoke(extraNotification, clamped)
        }
    }

    /**
     * 主动更新桌面图标未读角标数字（适用于华为/荣耀/vivo/OPPO 以及清空角标场景）。
     */
    fun updateBadgeCount(context: Context, count: Int) {
        val rom = RomDetector.current().type
        val clamped = count.coerceIn(0, MAX_BADGE_COUNT)
        when (rom) {
            RomType.HARMONY_OS, RomType.EMUI -> updateHuaweiBadge(
                context = context,
                authorityUri = "content://com.huawei.android.launcher.settings/badge/",
                count = clamped,
            )

            RomType.MAGIC_OS -> {
                val ok = updateHuaweiBadge(
                    context = context,
                    authorityUri = "content://com.hihonor.android.launcher.settings/badge/",
                    count = clamped,
                )
                if (!ok) {
                    updateHuaweiBadge(
                        context = context,
                        authorityUri = "content://com.huawei.android.launcher.settings/badge/",
                        count = clamped,
                    )
                }
            }

            RomType.ORIGIN_OS -> updateVivoBadge(context, clamped)
            RomType.COLOR_OS -> updateOppoBadge(context, clamped)
            else -> Unit
        }
    }

    /**
     * 用户进入公告页查看后清空桌面角标。
     */
    fun clearBadge(context: Context) {
        updateBadgeCount(context, 0)
    }

    private fun updateHuaweiBadge(
        context: Context,
        authorityUri: String,
        count: Int,
    ): Boolean = runCatching {
        val bundle = Bundle().apply {
            putString("package", context.packageName)
            putString("class", MainActivity::class.java.name)
            putInt("badgenumber", count)
        }
        context.contentResolver.call(
            Uri.parse(authorityUri),
            "change_badge",
            null,
            bundle,
        )
        true
    }.getOrDefault(false)

    private fun updateVivoBadge(context: Context, count: Int) {
        runCatching {
            val intent = Intent("launcher.action.CHANGE_APPLICATION_NOTIFICATION_NUM").apply {
                putExtra("packageName", context.packageName)
                putExtra("className", MainActivity::class.java.name)
                putExtra("notificationNum", count)
            }
            context.sendBroadcast(intent)
        }
    }

    private fun updateOppoBadge(context: Context, count: Int) {
        runCatching {
            val extras = Bundle().apply {
                putInt("app_badge_count", count)
            }
            context.contentResolver.call(
                Uri.parse("content://com.android.badge/badge"),
                "setAppBadgeCount",
                null,
                extras,
            )
        }
    }
}

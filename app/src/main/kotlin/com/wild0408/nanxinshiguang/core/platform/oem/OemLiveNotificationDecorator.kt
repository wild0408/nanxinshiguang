package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.wild0408.nanxinshiguang.service.notification.CoursePhase
import com.wild0408.nanxinshiguang.service.notification.CourseReminderPayload
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 国产 ROM 实况/焦点通知装饰器（可插拔扩展层）。
 *
 * 策略分层：
 * - **Android 16+（SDK >= 36）**：走原生 AOSP `Promoted Ongoing + ProgressStyle`
 *   （HyperOS 3/4 超级岛、ColorOS 16 流体云、OriginOS 6 原子岛均原生对接），本装饰器不覆盖原生协议。
 * - **Android 14/15（SDK 34..35）存量国产机型**：
 *   - 检测到小米 HyperOS 1/2 且系统已对本应用开放焦点通知权限（`canShowFocus`）时，
 *     按 HyperOS 焦点通知 `miui.focus.param` / `miui.focus.ticker` 协议注入卡片与状态栏胶囊载荷；
 *   - 未获取商业白名单的机型（含 ColorOS 14/15、OriginOS 4/5）自动静默跳过专属 extras，
 *     平滑回退为高优先级常驻通知 + 锁屏公开显示，不产生任何异常或崩溃。
 */
object OemLiveNotificationDecorator {

    /**
     * 检查小米 HyperOS 焦点通知能力是否对本应用开放。
     */
    fun canShowHyperOsFocus(context: Context): Boolean {
        val rom = RomDetector.current()
        if (rom.type != RomType.HYPER_OS && rom.type != RomType.MIUI) return false
        return runCatching {
            val uri = Uri.parse("content://miui.notification.focus")
            val extras = Bundle().apply {
                putString("package", context.packageName)
            }
            val result = context.contentResolver.call(uri, "canShowFocus", null, extras)
            result?.getBoolean("canShowFocus", false) == true
        }.getOrDefault(false)
    }

    /**
     * 为 Android 14/15 存量国产机型按需附加厂商实况通知元数据。
     */
    internal fun decorateLegacyOemLiveIfSupported(
        context: Context,
        builder: NotificationCompat.Builder,
        payload: CourseReminderPayload,
        phase: CoursePhase,
        chipText: String,
        progressPercent: Int,
        romInfo: RomInfo = RomDetector.current(),
    ) {
        if (Build.VERSION.SDK_INT >= 36 || payload.isCompatMode) return

        when (romInfo.type) {
            RomType.HYPER_OS -> {
                if (!canShowHyperOsFocus(context)) return
                val focusExtras = buildHyperOsFocusExtras(
                    courseName = payload.courseName,
                    position = payload.position,
                    timeRange = "${payload.startTime}-${payload.endTime}",
                    chipText = chipText,
                    inClass = phase == CoursePhase.IN_CLASS,
                    progressPercent = progressPercent,
                )
                builder.addExtras(focusExtras)
            }

            // ColorOS 14/15 流体云与 OriginOS 4/5 原子岛需商店商业白名单；
            // 保持高优先级锁屏公开卡片，待后续拿到白名单后可在此直接扩展 extras 注入。
            else -> Unit
        }
    }

    /**
     * 构建 HyperOS 焦点通知参数 JSON（纯函数，便于单元测试校验 JSON 结构）。
     */
    internal fun buildHyperOsFocusParamJson(
        courseName: String,
        position: String,
        timeRange: String,
        chipText: String,
        inClass: Boolean,
        progressPercent: Int,
    ): String {
        val statusLabel = if (inClass) "上课中" else "即将上课"
        val json = buildJsonObject {
            put("param_v2", buildJsonObject {
                put("business", "course_schedule")
                put("ticker", chipText)
                put("enableFloat", true)
                put("aodTitle", courseName)
                put("baseInfo", buildJsonObject {
                    put("type", 1)
                    put("title", courseName)
                    put("content", position.ifBlank { timeRange })
                    put("subTitle", statusLabel)
                    put("subContent", timeRange)
                })
                if (inClass) {
                    put("progressInfo", buildJsonObject {
                        put("progress", progressPercent.coerceIn(0, 100))
                        put("colorProgress", "#3482FF")
                    })
                }
            })
        }
        return json.toString()
    }

    private fun buildHyperOsFocusExtras(
        courseName: String,
        position: String,
        timeRange: String,
        chipText: String,
        inClass: Boolean,
        progressPercent: Int,
    ): Bundle = Bundle().apply {
        putString("miui.focus.ticker", chipText)
        putString(
            "miui.focus.param",
            buildHyperOsFocusParamJson(
                courseName = courseName,
                position = position,
                timeRange = timeRange,
                chipText = chipText,
                inClass = inClass,
                progressPercent = progressPercent,
            ),
        )
    }
}

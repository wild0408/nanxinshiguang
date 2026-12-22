package com.wild0408.nanxinshiguang.feature.express.data

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.annotation.StringRes
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomInfo
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import org.koin.core.annotation.Single

/**
 * 厂商独立「通知类短信 / 端口短信」读取状态。
 */
enum class OemNotificationSmsStatus {
    /** 明确检测到系统拦截了通知类短信（如小米 HyperOS / MIUI 的 MIUIOP 10018） */
    BLOCKED,

    /** 明确检测到系统已放行通知类短信 */
    ALLOWED,

    /** 系统未暴露可查询的独立开关，需要结合扫描结果与 ROM 类型按需提示 */
    UNKNOWN,

    /** 鸿蒙 5+ 兼容容器环境，宿主系统短信数据库通常不可直接读取 */
    UNSUPPORTED_CONTAINER,
}

data class ExpressOemSmsHint(
    val status: OemNotificationSmsStatus,
    val romType: RomType,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val actionLabelRes: Int,
    val opensOemPermissionSettings: Boolean,
    val isWarning: Boolean,
)

interface ExpressOemSmsInspector {
    fun currentRomInfo(): RomInfo
    fun checkNotificationSmsStatus(): OemNotificationSmsStatus
}

private const val MIUI_OP_READ_NOTIFICATION_SMS = 10018
private const val LOW_SCAN_COUNT_THRESHOLD = 5

@Single(binds = [ExpressOemSmsInspector::class])
class AndroidExpressOemSmsInspector(
    private val context: Context,
) : ExpressOemSmsInspector {

    override fun currentRomInfo(): RomInfo = RomDetector.current()

    override fun checkNotificationSmsStatus(): OemNotificationSmsStatus {
        val rom = currentRomInfo()
        return when (rom.type) {
            RomType.HARMONY_CONTAINER -> OemNotificationSmsStatus.UNSUPPORTED_CONTAINER
            RomType.HYPER_OS, RomType.MIUI -> checkMiuiNotificationSmsOp(context)
            else -> OemNotificationSmsStatus.UNKNOWN
        }
    }

    private fun checkMiuiNotificationSmsOp(context: Context): OemNotificationSmsStatus {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return OemNotificationSmsStatus.UNKNOWN
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val mode = method.invoke(
                appOps,
                MIUI_OP_READ_NOTIFICATION_SMS,
                Process.myUid(),
                context.packageName,
            ) as? Int ?: return OemNotificationSmsStatus.UNKNOWN

            if (mode == AppOpsManager.MODE_ALLOWED) {
                OemNotificationSmsStatus.ALLOWED
            } else {
                OemNotificationSmsStatus.BLOCKED
            }
        }.getOrDefault(OemNotificationSmsStatus.UNKNOWN)
    }
}

/**
 * 面向小米澎湃 OS / MIUI、ColorOS、OriginOS、HarmonyOS / EMUI、MagicOS 与原生 Android 的
 * 通知类短信权限引导策略（纯逻辑，便于单元测试覆盖全厂商分支）。
 */
object ExpressOemSmsGuide {

    fun resolveHint(
        romInfo: RomInfo,
        status: OemNotificationSmsStatus,
        hasSmsPermission: Boolean,
        scannedSmsCount: Int?,
        dismissed: Boolean,
    ): ExpressOemSmsHint? {
        if (dismissed) return null

        // 1. 鸿蒙兼容容器（无论是否授予容器内 SMS 权限，宿主短信均通常不可读）
        if (status == OemNotificationSmsStatus.UNSUPPORTED_CONTAINER ||
            romInfo.type == RomType.HARMONY_CONTAINER
        ) {
            return ExpressOemSmsHint(
                status = OemNotificationSmsStatus.UNSUPPORTED_CONTAINER,
                romType = romInfo.type,
                titleRes = R.string.express_oem_container_title,
                bodyRes = R.string.express_oem_container_body,
                actionLabelRes = R.string.express_mode_paste_sms,
                opensOemPermissionSettings = false,
                isWarning = false,
            )
        }

        // 未授予基础 READ_SMS 权限时，由主权限引导卡负责，不叠两层卡片
        if (!hasSmsPermission) return null

        // 2. 明确放行通知类短信时无需打扰
        if (status == OemNotificationSmsStatus.ALLOWED) return null

        // 3. 明确检测到小米通知类短信被拦截：即使已读到 1~2 条普通短信也始终提示
        if (status == OemNotificationSmsStatus.BLOCKED) {
            return ExpressOemSmsHint(
                status = OemNotificationSmsStatus.BLOCKED,
                romType = romInfo.type,
                titleRes = R.string.express_oem_xiaomi_blocked_title,
                bodyRes = R.string.express_oem_xiaomi_blocked_body,
                actionLabelRes = R.string.express_oem_action_open_perm,
                opensOemPermissionSettings = true,
                isWarning = true,
            )
        }

        // 4. 无法直接查询厂商独立开关时，根据扫描到的短信数量按需提示
        val suspiciouslyFew = scannedSmsCount != null && scannedSmsCount <= LOW_SCAN_COUNT_THRESHOLD
        return when (romInfo.type) {
            RomType.HYPER_OS, RomType.MIUI -> if (suspiciouslyFew) {
                ExpressOemSmsHint(
                    status = status,
                    romType = romInfo.type,
                    titleRes = R.string.express_oem_xiaomi_blocked_title,
                    bodyRes = R.string.express_oem_xiaomi_blocked_body,
                    actionLabelRes = R.string.express_oem_action_open_perm,
                    opensOemPermissionSettings = true,
                    isWarning = true,
                )
            } else {
                null
            }

            RomType.COLOR_OS -> if (suspiciouslyFew) {
                ExpressOemSmsHint(
                    status = status,
                    romType = romInfo.type,
                    titleRes = R.string.express_oem_coloros_title,
                    bodyRes = R.string.express_oem_coloros_body,
                    actionLabelRes = R.string.express_oem_action_open_perm,
                    opensOemPermissionSettings = true,
                    isWarning = false,
                )
            } else {
                null
            }

            RomType.ORIGIN_OS -> if (suspiciouslyFew) {
                ExpressOemSmsHint(
                    status = status,
                    romType = romInfo.type,
                    titleRes = R.string.express_oem_originos_title,
                    bodyRes = R.string.express_oem_originos_body,
                    actionLabelRes = R.string.express_oem_action_open_perm,
                    opensOemPermissionSettings = true,
                    isWarning = false,
                )
            } else {
                null
            }

            RomType.HARMONY_OS, RomType.EMUI, RomType.MAGIC_OS -> if (suspiciouslyFew) {
                ExpressOemSmsHint(
                    status = status,
                    romType = romInfo.type,
                    titleRes = R.string.express_oem_huawei_honor_title,
                    bodyRes = R.string.express_oem_huawei_honor_body,
                    actionLabelRes = R.string.express_oem_action_open_perm,
                    opensOemPermissionSettings = true,
                    isWarning = false,
                )
            } else {
                null
            }

            RomType.AOSP -> if (scannedSmsCount == 0) {
                ExpressOemSmsHint(
                    status = status,
                    romType = romInfo.type,
                    titleRes = R.string.express_oem_aosp_empty_title,
                    bodyRes = R.string.express_oem_aosp_empty_body,
                    actionLabelRes = R.string.express_mode_paste_sms,
                    opensOemPermissionSettings = false,
                    isWarning = false,
                )
            } else {
                null
            }

            RomType.HARMONY_CONTAINER -> null
        }
    }
}

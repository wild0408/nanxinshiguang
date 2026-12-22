package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * 各厂商系统设置直达路由结果。
 */
enum class SettingsLaunchTarget {
    /** 已直达厂商专属设置页（如小米省电策略、ColorOS 耗电管理、vivo 后台高耗电等） */
    OEM_SPECIFIC,

    /** 已跳转至标准 Android 系统设置页 */
    STANDARD_SYSTEM,

    /** 回退至应用详情页，需要配合图文引导 */
    APP_DETAILS_FALLBACK,

    /** 全部拉起失败 */
    FAILED,
}

/**
 * 国产 ROM & 鸿蒙系统设置页统一导航器。
 *
 * 按识别出的 [RomType] 构造优先级有序的候选 Intent 链，避免跨厂商盲试导致误跳或崩溃：
 * - 小米 HyperOS / MIUI：省电策略无限制、自启动、权限编辑（含锁屏显示/后台弹出）
 * - OPPO / 一加 / 真我 ColorOS：自启动、`com.oplus.battery` 耗电管理
 * - vivo / iQOO OriginOS：自启动、后台高耗电管理、i管家权限页
 * - 华为 HarmonyOS / EMUI & 荣耀 MagicOS：应用启动管理、受保护应用页
 */
object OemSettingsNavigator {

    /**
     * 打开电池优化 / 后台无限制设置页。
     */
    fun openBatteryOptimizationSettings(
        context: Context,
        romInfo: RomInfo = RomDetector.current(),
    ): SettingsLaunchTarget {
        val pkg = context.packageName
        val appLabel = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault(pkg)

        val oemIntents = buildBatteryCandidates(romInfo.type, pkg, appLabel)
        if (tryStartFirst(context, oemIntents)) {
            return SettingsLaunchTarget.OEM_SPECIFIC
        }

        val standard = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStart(context, standard)) {
            return SettingsLaunchTarget.STANDARD_SYSTEM
        }

        return if (openAppDetailsSettings(context)) {
            SettingsLaunchTarget.APP_DETAILS_FALLBACK
        } else {
            SettingsLaunchTarget.FAILED
        }
    }

    /**
     * 打开开机自启动 / 应用启动管理页。
     */
    fun openAutoStartSettings(
        context: Context,
        romInfo: RomInfo = RomDetector.current(),
    ): SettingsLaunchTarget {
        val pkg = context.packageName
        val oemIntents = buildAutoStartCandidates(romInfo.type, pkg)
        if (tryStartFirst(context, oemIntents)) {
            return SettingsLaunchTarget.OEM_SPECIFIC
        }
        return if (openAppDetailsSettings(context)) {
            SettingsLaunchTarget.APP_DETAILS_FALLBACK
        } else {
            SettingsLaunchTarget.FAILED
        }
    }

    /**
     * 打开厂商应用权限管理页（主要用于小米锁屏显示/后台弹出、vivo 悬浮/锁屏通知等补充授权）。
     */
    fun openOemAppPermissionSettings(
        context: Context,
        romInfo: RomInfo = RomDetector.current(),
    ): SettingsLaunchTarget {
        val pkg = context.packageName
        val oemIntents = buildPermissionCandidates(romInfo.type, pkg)
        if (tryStartFirst(context, oemIntents)) {
            return SettingsLaunchTarget.OEM_SPECIFIC
        }
        return if (openAppDetailsSettings(context)) {
            SettingsLaunchTarget.APP_DETAILS_FALLBACK
        } else {
            SettingsLaunchTarget.FAILED
        }
    }

    /**
     * 打开实况/实时通知权限页（Android 16+ 优先标准 Promotion 页，国产低版本或失败回退至通知设置页）。
     */
    fun openPromotedNotificationSettings(context: Context): SettingsLaunchTarget {
        if (Build.VERSION.SDK_INT >= 36) {
            val promotedIntent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStart(context, promotedIntent)) {
                return SettingsLaunchTarget.STANDARD_SYSTEM
            }
        }
        val notifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStart(context, notifIntent)) {
            return SettingsLaunchTarget.STANDARD_SYSTEM
        }
        return if (openAppDetailsSettings(context)) {
            SettingsLaunchTarget.APP_DETAILS_FALLBACK
        } else {
            SettingsLaunchTarget.FAILED
        }
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return tryStart(context, fallback)
    }

    internal fun buildBatteryCandidates(
        romType: RomType,
        packageName: String,
        appLabel: String,
    ): List<Intent> = when (romType) {
        RomType.HYPER_OS, RomType.MIUI -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                )
                putExtra("package_name", packageName)
                putExtra("package_label", appLabel)
            },
            Intent().apply {
                component = ComponentName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsContainerManagementActivity",
                )
            },
        )

        RomType.COLOR_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerControlActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.coloros.oppoguardelf",
                    "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                )
            },
        )

        RomType.ORIGIN_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.vivo.abe",
                    "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.iqoo.powersaving",
                    "com.iqoo.powersaving.PowerSavingManagerActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                )
            },
        )

        RomType.HARMONY_OS, RomType.EMUI -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.optimize.process.ProtectActivity",
                )
            },
        )

        RomType.MAGIC_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.systemmanager.optimize.process.ProtectActivity",
                )
            },
        )

        RomType.HARMONY_CONTAINER, RomType.AOSP -> emptyList()
    }

    internal fun buildAutoStartCandidates(
        romType: RomType,
        packageName: String,
    ): List<Intent> = when (romType) {
        RomType.HYPER_OS, RomType.MIUI -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                )
            },
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", packageName)
            },
        )

        RomType.COLOR_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.startupapp.StartupAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.oppo.safe",
                    "com.oppo.safe.permission.startup.StartupAppListActivity",
                )
            },
        )

        RomType.ORIGIN_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
                )
                putExtra("packagename", packageName)
            },
        )

        RomType.HARMONY_OS, RomType.EMUI -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.optimize.bootstart.BootStartActivity",
                )
            },
        )

        RomType.MAGIC_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.systemmanager.optimize.bootstart.BootStartActivity",
                )
            },
        )

        RomType.HARMONY_CONTAINER, RomType.AOSP -> emptyList()
    }

    internal fun buildPermissionCandidates(
        romType: RomType,
        packageName: String,
    ): List<Intent> = when (romType) {
        RomType.HYPER_OS, RomType.MIUI -> listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", packageName)
            },
        )

        RomType.ORIGIN_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
                )
                putExtra("packagename", packageName)
            },
        )

        RomType.COLOR_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.PermissionManagerActivity",
                )
                putExtra("packageName", packageName)
            },
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.PermissionManagerActivity",
                )
                putExtra("packageName", packageName)
            },
        )

        RomType.HARMONY_OS, RomType.EMUI -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.permissionmanager.ui.MainActivity",
                )
                putExtra("packageName", packageName)
            },
        )

        RomType.MAGIC_OS -> listOf(
            Intent().apply {
                component = ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.permissionmanager.ui.MainActivity",
                )
                putExtra("packageName", packageName)
            },
        )

        else -> emptyList()
    }

    private fun tryStartFirst(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStart(context, intent)) return true
        }
        return false
    }

    private fun tryStart(context: Context, intent: Intent): Boolean {
        return runCatching {
            val resolved = context.packageManager.resolveActivity(intent, 0)
            if (resolved != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}

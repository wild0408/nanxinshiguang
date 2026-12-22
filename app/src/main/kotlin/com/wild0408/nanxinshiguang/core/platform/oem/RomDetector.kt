package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.Context
import android.os.Build
import java.io.File

/**
 * 常见国产 ROM 与鸿蒙系统分类枚举。
 */
enum class RomType(val displayName: String) {
    /** 小米澎湃 OS（HyperOS 1/2/3） */
    HYPER_OS("小米澎湃 OS"),

    /** 小米 MIUI（旧版本） */
    MIUI("小米 MIUI"),

    /** OPPO / 一加 / 真我 ColorOS（含 Realme UI / OxygenOS 国行） */
    COLOR_OS("ColorOS"),

    /** vivo / iQOO OriginOS（含 FuntouchOS） */
    ORIGIN_OS("OriginOS"),

    /** 华为 HarmonyOS 2/3/4（兼容安卓层） */
    HARMONY_OS("HarmonyOS"),

    /** 华为 HarmonyOS 5+ 安卓兼容容器（如卓易通） */
    HARMONY_CONTAINER("HarmonyOS 兼容容器"),

    /** 华为 EMUI */
    EMUI("华为 EMUI"),

    /** 荣耀 MagicOS / Magic UI */
    MAGIC_OS("荣耀 MagicOS"),

    /** 原生 AOSP / Pixel / 其他未特化 ROM */
    AOSP("原生 Android"),
}

/**
 * 当前设备识别后的完整 ROM 描述信息。
 *
 * 所有判断均源自纯数据快照，方便在 JVM 单元测试中直接验证识别准确度。
 */
data class RomInfo(
    val type: RomType,
    val versionName: String,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val sdkInt: Int,
) {
    /** 是否为国产深度定制系统（通常具备严格后台冻结与自启动限制） */
    val isChineseOem: Boolean
        get() = type != RomType.AOSP

    /** 展示在设置页与诊断信息中的简洁标签，例如 "小米澎湃 OS 2.0" 或 "ColorOS 15"。 */
    val formattedLabel: String
        get() = if (versionName.isNotBlank()) "${type.displayName} $versionName" else type.displayName

    /** 实况/实时通知在不同系统中的官方名称，用于界面引导。 */
    val liveNotificationFeatureName: String
        get() = when (type) {
            RomType.HYPER_OS, RomType.MIUI -> "实况通知 / 超级岛"
            RomType.COLOR_OS -> "实况通知 / 流体云"
            RomType.ORIGIN_OS -> "实况通知 / 原子岛"
            RomType.HARMONY_OS, RomType.HARMONY_CONTAINER, RomType.EMUI -> "实况窗"
            RomType.MAGIC_OS -> "实况通知 / 灵动胶囊"
            RomType.AOSP -> "实时更新通知"
        }

    /** 是否为配备物理三段式静音按键（Alert Slider）的常见一加/OPPO 机型家族 */
    val prefersDndOverSilent: Boolean
        get() = brand.equals("oneplus", ignoreCase = true) ||
            manufacturer.equals("oneplus", ignoreCase = true) ||
            type == RomType.COLOR_OS

    /** 兼容容器（卓易通等）下的小组件与实时渲染均存在限制 */
    val isContainerEnvironment: Boolean
        get() = type == RomType.HARMONY_CONTAINER

    /** 当前系统是否支持 Android 16+ 原生 Promoted Ongoing 实况上岛 */
    val supportsNativeLiveUpdate: Boolean
        get() = sdkInt >= 36 && !isContainerEnvironment

    /** 当前厂商的后台省电白名单操作路径提示 */
    val batteryGuideHint: String
        get() = when (type) {
            RomType.HYPER_OS, RomType.MIUI -> "省电策略 → 选择「无限制」"
            RomType.COLOR_OS -> "耗电管理 → 开启「允许完全后台行为 / 允许后台运行」"
            RomType.ORIGIN_OS -> "电池 / 后台耗电管理 → 开启「允许后台高耗电」"
            RomType.HARMONY_OS, RomType.EMUI -> "手机管家 → 应用启动管理 → 关闭自动管理并允许后台活动"
            RomType.HARMONY_CONTAINER -> "兼容容器内后台受限，建议改用「同步到系统日历」接管提醒"
            RomType.MAGIC_OS -> "系统管家 → 应用启动管理 → 关闭自动管理并允许后台活动"
            RomType.AOSP -> "电池用量 → 选择「不受限制」"
        }

    /** 当前厂商的自启动管理操作路径提示 */
    val autoStartGuideHint: String
        get() = when (type) {
            RomType.HYPER_OS, RomType.MIUI -> "应用设置 → 权限管理 → 开启「自启动」与「锁屏显示」"
            RomType.COLOR_OS -> "应用管理 → 自启动 → 允许「南信拾光」自启动与关联启动"
            RomType.ORIGIN_OS -> "i管家 → 权限管理 → 开启「自启动」与「关联启动」"
            RomType.HARMONY_OS, RomType.EMUI -> "手机管家 → 应用启动管理 → 开启「允许自启动」"
            RomType.HARMONY_CONTAINER -> "卓易通容器不保证开机自启，建议同步课表到鸿蒙系统日历"
            RomType.MAGIC_OS -> "系统管家 → 应用启动管理 → 开启「允许自启动」"
            RomType.AOSP -> "重启设备后由系统自动恢复课表提醒与巡检任务"
        }

    /** 同步到系统日历后的厂商专属提示（帮助用户看到日历并联动系统负一屏/原子组件/手表） */
    val calendarSyncHint: String
        get() = when (type) {
            RomType.HYPER_OS, RomType.MIUI -> "若小米日历未显示课程，请点右上角菜单 → 账户显示 → 勾选「南信拾光」"
            RomType.COLOR_OS -> "已写入系统日历，可在 ColorOS 日历账户管理中确认开启显示，并自动联动流体云/负一屏日程"
            RomType.ORIGIN_OS -> "已写入系统日历，可在桌面添加 vivo「原子日程」组件或锁屏日程直接查看课表"
            RomType.HARMONY_OS, RomType.EMUI -> "已写入系统日历，华为负一屏、锁屏及手表/手环将自动同步课程提醒"
            RomType.HARMONY_CONTAINER -> "如兼容容器未互通鸿蒙日历，请改用「导出课表为 ICS 日历」再交由鸿蒙系统日历导入"
            RomType.MAGIC_OS -> "已写入系统日历，可在荣耀日历账户设置中确认勾选显示"
            RomType.AOSP -> "已写入本地系统日历账户「南信拾光」"
        }

    /** 应用内 APK 安装被厂商安全机制拦截时的友好引导 */
    val apkInstallNotice: String?
        get() = when (type) {
            RomType.HARMONY_OS, RomType.EMUI -> "华为/鸿蒙机型如遇「纯净模式 / 外部来源应用检查」拦截，请单次授权或改用浏览器下载安装"
            RomType.HARMONY_CONTAINER -> "HarmonyOS 兼容容器内可能限制应用内自更新，如安装失败请点「在浏览器中打开」下载"
            RomType.COLOR_OS -> "ColorOS 安装本地安装包时会进行安全校验并验证锁屏密码，请按系统提示完成确认"
            RomType.ORIGIN_OS -> "OriginOS 安装第三方安装包时需通过系统安全检测，请选择「继续安装」"
            RomType.HYPER_OS, RomType.MIUI -> "澎湃 OS 如弹出「安全守护」提示，选择单次授权即可完成升级"
            RomType.MAGIC_OS -> "荣耀机型如弹出纯净模式或安全检测提示，请确认单次授权继续安装"
            RomType.AOSP -> null
        }
}

/**
 * 系统属性读取快照，方便将 Android 运行时读取与纯逻辑识别解耦。
 */
data class SystemPropertiesSnapshot(
    val manufacturer: String = "",
    val brand: String = "",
    val model: String = "",
    val display: String = "",
    val fingerprint: String = "",
    val hardware: String = "",
    val board: String = "",
    val installerPackageName: String = "",
    val sdkInt: Int = 34,
    val hyperOsVersion: String = "",
    val miuiVersion: String = "",
    val oplusRomVersion: String = "",
    val colorOsVersion: String = "",
    val vivoOsVersion: String = "",
    val vivoDisplayId: String = "",
    val harmonyVersion: String = "",
    val emuiVersion: String = "",
    val magicOsVersion: String = "",
    val isHarmonyContainerSignal: Boolean = false,
)

/**
 * 国产 ROM / 鸿蒙统一识别器。
 *
 * 使用反射只读访问 `android.os.SystemProperties.get`，不依赖任何闭源 SDK，
 * 失败自动回退到 `Build.MANUFACTURER / BRAND / DISPLAY`。
 */
object RomDetector {

    @Volatile
    private var cachedInfo: RomInfo? = null

    @Volatile
    private var appContext: Context? = null

    /**
     * 在 Application.onCreate 初始化，用于结合安装来源（如卓易通商店）等上下文更精准识别兼容容器。
     */
    fun init(context: Context) {
        appContext = context.applicationContext
        cachedInfo = null
    }

    fun current(): RomInfo {
        cachedInfo?.let { return it }
        val info = detect(readRuntimeSnapshot())
        cachedInfo = info
        return info
    }

    internal fun detect(snapshot: SystemPropertiesSnapshot): RomInfo {
        val manu = snapshot.manufacturer.trim()
        val brand = snapshot.brand.trim()
        val model = snapshot.model.trim()
        val combined = "$manu $brand ${snapshot.display} ${snapshot.fingerprint} ${snapshot.hardware} ${snapshot.board} ${snapshot.installerPackageName}".lowercase()

        // 1. 优先判定 HarmonyOS 5+ 兼容容器（卓易通 / anco 等）
        if (snapshot.isHarmonyContainerSignal ||
            combined.contains("droitong") ||
            combined.contains("zhuoyitong") ||
            combined.contains("zhuoyi") ||
            combined.contains("ohos_container") ||
            Regex("""\banco\b|anco[_-]""").containsMatchIn(combined)
        ) {
            return RomInfo(
                type = RomType.HARMONY_CONTAINER,
                versionName = snapshot.harmonyVersion.ifBlank { "NEXT" },
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        // 2. 小米 HyperOS / MIUI
        if (snapshot.hyperOsVersion.isNotBlank()) {
            return RomInfo(
                type = RomType.HYPER_OS,
                versionName = normalizeHyperOsVersion(snapshot.hyperOsVersion),
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }
        if (snapshot.miuiVersion.isNotBlank() ||
            manu.equals("xiaomi", ignoreCase = true) ||
            brand.equals("xiaomi", ignoreCase = true) ||
            brand.equals("redmi", ignoreCase = true) ||
            brand.equals("poco", ignoreCase = true)
        ) {
            val isHyperByDisplay = snapshot.display.contains("OS", ignoreCase = false) &&
                Regex("""\bOS\d+\.""").containsMatchIn(snapshot.display)
            return RomInfo(
                type = if (isHyperByDisplay) RomType.HYPER_OS else RomType.MIUI,
                versionName = snapshot.miuiVersion,
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        // 3. OPPO / OnePlus / Realme（ColorOS）
        val colorVer = snapshot.oplusRomVersion.ifBlank { snapshot.colorOsVersion }
        if (colorVer.isNotBlank() ||
            manu.equals("oppo", ignoreCase = true) ||
            brand.equals("oppo", ignoreCase = true) ||
            brand.equals("oneplus", ignoreCase = true) ||
            brand.equals("realme", ignoreCase = true)
        ) {
            return RomInfo(
                type = RomType.COLOR_OS,
                versionName = cleanVersionPrefix(colorVer, "ColorOS"),
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        // 4. vivo / iQOO（OriginOS / FuntouchOS）
        val vivoVer = snapshot.vivoOsVersion.ifBlank { snapshot.vivoDisplayId }
        if (vivoVer.isNotBlank() ||
            manu.equals("vivo", ignoreCase = true) ||
            brand.equals("vivo", ignoreCase = true) ||
            brand.equals("iqoo", ignoreCase = true)
        ) {
            return RomInfo(
                type = RomType.ORIGIN_OS,
                versionName = cleanVersionPrefix(vivoVer, "OriginOS"),
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        // 5. 荣耀 MagicOS（需放在华为之前，避免老荣耀误归为 EMUI）
        if (snapshot.magicOsVersion.isNotBlank() ||
            manu.equals("honor", ignoreCase = true) ||
            brand.equals("honor", ignoreCase = true)
        ) {
            return RomInfo(
                type = RomType.MAGIC_OS,
                versionName = cleanVersionPrefix(snapshot.magicOsVersion, "MagicOS"),
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        // 6. 华为 HarmonyOS / EMUI
        if (snapshot.harmonyVersion.isNotBlank()) {
            return RomInfo(
                type = RomType.HARMONY_OS,
                versionName = snapshot.harmonyVersion,
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }
        if (snapshot.emuiVersion.isNotBlank() ||
            manu.equals("huawei", ignoreCase = true) ||
            brand.equals("huawei", ignoreCase = true)
        ) {
            return RomInfo(
                type = RomType.EMUI,
                versionName = cleanVersionPrefix(snapshot.emuiVersion, "EmotionUI_"),
                manufacturer = manu,
                brand = brand,
                model = model,
                sdkInt = snapshot.sdkInt,
            )
        }

        return RomInfo(
            type = RomType.AOSP,
            versionName = "",
            manufacturer = manu,
            brand = brand,
            model = model,
            sdkInt = snapshot.sdkInt,
        )
    }

    private fun normalizeHyperOsVersion(raw: String): String {
        val trimmed = raw.trim()
        // 例如 "OS2.0.10.0.VNACNXM" -> "2.0" 或 "OS1.0" -> "1.0"
        val match = Regex("""^OS(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(trimmed)
        return match?.groupValues?.getOrNull(1) ?: trimmed
    }

    private fun cleanVersionPrefix(raw: String, prefix: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return trimmed.removePrefix(prefix).removePrefix("V").removePrefix("v").trim()
    }

    private fun readRuntimeSnapshot(): SystemPropertiesSnapshot {
        val harmonyByClass = runCatching {
            val clazz = Class.forName("com.huawei.system.BuildEx")
            val osBrand = clazz.getMethod("getOsBrand").invoke(null) as? String
            osBrand.equals("harmony", ignoreCase = true)
        }.getOrDefault(false)

        val harmonyProp = getSystemProperty("hw_sc.build.platform.version").ifBlank {
            if (harmonyByClass) getSystemProperty("ro.build.ohos.version").ifBlank { "4" } else ""
        }

        val containerProp = getSystemProperty("ro.product.droitong.version").isNotBlank() ||
            getSystemProperty("ro.droitong.version").isNotBlank() ||
            getSystemProperty("ro.anco.version").isNotBlank() ||
            getSystemProperty("ro.build.anco.version").isNotBlank() ||
            getSystemProperty("persist.sys.anco.enable").equals("true", ignoreCase = true) ||
            getSystemProperty("ro.ohos.container").equals("true", ignoreCase = true) ||
            hasContainerRuntimeTrace()

        val installerPkg = readInstallerPackageName()

        return SystemPropertiesSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            display = Build.DISPLAY.orEmpty(),
            fingerprint = Build.FINGERPRINT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            board = Build.BOARD.orEmpty(),
            installerPackageName = installerPkg,
            sdkInt = Build.VERSION.SDK_INT,
            hyperOsVersion = getSystemProperty("ro.mi.os.version.name"),
            miuiVersion = getSystemProperty("ro.miui.ui.version.name"),
            oplusRomVersion = getSystemProperty("ro.build.version.oplusrom"),
            colorOsVersion = getSystemProperty("ro.build.version.opporom"),
            vivoOsVersion = getSystemProperty("ro.vivo.os.build.display.id")
                .ifBlank { getSystemProperty("ro.vivo.os.version") },
            vivoDisplayId = getSystemProperty("ro.vivo.rom.version"),
            harmonyVersion = harmonyProp,
            emuiVersion = getSystemProperty("ro.build.version.emui"),
            magicOsVersion = getSystemProperty("ro.build.version.magic"),
            isHarmonyContainerSignal = containerProp,
        )
    }

    private fun readInstallerPackageName(): String {
        val ctx = appContext ?: return ""
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ctx.packageManager.getInstallSourceInfo(ctx.packageName).installingPackageName.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                ctx.packageManager.getInstallerPackageName(ctx.packageName).orEmpty()
            }
        }.getOrDefault("")
    }

    private fun hasContainerRuntimeTrace(): Boolean {
        val cgroupHit = runCatching {
            val file = File("/proc/self/cgroup")
            if (file.canRead()) {
                val text = file.readText().lowercase()
                text.contains("anco") || text.contains("droitong") || text.contains("isulad")
            } else {
                false
            }
        }.getOrDefault(false)
        if (cgroupHit) return true

        val ctx = appContext ?: return false
        val containerPkgs = listOf(
            "com.zhuoyi.appstore.lite",
            "com.droi.adocker",
            "com.huawei.anco",
        )
        return containerPkgs.any { pkg ->
            runCatching {
                ctx.packageManager.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }
    }

    private fun getSystemProperty(key: String): String {
        return runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
    }
}

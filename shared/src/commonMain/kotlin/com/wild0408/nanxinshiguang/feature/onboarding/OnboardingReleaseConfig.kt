package com.wild0408.nanxinshiguang.feature.onboarding

/**
 * 跨平台引导页版本控制与重大更新展示配置（Android / iOS / HarmonyOS / Desktop 唯一真相源）。
 *
 * ## 如何在后续重大版本再次向新老用户弹出引导页？
 * 1. 将 [CURRENT_ONBOARDING_VERSION] 递增 +1（例如 `2 -> 3`）；
 * 2. 更新 [releaseBadge]、[releaseTitle]、[releaseSubtitle] 与 [releaseHighlights]；
 * 3. 构建发版后：
 *    - 新用户（`completedOnboardingVersion == 0`）将进入完整初次迎宾与配置流（[OnboardingExperienceMode.FIRST_RUN]）；
 *    - 老用户（`completedOnboardingVersion < CURRENT_ONBOARDING_VERSION`）将自动弹出一次焕新引导
 *      （[OnboardingExperienceMode.MAJOR_UPDATE]），且保留其原有的主题/材质/课表设置，完成或跳过后记录最新版本号，后续不再重复打扰。
 */
object OnboardingReleaseConfig {
    /**
     * 当前引导版本代号：
     * - `1`：旧版仅布尔 `hasCompletedOnboarding = true` 时的隐式基线版本；
     * - `2`：v2.18 全新液态视界 & Bento 形变转场焕新引导（新老用户均触发一次）。
     */
    const val CURRENT_ONBOARDING_VERSION: Int = 2

    /** 重大更新迎宾徽章文案 */
    const val releaseBadge: String = "v2.20.1 · 全新视界"

    /** 重大更新模式迎宾副标题 */
    const val releaseSubtitle: String = "SoftGlass 液态玻璃、Bento 形变转场与全端校园服务全面焕新"

    /** 重大更新亮点标签（展示于迎宾浮岛或更新概览） */
    val releaseHighlights: List<String> = listOf(
        "液态玻璃 · 光学重构",
        "Bento 卡片 · 形变转场",
        "四端统一 · 校园 VPN 隧道",
    )

    /**
     * 计算用户实际已看过的引导版本号（兼容旧版只有布尔字段的用户：老用户视为已看过第 1 版）。
     */
    fun effectiveSeenVersion(
        hasCompletedLegacy: Boolean,
        completedOnboardingVersion: Int,
    ): Int = when {
        completedOnboardingVersion > 0 -> completedOnboardingVersion
        hasCompletedLegacy -> 1
        else -> 0
    }

    /**
     * 判断当前启动是否需要弹出引导覆盖层（新用户、重大更新老用户、或手动重播均返回 true）。
     */
    fun shouldShowOnboarding(
        hasCompletedLegacy: Boolean,
        completedOnboardingVersion: Int,
        forceReplay: Boolean = false,
        currentVersion: Int = CURRENT_ONBOARDING_VERSION,
    ): Boolean {
        if (forceReplay) return true
        return effectiveSeenVersion(hasCompletedLegacy, completedOnboardingVersion) < currentVersion
    }

    /**
     * 解析当前引导的呈现模式：
     * - [OnboardingExperienceMode.MANUAL_REPLAY]：用户在设置中主动点击「重播欢迎引导」；
     * - [OnboardingExperienceMode.MAJOR_UPDATE]：老用户升级到更高 [CURRENT_ONBOARDING_VERSION]；
     * - [OnboardingExperienceMode.FIRST_RUN]：全新安装用户。
     */
    fun resolveMode(
        hasCompletedLegacy: Boolean,
        completedOnboardingVersion: Int,
        forceReplay: Boolean = false,
        currentVersion: Int = CURRENT_ONBOARDING_VERSION,
    ): OnboardingExperienceMode {
        if (forceReplay) return OnboardingExperienceMode.MANUAL_REPLAY
        val seen = effectiveSeenVersion(hasCompletedLegacy, completedOnboardingVersion)
        return if (seen in 1 until currentVersion) {
            OnboardingExperienceMode.MAJOR_UPDATE
        } else {
            OnboardingExperienceMode.FIRST_RUN
        }
    }
}

enum class OnboardingExperienceMode {
    /** 新用户首次安装启动 */
    FIRST_RUN,
    /** 老用户升级到包含重大变化的引导版本 */
    MAJOR_UPDATE,
    /** 设置页主动重播 */
    MANUAL_REPLAY,
}

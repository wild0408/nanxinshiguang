@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * 统一 Compose Multiplatform UI 库模块约定插件：
 * - 组合 `nanxin.kmp.library` + `android.kotlin.multiplatform.library` + Compose Multiplatform；
 * - 自动配置 `skikoMain`（JVM + iOS 共享）与 `androidMain` 层级；
 * - 从 `libs.versions.toml` 统一读取 Android `compileSdk` / `minSdk`。
 */
class NanxinCmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("nanxin.kmp.library")
        pluginManager.apply("com.android.kotlin.multiplatform.library")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        val enableIos = (findProperty("nanxin.ios") as? String)?.toBoolean() ?: false
        val libs = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
        val compileSdkParts = libs.findVersion("android-compileSdk").get().requiredVersion.split(".")
        val minSdkVersion = libs.findVersion("android-minSdk").get().requiredVersion.toInt()

        extensions.configure(KotlinMultiplatformExtension::class.java) { ext ->
            ext.applyDefaultHierarchyTemplate {
                common {
                    group("skiko") {
                        withJvm()
                        if (enableIos) withIos()
                    }
                }
            }

            ext.targets.withType(KotlinMultiplatformAndroidLibraryTarget::class.java).configureEach { androidTarget ->
                androidTarget.compileSdk {
                    version = release(compileSdkParts[0].toInt()) {
                        if (compileSdkParts.size > 1) {
                            minorApiLevel = compileSdkParts[1].toInt()
                        }
                    }
                }
                androidTarget.minSdk = minSdkVersion
            }
        }
    }
}

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * 统一纯 Kotlin Multiplatform 库模块约定插件：
 * - 开启 `-Xexpect-actual-classes`；
 * - 配置 `jvm` 目标（JVM 21）；
 * - 按 `-Pnanxin.ios=true` 统一开关 `iosArm64` / `iosSimulatorArm64`；
 * - 默认为 `commonTest` 注入 `kotlin("test")`。
 */
class NanxinKmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")

        val enableIos = (findProperty("nanxin.ios") as? String)?.toBoolean() ?: false

        extensions.configure(KotlinMultiplatformExtension::class.java) { ext ->
            ext.compilerOptions {
                freeCompilerArgs.add("-Xexpect-actual-classes")
            }

            ext.jvm {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_21)
                }
            }

            if (enableIos) {
                ext.iosArm64()
                ext.iosSimulatorArm64()
            }

            ext.sourceSets.getByName("commonTest").dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

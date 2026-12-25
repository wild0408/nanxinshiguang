@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

// iOS 原生目标默认关闭，macOS / Xcode / CI 通过 `-Pnanxin.ios=true` 开启。
val enableIos = (project.findProperty("nanxin.ios") as? String)?.toBoolean() ?: false

compose.resources {
    packageOfResClass = "com.wild0408.nanxinshiguang.uishared.resources"
    publicResClass = true
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    // 桌面 / iOS 共用 skikoMain；Android 独立使用 androidMain
    applyDefaultHierarchyTemplate {
        common {
            group("skiko") {
                withJvm()
                if (enableIos) withIos()
            }
        }
    }

    android {
        namespace = "com.wild0408.nanxinshiguang.uishared"
        val compileSdkParts = libs.versions.android.compileSdk.get().split(".")
        compileSdk {
            version = release(compileSdkParts[0].toInt()) {
                if (compileSdkParts.size > 1) {
                    minorApiLevel = compileSdkParts[1].toInt()
                }
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        androidResources.enable = true
        withHostTest {}
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    if (enableIos) {
        listOf(
            iosArm64(),
            iosSimulatorArm64(),
        ).forEach { target ->
            target.binaries.framework {
                baseName = "NanxinUiShared"
                isStatic = true
                // Swift talks to iosMain adapters only. Keep shared eligible for dead code elimination.
            }
        }
    }

    // 鸿蒙原生端后续通过独立 ohos/ Gradle 构建直接复用 src/commonMain/kotlin 与 composeResources。

    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            implementation(libs.compose.ui.backhandler)
            api(libs.compose.animation)
            api(libs.compose.components.resources)
            api(project(":third_party:nexioui"))
            api(project(":third_party:softglass"))
            api(libs.jetbrains.lifecycle.runtime.compose)
            api(libs.jetbrains.lifecycle.viewmodel)
            api(libs.jetbrains.lifecycle.viewmodel.compose)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // Android (:app) 与 JVM 单元测试直接消费该目标，零 Android SDK 依赖
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    // iOS 原生目标：在 macOS/Xcode 环境可直接编译为 XCFramework 供 SwiftUI 壳层调用；
    // 在 Windows/Linux 开发机上 Gradle 会自动跳过 Apple 专属任务，仅构建 commonMain 与 jvm。
    iosArm64()
    iosSimulatorArm64()

    // 后续接入鸿蒙原生端时，可在此启用 Kotlin/Native ohosArm64() 复用全部 commonMain 域层代码。

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.okio)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

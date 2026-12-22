import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// iOS 原生目标默认关闭，避免 Windows/Linux 日常构建额外解析 Apple 工具链；
// macOS / Xcode / CI 通过 `./gradlew -Pnanxin.ios=true ...` 开启。
val enableIos = (project.findProperty("nanxin.ios") as? String)?.toBoolean() ?: false

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    // Android (:app) 与 JVM 单元测试直接消费该目标，零 Android SDK 依赖
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    // iOS 原生目标（按需开启，支持导出静态 XCFramework 供 SwiftUI 壳层调用）
    if (enableIos) {
        listOf(
            iosArm64(),
            iosSimulatorArm64(),
        ).forEach { target ->
            target.binaries.framework {
                baseName = "NanxinShared"
                isStatic = true
            }
        }
    }

    // 后续接入鸿蒙原生端时，建立独立 ohos/ Gradle 工程复用 src/commonMain/kotlin。

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.serialization.cbor)
            api(libs.kotlinx.datetime)
            api(libs.okio)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)
        }
        if (enableIos) {
            iosMain.dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

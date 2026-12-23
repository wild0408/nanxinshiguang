/**
 * 独立鸿蒙 Kotlin/Native（ohosArm64）桥接工程（kotlin-ohos / Compose-OHOS 可执行模板）：
 *
 * 设计原因：
 * 1. 主仓库使用官方 Kotlin 2.4.10 + AGP 9.3.1，当前官方 Kotlin/Compose 尚未内置 `ohosArm64` 目标；
 * 2. 鸿蒙原生编译需切换至支持 `ohosArm64` 的工具链（如腾讯 kotlin-ohos / ovCompose）；
 * 3. 本工程保持独立（未被根仓库 `settings.gradle.kts` include，不影响主仓 Android/Desktop/iOS 构建），
 *    但直接挂载 `../shared/src/commonMain/kotlin`、`../ui-shared/src/commonMain/kotlin` 与
 *    `../ui-shared/src/commonMain/composeResources`，零复制复用共享域层与共享 Compose UI。
 *
 * 使用步骤：
 * 1. 将下方 plugins 中的 `REPLACE_WITH_*` 替换为所选 kotlin-ohos / Compose-OHOS 插件版本，
 *    并在 `ohos/settings.gradle.kts` 的 pluginManagement / dependencyResolutionManagement 中追加
 *    对应 Maven 仓库；
 * 2. 将 `composeMultiplatformVersion` / `ktorVersion` 等替换为该工具链可解析的制品版本；
 * 3. 在仓库根目录使用根 wrapper（或 `ohos/` 下独立 Gradle Wrapper）执行：
 *    `./gradlew -p ohos linkReleaseSharedOhosArm64`
 *    （等价于 `cd ohos && ../gradlew linkReleaseSharedOhosArm64`）；
 * 4. 产出 `ohos/build/bin/ohosArm64/releaseShared/libnanxin_ohos.so`，复制到
 *    `ohosApp/entry/libs/arm64-v8a/libnanxin_ohos.so`，并在 `ohosApp/entry/src/main/ets/pages/Index.ets`
 *    将 `nativeComposeReady` 置为 true（ArkTS 侧需先通过 N-API 调用 Kotlin 初始化入口）。
 *
 * 已知外部阻塞（不通过删减共享层代码绕过）：
 * - 官方 Ktor 3.x 无 `ohosArm64` 变体（ktor-client-core / content-negotiation / serialization-kotlinx-json
 *   以及 CIO 引擎均无 ohos 制品），需等待或替换为 Ktor-OHOS / ovCompose 移植版引擎；
 * - JitPack 上的 NexioUI / SoftGlass 目前仅发布 android/jvm 变体，缺少 ohosArm64 制品；
 * - 官方 Kotlin / Compose Multiplatform 无 ohosArm64 目标与 Compose-OHOS 运行时；
 * - Compose Resources 的 `customDirectory`、`WindowInsets`、Skia 支持度取决于所选 Compose-OHOS 版本。
 */
plugins {
    // TODO: 替换为支持 ohosArm64 的 Kotlin 工具链版本（如腾讯 kotlin-ohos 发行版）
    kotlin("multiplatform") version "REPLACE_WITH_KOTLIN_OHOS_VERSION"
    kotlin("plugin.serialization") version "REPLACE_WITH_KOTLIN_OHOS_VERSION"
    // TODO: 替换为 Compose-OHOS / ovCompose 插件版本
    id("org.jetbrains.compose") version "REPLACE_WITH_COMPOSE_OHOS_VERSION"
    kotlin("plugin.compose") version "REPLACE_WITH_KOTLIN_OHOS_VERSION"
}

// 依赖版本与根仓库 gradle/libs.versions.toml 对齐；独立工程不直接引用根目录 version catalog。
// 注意：Compose-OHOS 工具链可能要求其配套的 Compose 制品版本，接入时以工具链文档为准调整。
val ktorVersion = "3.5.2"
val okioVersion = "3.18.1"
val kotlinxSerializationVersion = "1.11.0"
val kotlinxCoroutinesVersion = "1.11.0"
val kotlinxDateTimeVersion = "0.8.0"
val composeMultiplatformVersion = "1.12.2"
val jetbrainsLifecycleVersion = "2.11.0"
val nexiouiVersion = "0.1.10"
val softglassVersion = "0.1.8"

compose.resources {
    packageOfResClass = "com.wild0408.nanxinshiguang.uishared.resources"
    publicResClass = true
    // 直接挂载 :ui-shared 的 composeResources，生成的 Res 类包名与共享层保持一致。
    // 若所选 Compose-OHOS 版本不支持 customDirectory，可将该目录以符号链接映射到
    // src/commonMain/composeResources（不要复制文件，避免双份维护）。
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = provider {
            layout.projectDirectory.dir("../ui-shared/src/commonMain/composeResources")
        },
    )
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    ohosArm64 {
        binaries.sharedLib {
            // 与 ohosApp/entry/src/main/ets/pages/Index.ets 中 XComponent 的 libraryname 保持一致
            baseName = "nanxin_ohos"
        }
    }

    sourceSets {
        val commonMain by getting {
            kotlin.srcDirs(
                "../shared/src/commonMain/kotlin",
                "../ui-shared/src/commonMain/kotlin",
            )
            dependencies {
                // 共享域层（对应原 :shared commonMain api 依赖）
                api("org.jetbrains.kotlinx:kotlinx-coroutines-core:$kotlinxCoroutinesVersion")
                api("org.jetbrains.kotlinx:kotlinx-serialization-json:$kotlinxSerializationVersion")
                api("org.jetbrains.kotlinx:kotlinx-serialization-cbor:$kotlinxSerializationVersion")
                api("org.jetbrains.kotlinx:kotlinx-datetime:$kotlinxDateTimeVersion")
                api("com.squareup.okio:okio:$okioVersion")
                api("io.ktor:ktor-client-core:$ktorVersion")
                api("io.ktor:ktor-client-content-negotiation:$ktorVersion")
                api("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")

                // Compose Multiplatform / Compose-OHOS（对应原 :ui-shared commonMain api 依赖）
                api("org.jetbrains.compose.runtime:runtime:$composeMultiplatformVersion")
                api("org.jetbrains.compose.foundation:foundation:$composeMultiplatformVersion")
                api("org.jetbrains.compose.ui:ui:$composeMultiplatformVersion")
                api("org.jetbrains.compose.animation:animation:$composeMultiplatformVersion")
                api("org.jetbrains.compose.components:components-resources:$composeMultiplatformVersion")
                api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:$jetbrainsLifecycleVersion")
                api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:$jetbrainsLifecycleVersion")
                api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:$jetbrainsLifecycleVersion")

                // NexioUI / SoftGlass（JitPack；外部阻塞：目前仅有 android/jvm 变体，无 ohosArm64 制品）
                api("com.github.HaoZai000.NexioUI:nexioui:$nexiouiVersion")
                api("com.github.HaoZai000.SoftGlass:softglass:$softglassVersion")
            }
        }

        val ohosArm64Main by getting {
            kotlin.srcDirs("src/ohosArm64Main/kotlin")
            dependencies {
                // 外部阻塞：官方 ktor-client-cio 无 ohosArm64 变体。
                // 接入 Ktor-OHOS 移植版引擎后，将其替换为对应 ohos 制品坐标（或 ovCompose 提供的引擎模块）；
                // 若包名/引擎工厂变化，同步调整 core/network/HttpClientFactory.ohos.kt。
                implementation("io.ktor:ktor-client-cio:$ktorVersion")
            }
        }
    }
}

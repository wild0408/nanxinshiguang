import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

/**
 * HarmonyOS NEXT (ohosArm64) shared Compose UI bridge built with the CPF-KMP-CMP
 * Kotlin 2.4.21 / Compose Multiplatform 1.12.0 OHOS toolchain.
 *
 * 共享源码只挂载不复制：
 * - ../shared/src/commonMain/kotlin
 * - ../ui-shared/src/commonMain/kotlin
 * - ../ui-shared/src/commonMain/composeResources
 * - 第三方 NexioUI / SoftGlass 以同版本源码编译（与 Android/iOS/Desktop 制品同源）
 */
plugins {
    kotlin("multiplatform") version "2.4.21-0.1.0"
    kotlin("plugin.serialization") version "2.4.21-0.1.0"
    id("org.jetbrains.compose") version "1.12.0-0.1.0"
    kotlin("plugin.compose") version "2.4.21-0.1.0"
}

val composeVersion = "1.12.0-0.1.0"
val ktorVersion = "3.5.1-0.1.0-01"

compose.resources {
    packageOfResClass = "com.wild0408.nanxinshiguang.uishared.resources"
    publicResClass = true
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

    val ohosOptimized = (findProperty("ohosOptimized") as? String)?.toBooleanStrictOrNull() ?: true
    val ohosTargets = listOf(ohosArm64(), ohosX64())
    ohosTargets.forEach { target ->
        target.binaries.sharedLib {
            baseName = "kn"
            if (buildType == NativeBuildType.RELEASE) {
                optimized = ohosOptimized
            }
            export("org.jetbrains.compose.export:export:$composeVersion")
        }
        target.compilations.getByName("main") {
            cinterops.create("resource") {
                defFile(file("src/ohosMain/cinterop/resource.def"))
                includeDirs(file("src/ohosMain/cinterop/include"))
            }
            cinterops.create("ohos_bridge") {
                defFile(file("src/ohosMain/cinterop/ohos_bridge.def"))
                includeDirs(file("src/ohosMain/cinterop/include"))
            }
            cinterops.create("crypto") {
                defFile(file("src/ohosMain/cinterop/crypto.def"))
                includeDirs(file("src/ohosMain/cinterop/include/oh_crypto"))
                val sysroot = File(System.getProperty("user.home"), ".konan/dependencies")
                    .listFiles()
                    ?.firstOrNull { it.name.startsWith("sysroot-ohos-") }
                if (sysroot != null) {
                    val includePath = sysroot.resolve("usr/include").absolutePath.replace('\\', '/')
                    compilerOpts("-I$includePath")
                }
            }
            cinterops.create("dlfcn") {
                defFile(file("src/ohosMain/cinterop/dlfcn.def"))
                includeDirs(file("src/ohosMain/cinterop/include/oh_dlfcn"))
                val sysroot = File(System.getProperty("user.home"), ".konan/dependencies")
                    .listFiles()
                    ?.firstOrNull { it.name.startsWith("sysroot-ohos-") }
                if (sysroot != null) {
                    val includePath = sysroot.resolve("usr/include").absolutePath.replace('\\', '/')
                    compilerOpts("-I$includePath")
                }
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            kotlin.srcDirs(
                "../shared/src/commonMain/kotlin",
                "../ui-shared/src/commonMain/kotlin",
                "../third_party/nexioui/src/commonMain/kotlin",
                "../third_party/softglass/src/commonMain/kotlin",
            )
            dependencies {
                api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0-0.1.0")
                api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0-0.1.0")
                api("org.jetbrains.kotlinx:kotlinx-serialization-cbor:1.11.0-0.1.0")
                api("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0-0.1.0")
                api("com.squareup.okio:okio:3.17.0-0.1.0")
                api("io.ktor:ktor-client-core:$ktorVersion")
                implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
                implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")

                api("org.jetbrains.compose.runtime:runtime:$composeVersion")
                api("org.jetbrains.compose.foundation:foundation:$composeVersion")
                api("org.jetbrains.compose.ui:ui:$composeVersion")
                api("org.jetbrains.compose.animation:animation:$composeVersion")
                api("org.jetbrains.compose.components:components-resources:$composeVersion")
                api("org.jetbrains.compose.material3:material3:$composeVersion")
                implementation("org.jetbrains.compose.ui:ui-backhandler:$composeVersion")
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.12.0-0.1.0")

                api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0-0.1.0")
                api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0-0.1.0")
                api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0-0.1.0")
            }
        }

        val ohosMain by creating {
            dependsOn(commonMain)
            kotlin.srcDirs(
                "src/ohosMain/kotlin",
                "../third_party/nexioui/src/skikoMain/kotlin",
                "../third_party/softglass/src/skikoMain/kotlin",
            )
            dependencies {
                api("org.jetbrains.compose.export:export:$composeVersion")
                // OHOS 上 CIO 引擎不支持 TLS（HTTPS 会抛 TLS sessions are not supported on Native platform），
                // 使用 CPF 移植的 Curl 引擎（内置 libcurl + OpenSSL 静态库）支持 HTTPS。
                implementation("io.ktor:ktor-client-curl:$ktorVersion")
            }
        }

        val ohosArm64Main by getting {
            dependsOn(ohosMain)
        }
        val ohosX64Main by getting {
            dependsOn(ohosMain)
        }
    }
}

// 将 HarmonyOS 共享层动态库、头文件与 Compose 资源同步到 ohosApp 宿主工程。
// 可通过 -PohosAbi=arm64|x64|all 只链接/发布单一 ABI：
// - 模拟器调试用 x64 可跳过 arm64 链接，HAP 体积约减半；
// - 真机交付用 arm64 可跳过 x64 链接。
val ohosAbi = (findProperty("ohosAbi") as? String)?.lowercase() ?: "all"
val includeArm64 = ohosAbi == "all" || ohosAbi == "arm64" || ohosAbi == "arm64-v8a"
val includeX64 = ohosAbi == "all" || ohosAbi == "x64" || ohosAbi == "x86_64"
arrayOf("debug" to "Debug", "release" to "Release").forEach { (mode, capitalized) ->
    tasks.register<Copy>("publish${capitalized}BinariesToHarmonyApp") {
        group = "harmony"
        description = "Copies $mode libkn.so, libkn_api.h and Compose resources into ohosApp."
        val linkTasks = buildList {
            add("prepareComposeResourcesTaskForCommonMain")
            if (includeArm64) add("link${capitalized}SharedOhosArm64")
            if (includeX64) add("link${capitalized}SharedOhosX64")
        }
        dependsOn(linkTasks)
        // The packaging script may strip the staged copies between invocations, and ohosApp contains
        // ohpm Windows junctions (oh_modules/@cpf-kmp-cmp/compose) that Gradle state tracking cannot walk.
        doNotTrackState("Destination ohosApp contains ohpm junctions and script-managed staged outputs")
        outputs.upToDateWhen { false }
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
        into(rootProject.projectDir.resolve("../ohosApp"))
        if (includeArm64) {
            from("build/bin/ohosArm64/${mode}Shared/libkn_api.h") {
                into("entry/src/main/cpp/include/arm64-v8a/")
            }
            from("build/bin/ohosArm64/${mode}Shared/libkn.so") {
                into("entry/libs/arm64-v8a/")
            }
        }
        if (includeX64) {
            from("build/bin/ohosX64/${mode}Shared/libkn_api.h") {
                into("entry/src/main/cpp/include/x86_64/")
            }
            from("build/bin/ohosX64/${mode}Shared/libkn.so") {
                into("entry/libs/x86_64/")
            }
        }
        // 必须发布 prepared 产物（含 values/*.cvr 二进制资源），仅拷贝源码 XML 会在设备上报
        // "Failed to open raw file: .../strings.commonMain.cvr"。
        from("build/generated/compose/resourceGenerator/preparedResources/commonMain/composeResources") {
            into("entry/src/main/resources/rawfile/composeResources/com.wild0408.nanxinshiguang.uishared.resources/")
        }
        doFirst {
            val appRoot = rootProject.projectDir.resolve("../ohosApp")
            delete(appRoot.resolve("entry/src/main/resources/rawfile/composeResources/com.wild0408.nanxinshiguang.uishared.resources"))
            if (includeX64 && !includeArm64) {
                delete(appRoot.resolve("entry/libs/arm64-v8a/libkn.so"))
            }
            if (includeArm64 && !includeX64) {
                delete(appRoot.resolve("entry/libs/x86_64/libkn.so"))
            }
        }
    }
}

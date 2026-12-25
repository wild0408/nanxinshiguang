import com.android.build.api.variant.FilterConfiguration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.androidx.room3)
    alias(libs.plugins.wire)
    alias(libs.plugins.aboutLibraries)
}

val releaseStoreFile = providers.environmentVariable("NANXINSHIGUANG_KEYSTORE_FILE").orNull
val releaseStorePassword = providers.environmentVariable("NANXINSHIGUANG_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("NANXINSHIGUANG_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("NANXINSHIGUANG_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }
val isReleaseTaskRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true) || it.contains("bundle", ignoreCase = true)
}

android {
    namespace = "com.wild0408.nanxinshiguang"
    val compileSdkParts = libs.versions.android.compileSdk.get().split(".")
    compileSdk {
        version = release(compileSdkParts[0].toInt()) {
            if (compileSdkParts.size > 1) {
                minorApiLevel = compileSdkParts[1].toInt()
            }
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("nanxinshiguangRelease") {
                storeFile = file(requireNotNull(releaseStoreFile))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.wild0408.nanxinshiguang"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 35
        versionName = "2.17.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("nanxinshiguangRelease")
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    splits {
        abi {
            isEnable = isReleaseTaskRequested
            exclude("mips", "mips64", "armeabi", "riscv64", "x86")
            isUniversalApk = false
            include("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // The Android host uses its native launcher icon for onboarding and About.
        ignoreAssetsPatterns += "app_icon.png"
        generateLocaleConfig = true
        localeFilters += listOf("zh", "zh-rCN", "zh-rTW", "en")
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/**/LICENSE.txt",
                "META-INF/*.version",
                "META-INF/native-image/**",
                "DebugProbesKt.bin",
                "kotlin/*.kotlin_builtins",
                "kotlin/**/*.kotlin_builtins",
                "**/*.kotlin_metadata",
                "**/*.kotlin_module",
            )
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(
        layout.projectDirectory.file("compose_compiler_config.conf")
    )
}

dependencies {
    // 1. 跨平台共享模块（纯 Kotlin 域/网络层 + Compose Multiplatform UI 层，Android / Desktop / iOS / 鸿蒙共用）
    //    已通过 api(...) 传递导出 kotlinx-coroutines/serialization/datetime、okio、ktor-client-core、nexioui、softglass
    implementation(project(":shared"))
    implementation(project(":ui-shared"))

    // 2. Android 宿主 Compose & 导航返回事件桥接
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigationevent.compose)

    // 3. AndroidX 宿主生命周期与后台任务
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work.runtime.ktx)

    // 4. 依赖注入 Koin（Android 宿主装配）
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.workmanager)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.annotations)

    // 5. Android 宿主持久化与图片加载（Room 3 / DataStore / Wire / Coil）
    implementation(libs.androidx.room3.runtime)
    implementation(libs.androidx.sqlite.framework)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore.core)
    implementation(libs.wire.runtime)
    implementation(libs.coil.compose)
    ksp(libs.androidx.room3.compiler)

    // 6. JVM/Android Ktor 引擎与插件（:shared 对引擎仅使用 implementation 隐藏）
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    // 7. Android 专属硬件与第三方 SDK（CameraX 离线扫码 / 支付宝 App 支付）
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.alipay.sdk.android)

    // 8. 单元测试与仪器测试
    testImplementation(libs.kotlin.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

aboutLibraries {
    offlineMode = true
    collect {
        fetchRemoteLicense = false
        fetchRemoteFunding = false
    }
    export {
        outputPath = file("src/main/assets/aboutlibraries.json")
        prettyPrint = false
        excludeFields.set(
            setOf(
                "description",
                "developers",
                "organization",
                "scm",
                "website",
                "funding",
                "content",
                "hash",
                "url",
            )
        )
    }
    library {
        duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

wire {
    sourcePath {
        srcDir("src/main/proto")
    }
    kotlin {
        escapeKotlinKeywords = true
        enumMode = "enum_class"
        rpcRole = "none"
    }
}

val exportLibraryDefinitions = tasks.named("exportLibraryDefinitions")

tasks.matching {
    it.name == "mergeReleaseAssets" ||
        (it.name.contains("Release", ignoreCase = true) && (
            it.name.contains("LintVital", ignoreCase = true) ||
                it.name.contains("LintModel", ignoreCase = true) ||
                it.name.contains("LintReportModel", ignoreCase = true) ||
                it.name.contains("LintAnalyze", ignoreCase = true)
            ))
}.configureEach {
    dependsOn(exportLibraryDefinitions)
}

androidComponents {
    onVariants { variant ->
        val buildType = variant.buildType ?: ""
        val versionName = android.defaultConfig.versionName ?: ""
        variant.outputs.forEach { output ->
            val abiFilter = output.filters.find {
                it.filterType == FilterConfiguration.FilterType.ABI
            }?.identifier ?: "universal"
            output.outputFileName.set("nanxinshiguang-v${versionName}-${abiFilter}-${buildType}.apk")
        }
    }
}

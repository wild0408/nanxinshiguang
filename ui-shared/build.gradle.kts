plugins {
    id("nanxin.cmp.library")
    alias(libs.plugins.kotlin.serialization)
}

val enableIos = (project.findProperty("nanxin.ios") as? String)?.toBoolean() ?: false

compose.resources {
    packageOfResClass = "com.wild0408.nanxinshiguang.uishared.resources"
    publicResClass = true
}

kotlin {
    android {
        namespace = "com.wild0408.nanxinshiguang.uishared"
        androidResources.enable = true
        withHostTest {}
    }

    if (enableIos) {
        listOf(
            iosArm64(),
            iosSimulatorArm64(),
        ).forEach { target ->
            target.binaries.framework {
                baseName = "NanxinUiShared"
                isStatic = true
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.androidx.navigationevent.compose)
            api(libs.compose.animation)
            api(libs.compose.components.resources)
            api(project(":third_party:nexioui"))
            api(project(":third_party:softglass"))
            api(libs.jetbrains.lifecycle.runtime.compose)
            api(libs.jetbrains.lifecycle.viewmodel)
            api(libs.jetbrains.lifecycle.viewmodel.compose)
        }
    }
}

// Skiko loads its native renderer from the JVM test classpath.
tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

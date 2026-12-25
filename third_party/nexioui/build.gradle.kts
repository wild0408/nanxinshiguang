import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val enableIos = (project.findProperty("nanxin.ios") as? String)?.toBoolean() ?: false

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.haooz.nexioui"
        val compileSdkParts = libs.versions.android.compileSdk.get().split(".")
        compileSdk {
            version = release(compileSdkParts[0].toInt()) {
                if (compileSdkParts.size > 1) {
                    minorApiLevel = compileSdkParts[1].toInt()
                }
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    if (enableIos) {
        iosArm64()
        iosSimulatorArm64()
    }

    sourceSets {
        val skikoMain = create("skikoMain") {
            dependsOn(commonMain.get())
        }
        getByName("jvmMain").dependsOn(skikoMain)
        if (enableIos) {
            val iosMain = maybeCreate("iosMain").apply { dependsOn(commonMain.get()) }
            iosMain.dependsOn(skikoMain)
            getByName("iosArm64Main").dependsOn(iosMain)
            getByName("iosSimulatorArm64Main").dependsOn(iosMain)
        }

        commonMain.dependencies {
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            api(project(":third_party:softglass"))
            implementation(libs.androidx.navigationevent.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
        }
    }
}

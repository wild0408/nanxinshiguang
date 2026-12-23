// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.koin.compiler) apply false
    alias(libs.plugins.androidx.room3) apply false
    alias(libs.plugins.aboutLibraries) apply false
    alias(libs.plugins.wire) apply false
}

val pinnedDatetime = "org.jetbrains.kotlinx:kotlinx-datetime:${libs.versions.kotlinxDateTime.get()}"

allprojects {
    configurations.all {
        exclude(group = "io.opencensus", module = "opencensus-api")
        exclude(group = "io.opencensus", module = "opencensus-proto")
        exclude(group = "io.opentelemetry", module = "opentelemetry-api")
        exclude(group = "io.opentelemetry", module = "opentelemetry-context")
        // 锁定 kotlinx-datetime 单一版本，避免 KMP 与传递依赖带入不同版本导致链接冲突
        resolutionStrategy.force(pinnedDatetime)
        // 对齐主 runtime 与 androidTest 的 concurrent-futures 版本（1.2.0），
        // 避免 AGP consistent resolution 将主 runtime 的 1.1.0 作为 strict 约束与测试依赖的 1.2.0 冲突
        resolutionStrategy.force(
            "androidx.concurrent:concurrent-futures:1.2.0",
            "androidx.concurrent:concurrent-futures-ktx:1.2.0",
        )
    }
}

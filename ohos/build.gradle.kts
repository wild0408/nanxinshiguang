/**
 * 独立鸿蒙 Kotlin/Native（ohosArm64）桥接工程模板：
 *
 * 设计原因：
 * 1. 主仓库使用官方 Kotlin 2.4.10 + AGP 9.3.1，当前官方 Kotlin 尚未内置 `ohosArm64` 目标；
 * 2. 鸿蒙原生编译需切换至支持 `ohosArm64` 的 Kotlin / Compose-OHOS（如 ovCompose）工具链；
 * 3. 本工程保持独立，但直接将源码目录指向 `../shared/src/commonMain/kotlin` 与 `../ui-shared/src/commonMain/kotlin`，
 *    确保 100% 复用共享域层与共享 Compose UI，不产生任何双份维护成本。
 *
 * 使用前请在本地将下方 plugin 版本替换为所选 `ohosArm64` Kotlin/Compose 工具链版本。
 */

// plugins {
//     kotlin("multiplatform") version "<kotlin-ohos-version>"
//     kotlin("plugin.serialization") version "<kotlin-ohos-version>"
//     id("org.jetbrains.compose") version "<compose-ohos-version>"
//     kotlin("plugin.compose") version "<kotlin-ohos-version>"
// }
//
// kotlin {
//     ohosArm64 {
//         binaries.sharedLib {
//             baseName = "nanxin_ohos"
//         }
//     }
//
//     sourceSets {
//         val commonMain by getting {
//             kotlin.srcDirs(
//                 "../shared/src/commonMain/kotlin",
//                 "../ui-shared/src/commonMain/kotlin",
//             )
//         }
//         val ohosArm64Main by getting {
//             kotlin.srcDirs("src/ohosArm64Main/kotlin")
//         }
//     }
// }

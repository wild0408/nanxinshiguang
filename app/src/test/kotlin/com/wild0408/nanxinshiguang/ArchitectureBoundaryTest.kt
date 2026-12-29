package com.wild0408.nanxinshiguang

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Architecture boundary guard tests with shrinking baseline allowlists.
 *
 * Every allowlist records existing violations at the start of the modularization roadmap so that:
 * 1. ZERO new violations can be introduced into production code.
 * 2. When a violation is fixed in a subsequent Phase, the test fails on the stale allowlist entry
 *    until that entry is removed, guaranteeing the allowlist shrinks monotonically toward empty.
 */
class ArchitectureBoundaryTest {

    @Test
    fun uiLayerMustNotInjectDataOrInfraDirectly() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isUiNonViewModelFile(source.relativePath)) continue
            val hits = findForbiddenUiKoinInjects(source.file.readText())
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "uiLayerMustNotInjectDataOrInfraDirectly",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun dataLayerMustNotDependOnComposeOrWidgetOrUi() {
        val baselineAllowlist = emptySet<String>()

        val forbiddenImportPrefixes = listOf(
            "import androidx.compose.",
            "import com.wild0408.nanxinshiguang.widget.",
            "import com.wild0408.nanxinshiguang.ui.",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isDataOrCoreInfraFile(source.relativePath)) continue
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (forbiddenImportPrefixes.any { trimmed.startsWith(it) }) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "dataLayerMustNotDependOnComposeOrWidgetOrUi",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun toolAndCoreMustNotDependOnViewModels() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isToolOrCoreNonUiFile(source.relativePath)) {
                continue
            }
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("import ") &&
                        (trimmed.contains(".ui.viewmodel.") || trimmed.contains("ViewModel"))
                    ) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "toolAndCoreMustNotDependOnViewModels",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun noTrustAllX509TrustManager() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    if (X509_TRUST_MANAGER_REGEX.containsMatchIn(line)) {
                        "L${index + 1}: ${line.trim()}"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noTrustAllX509TrustManager",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun noDirectAndroidUtilLogOutsideAppLog() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            val fileName = source.file.name
            if (fileName.startsWith("AppLog") && fileName.endsWith(".kt")) continue
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (ANDROID_UTIL_LOG_IMPORT_REGEX.containsMatchIn(trimmed) ||
                        trimmed.contains("android.util.Log.")
                    ) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noDirectAndroidUtilLogOutsideAppLog",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun noMaterial3ImportsInUi() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isUiLayerFile(source.relativePath)) continue
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("import androidx.compose.material3.")) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noMaterial3ImportsInUi",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun noUpstreamNexioSwitchImports() {
        val baselineAllowlist = emptySet<String>()
        val forbiddenImports = setOf(
            "import com.haooz.nexioui.switch.Switch",
            "import com.haooz.nexioui.switchpreference.SwitchPreference",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed in forbiddenImports) {
                        "L${index + 1}: $trimmed (use NexioSwitch / NexioSwitchPreference instead)"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noUpstreamNexioSwitchImports",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun noGlobalKoinLookupInData() {
        val baselineAllowlist = emptySet<String>()

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isDataOrCoreFile(source.relativePath)) continue
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.contains("GlobalContext.get(") ||
                        trimmed.contains("KoinPlatform.getKoin(")
                    ) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noGlobalKoinLookupInData",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    @Test
    fun networkSecurityConfigMustNotHaveDomainConfig() {
        val configFile = locateNetworkSecurityConfigFile()
        assertTrue(
            configFile.isFile,
            "network_security_config.xml not found at ${configFile.absolutePath}",
        )
        val withoutComments = XML_COMMENT_REGEX.replace(configFile.readText(), "")
        assertFalse(
            withoutComments.contains("<domain-config", ignoreCase = true),
            "network_security_config.xml must NOT contain <domain-config> because Ktor CIO TLS " +
                "uses hostname-unaware checkServerTrusted and will fail HTTPS handshakes.",
        )
    }

    @Test
    fun noLegacyKmpAndroidSuffixFiles() {
        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (source.file.name.endsWith(".android.kt")) {
                violations[source.relativePath] = listOf("Legacy KMP suffix '.android.kt' is forbidden")
            }
        }

        assertMatchesBaseline(
            ruleName = "noLegacyKmpAndroidSuffixFiles",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    @Test
    fun noRunBlockingInDataOrCore() {
        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isDataOrCoreFile(source.relativePath)) continue
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (RUN_BLOCKING_REGEX.containsMatchIn(trimmed)) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noRunBlockingInDataOrCore",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    @Test
    fun noSharedPreferencesInDataOrCore() {
        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!isDataOrCoreFile(source.relativePath)) continue
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (SHARED_PREFERENCES_REGEX.containsMatchIn(trimmed)) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "noSharedPreferencesInDataOrCore",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    @Test
    fun noLegacyTopLevelPackages() {
        val packageRoot = File(locateProductionKotlinRoot(), ROOT_PACKAGE_PREFIX.trimEnd('/'))
        assertTrue(
            packageRoot.isDirectory,
            "Expected root package directory at ${packageRoot.absolutePath}",
        )
        val expectedDirs = setOf("core", "feature", "service", "widget")
        val actualDirs = packageRoot.listFiles()
            .orEmpty()
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .map { it.name }
            .toSet()

        val unexpected = (actualDirs - expectedDirs).sorted()
        val missing = (expectedDirs - actualDirs).sorted()
        assertTrue(
            unexpected.isEmpty() && missing.isEmpty(),
            buildString {
                appendLine("Top-level package directories under ${packageRoot.path} must be exactly $expectedDirs.")
                if (unexpected.isNotEmpty()) {
                    appendLine("Unexpected legacy/extra directories: $unexpected")
                }
                if (missing.isNotEmpty()) {
                    appendLine("Missing expected directories: $missing")
                }
            },
        )
    }

    /**
     * Hard CI ceiling against giant monolith files.
     *
     * Soft review guideline is 400–700 lines split by responsibility; 1,200 lines is the hard CI
     * ceiling to prevent giant monoliths without forcing awkward mechanical splits on cohesive files.
     */
    @Test
    fun noGiantKotlinFilesOver1200Lines() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: fail("Unable to locate repository root")
        val sourceRoots = listOf(
            "app/src/main/kotlin",
            "shared/src/commonMain/kotlin",
            "ui-shared/src/commonMain/kotlin",
        )
        val violations = linkedMapOf<String, List<String>>()
        for (rootRel in sourceRoots) {
            val rootDir = File(repoRoot, rootRel)
            if (!rootDir.isDirectory) continue
            rootDir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .sortedBy { it.invariantSeparatorsPath }
                .forEach { file ->
                    val lineCount = file.readLines().size
                    if (lineCount > MAX_PRODUCTION_KOTLIN_LINES) {
                        val rel = file.relativeTo(repoRoot).invariantSeparatorsPath
                        violations[rel] = listOf("$lineCount lines (limit: $MAX_PRODUCTION_KOTLIN_LINES)")
                    }
                }
        }

        assertMatchesBaseline(
            ruleName = "noGiantKotlinFilesOver1200Lines",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    /**
     * KMP 三端纯 Kotlin 边界守卫 #1：`feature/<name>/data/` 禁止新增任何 `android.*` 平台依赖。
     * 存量文件登记在单调递减白名单中，每清理一个文件必须同步移出白名单。
     */
    @Test
    fun featureDataLayerMustNotAddAndroidImports() {
        val baselineAllowlist = setOf(
            "feature/campusmap/data/CampusMapRepository.kt",
            "feature/express/data/ExpressOemSmsGuide.kt",
            "feature/express/data/ExpressSmsReader.kt",
            "feature/portal/data/PortalHttpTransport.kt",
            "feature/portal/data/PortalNativeBinderHttp.kt",
            "feature/settings/data/update/UpdateApkInstaller.kt",
            "feature/settings/data/update/UpdateDownloader.kt",
            "feature/settings/data/update/UpdateTool.kt",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!FEATURE_DATA_REGEX.matches(source.relativePath)) continue
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("import android.")) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "featureDataLayerMustNotAddAndroidImports",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    /**
     * KMP 三端纯 Kotlin 边界守卫 #2：`feature/<name>/data/` 禁止新增 `java.net.HttpURLConnection`（应统一走 Ktor）。
     */
    @Test
    fun featureDataLayerMustNotAddHttpUrlConnection() {
        val baselineAllowlist = setOf(
            "feature/portal/data/PortalHttpTransport.kt",
            "feature/portal/data/PortalNativeBinderHttp.kt",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!FEATURE_DATA_REGEX.matches(source.relativePath)) continue
            val cleaned = stripKotlinComments(source.file.readText())
            val hits = cleaned.lines()
                .mapIndexedNotNull { index, line ->
                    if (line.contains("HttpURLConnection")) {
                        "L${index + 1}: ${line.trim()}"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "featureDataLayerMustNotAddHttpUrlConnection",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    /**
     * KMP 三端纯 Kotlin 边界守卫 #3：`feature/<name>/data/` 禁止新增 `java.io.File`（应统一走 `AppPaths` + `Okio`）。
     */
    @Test
    fun featureDataLayerMustNotAddJavaIoFile() {
        val baselineAllowlist = setOf(
            "feature/bulletin/data/BulletinRepository.kt",
            "feature/campusmap/data/CampusMapRepository.kt",
            "feature/settings/data/update/UpdateApkInstaller.kt",
            "feature/settings/data/update/UpdateDownloader.kt",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (source in productionKotlinFiles()) {
            if (!FEATURE_DATA_REGEX.matches(source.relativePath)) continue
            val hits = source.file.readLines()
                .mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("import java.io.File")) {
                        "L${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            if (hits.isNotEmpty()) {
                violations[source.relativePath] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "featureDataLayerMustNotAddJavaIoFile",
            actualViolations = violations,
            baselineAllowlist = baselineAllowlist,
        )
    }

    /**
     * KMP 三端纯 Kotlin 边界守卫 #4：`:shared` 模块的 `commonMain` 必须 100% 纯跨平台 Kotlin，
     * 严禁任何 `android.*`、`androidx.*`、`java.*`、`javax.*` 导入以及隐形 JVM 专有 API
     *（如无限定 `@Volatile`、`Dispatchers.IO`、`System.currentTimeMillis`、`String.format`、
     * `toByteArray()`、`synchronized`、`Thread`、`::class.java`），确保 Android / iOS / 鸿蒙三端无障碍编译。
     */
    @Test
    fun sharedCommonMainMustStayPureMultiplatformKotlin() {
        val sharedRoot = listOf(
            File("../shared/src/commonMain/kotlin"),
            File("shared/src/commonMain/kotlin"),
        ).firstOrNull { it.isDirectory }
            ?: fail("Could not locate :shared commonMain Kotlin source root.")

        val forbiddenPrefixes = listOf(
            "import android.",
            "import androidx.",
            "import java.",
            "import javax.",
            "import kotlin.jvm.",
        )

        val forbiddenPatterns = listOf(
            "Dispatchers.IO" to Regex("""Dispatchers\s*\.\s*IO\b"""),
            "System.currentTimeMillis/nanoTime/getenv/getProperty" to Regex(
                """\bSystem\s*\.\s*(currentTimeMillis|nanoTime|getenv|getProperty|arraycopy)\b""",
            ),
            "String.format" to Regex("""\bString\s*\.\s*format\s*\("""),
            "string.format(...)" to Regex("""["”][^"\n]*["”]\s*\.\s*format\s*\("""),
            "string.toByteArray()" to Regex(""""[^"\n]*"\s*\.\s*toByteArray\s*\("""),
            "synchronized" to Regex("""(?<![\w.])synchronized\s*\("""),
            "Thread/ThreadLocal" to Regex("""(?<![\w.])(Thread|ThreadLocal)\s*[.(<]"""),
            "::class.java" to Regex("""::\s*class\s*\.\s*java\b"""),
            "java.io/util/net FQN" to Regex("""(?<![\w.])java\s*\.\s*(io|util|net|nio|security|time)\s*\."""),
        )

        val sharedFiles = sharedRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.invariantSeparatorsPath }
            .toList()
        assertTrue(
            sharedFiles.isNotEmpty(),
            "Expected multiplatform Kotlin sources under ${sharedRoot.absolutePath}, found none.",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (file in sharedFiles) {
            val rel = file.relativeTo(sharedRoot).invariantSeparatorsPath.removePrefix(ROOT_PACKAGE_PREFIX)
            val rawText = file.readText()
            val hasKotlinVolatileImport = rawText.lines().any {
                it.trim() == "import kotlin.concurrent.Volatile"
            }
            val cleaned = stripKotlinComments(rawText)
            val hits = mutableListOf<String>()

            cleaned.lines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                val lineNo = index + 1
                if (
                    forbiddenPrefixes.any { trimmed.startsWith(it) } &&
                    trimmed != "import kotlin.jvm.JvmInline"
                ) {
                    hits += "L$lineNo: $trimmed"
                }
                if (trimmed.contains("@Volatile") && !hasKotlinVolatileImport) {
                    hits += "L$lineNo: unqualified @Volatile (use import kotlin.concurrent.Volatile)"
                }
                for ((label, regex) in forbiddenPatterns) {
                    if (regex.containsMatchIn(line)) {
                        hits += "L$lineNo: [$label] $trimmed"
                    }
                }
            }
            if (hits.isNotEmpty()) {
                violations[rel] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "sharedCommonMainMustStayPureMultiplatformKotlin",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    /**
     * KMP 三端纯 Compose 边界守卫 #5：`:ui-shared` 模块的 `commonMain` 必须 100% 跨平台，
     * 严禁 `android.*`、`java.*`、`javax.*`、`LocalContext`、Android `R.` 资源、Material3 与上游 `NexioUI Switch`。
     */
    @Test
    fun uiSharedCommonMainMustStayPureMultiplatformCompose() {
        val uiSharedRoot = listOf(
            File("../ui-shared/src/commonMain/kotlin"),
            File("ui-shared/src/commonMain/kotlin"),
        ).firstOrNull { it.isDirectory }
            ?: fail("Could not locate :ui-shared commonMain Kotlin source root.")

        val forbiddenPrefixes = listOf(
            "import android.",
            "import java.",
            "import javax.",
            "import kotlin.jvm.",
            "import androidx.compose.material3.",
            "import com.wild0408.nanxinshiguang.R",
        )
        val forbiddenExactImports = setOf(
            "import com.haooz.nexioui.switch.Switch",
            "import com.haooz.nexioui.switchpreference.SwitchPreference",
        )
        val forbiddenPatterns = listOf(
            "LocalContext" to Regex("""\bLocalContext\b"""),
            "Dispatchers.IO" to Regex("""Dispatchers\s*\.\s*IO\b"""),
            "System.currentTimeMillis" to Regex("""\bSystem\s*\.\s*(currentTimeMillis|nanoTime)\b"""),
            "String.format" to Regex("""\bString\s*\.\s*format\s*\("""),
            "::class.java" to Regex("""::\s*class\s*\.\s*java\b"""),
        )

        val files = uiSharedRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.invariantSeparatorsPath }
            .toList()
        assertTrue(
            files.isNotEmpty(),
            "Expected multiplatform Compose sources under ${uiSharedRoot.absolutePath}, found none.",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (file in files) {
            val rel = file.relativeTo(uiSharedRoot).invariantSeparatorsPath.removePrefix(ROOT_PACKAGE_PREFIX)
            val cleaned = stripKotlinComments(file.readText())
            val hits = mutableListOf<String>()
            cleaned.lines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                val lineNo = index + 1
                if (
                    (forbiddenPrefixes.any { trimmed.startsWith(it) } || trimmed in forbiddenExactImports) &&
                    trimmed != "import kotlin.jvm.JvmInline"
                ) {
                    hits += "L$lineNo: $trimmed"
                }
                for ((label, regex) in forbiddenPatterns) {
                    if (regex.containsMatchIn(line)) {
                        hits += "L$lineNo: [$label] $trimmed"
                    }
                }
            }
            if (hits.isNotEmpty()) {
                violations[rel] = hits
            }
        }

        assertMatchesBaseline(
            ruleName = "uiSharedCommonMainMustStayPureMultiplatformCompose",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    /**
     * 资源一致性守卫 #6：`:ui-shared/composeResources/drawable` 中的共享矢量图标
     * 必须与 `:app/res/drawable` 同名副本内容一致，防止双端图标漂移。
     */
    @Test
    fun uiSharedComposeResourcesVectorsStayInSyncWithAppRes() {
        val sharedDrawableDir = listOf(
            File("../ui-shared/src/commonMain/composeResources/drawable"),
            File("ui-shared/src/commonMain/composeResources/drawable"),
        ).firstOrNull { it.isDirectory }
            ?: fail("Could not locate :ui-shared composeResources/drawable directory.")
        val appDrawableDir = listOf(
            File("src/main/res/drawable"),
            File("app/src/main/res/drawable"),
        ).firstOrNull { it.isDirectory }
            ?: fail("Could not locate :app res/drawable directory.")

        val sharedVectors = sharedDrawableDir.listFiles { f -> f.isFile && f.extension == "xml" }
            ?.sortedBy { it.name }
            .orEmpty()
        assertTrue(sharedVectors.isNotEmpty(), "Expected shared vector drawables in ${sharedDrawableDir.absolutePath}")

        val mismatches = mutableListOf<String>()
        for (sharedFile in sharedVectors) {
            val appFile = File(appDrawableDir, sharedFile.name)
            if (appFile.isFile) {
                val a = sharedFile.readText().replace("\r\n", "\n").trim()
                val b = appFile.readText().replace("\r\n", "\n").trim()
                if (a != b) {
                    mismatches += "${sharedFile.name}: content drifted between :ui-shared and :app"
                }
            }
        }
        assertTrue(
            mismatches.isEmpty(),
            "Shared vector drawables drifted:\n${mismatches.joinToString("\n")}",
        )
    }

    @Test
    fun hostsUseSharedMainNavigation() {
        val root = listOf(File(".."), File(".")).first { File(it, "settings.gradle.kts").isFile }
        fun source(sourceSet: String, path: String) =
            File(root, "$sourceSet/kotlin/$ROOT_PACKAGE_PREFIX$path.kt").readText()

        val common = "ui-shared/src/commonMain"
        val android = source("app/src/main", "core/navigation/NanxinApp")
        val tabs = source(common, "app/SharedMainTabShell")
        for (host in listOf(android, tabs)) {
            check("MainTabScaffold(" in host && "AdaptiveNavigationBar(" !in host)
        }
        for (host in listOf(
            source("desktopApp/src/jvmMain", "desktop/Main"),
            source("ui-shared/src/iosMain", "MainViewController"),
            source("ohos/src/ohosMain", "OhosMain"),
        )) {
            check("NanxinMultiplatformRoot(" in host)
        }
    }

    /**
     * KMP 多端宿主骨架守卫 #7：确保 Android / Desktop / iOS / HarmonyOS 四端宿主入口、
     * 共享根壳与跨平台桥接契约齐备，且 Android 源码树不含无关 IDE 目录。
     */
    @Test
    fun kmpMultiHostSkeletonsMustRemainIntact() {
        val repoRoot = listOf(File(".."), File("."))
            .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?: fail("Could not locate repository root containing settings.gradle.kts")

        val requiredPaths = listOf(
            // 共享根壳与多平台 UI
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/app/NanxinMultiplatformApp.kt",
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/core/ui/platform/PlatformUiHost.kt",
            // Android KMP 宿主
            "app/src/main/kotlin/com/wild0408/nanxinshiguang/MainActivity.kt",
            "app/src/main/kotlin/com/wild0408/nanxinshiguang/MyApplication.kt",
            "app/src/main/kotlin/com/wild0408/nanxinshiguang/core/host/AndroidHostBootstrap.kt",
            "app/src/main/kotlin/com/wild0408/nanxinshiguang/core/host/AndroidDeepLinkParser.kt",
            // Desktop JVM 宿主
            "desktopApp/src/jvmMain/kotlin/com/wild0408/nanxinshiguang/desktop/Main.kt",
            "desktopApp/src/jvmMain/kotlin/com/wild0408/nanxinshiguang/desktop/DesktopPlatformUiHost.kt",
            // iOS 宿主 + Kotlin/Native iosMain
            "ui-shared/src/iosMain/kotlin/com/wild0408/nanxinshiguang/MainViewController.kt",
            "ui-shared/src/iosMain/kotlin/com/wild0408/nanxinshiguang/core/ui/platform/IosPlatformUiHost.kt",
            "shared/src/iosMain/kotlin/com/wild0408/nanxinshiguang/core/security/PlatformCrypto.ios.kt",
            "shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/core/qr/QrCodeEncoder.kt",
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/core/ui/qr/QrBitmapRenderer.kt",
            "iosApp/project.yml",
            "iosApp/iosApp/iOSApp.swift",
            "iosApp/iosApp/ContentView.swift",
            "iosApp/iosApp/Info.plist",
            "iosApp/iosApp/IosSecurityBridgeRegistration.swift",
            // HarmonyOS NEXT 宿主 + ohos Kotlin/Native 桥接
            "ohosApp/build-profile.json5",
            "ohosApp/AppScope/app.json5",
            "ohosApp/entry/src/main/module.json5",
            "ohosApp/entry/src/main/ets/entryability/EntryAbility.ets",
            "ohosApp/entry/src/main/ets/platform/OhosPlatformBridge.ets",
            "ohosApp/entry/src/main/ets/platform/OhosCryptoBridge.ets",
            "ohosApp/entry/src/main/ets/pages/Index.ets",
            "ohos/settings.gradle.kts",
            "ohos/build.gradle.kts",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/OhosMain.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/platform/Platform.ohos.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/network/HttpClientFactory.ohos.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/ui/components/DesktopScrollBounce.ohos.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/ui/platform/OhosPlatformUiHost.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/ui/platform/PlatformUiHost.ohos.kt",
            "ohos/src/ohosMain/kotlin/com/wild0408/nanxinshiguang/core/ui/qr/QrBitmapRenderer.ohos.kt",
        )
        val missing = requiredPaths.filterNot { File(repoRoot, it).isFile }
        assertTrue(
            missing.isEmpty(),
            "Missing required KMP multi-host skeleton files:\n${missing.joinToString("\n")}",
        )

        val iosEntry = stripKotlinComments(File(repoRoot, "iosApp/iosApp/iOSApp.swift").readText())
        val registerIndex = iosEntry.indexOf("IosSecurityBridgeRegistration.register()")
        val initIndex = iosEntry.indexOf("MainViewControllerKt.initializeIosPlatform")
        assertTrue(
            registerIndex >= 0 && initIndex >= 0 && registerIndex < initIndex,
            "iOS host must register the CryptoKit security bridge before initializeIosPlatform(...).",
        )

        val strayVscodeDir = File(repoRoot, "app/src/main/kotlin/com/wild0408/nanxinshiguang/.vscode")
        assertFalse(
            strayVscodeDir.exists(),
            "Found stray .vscode directory inside Android Kotlin source root: ${strayVscodeDir.absolutePath}",
        )
    }

    /**
     * KMP 多端桥接纯净性守卫 #8：iOS 与鸿蒙原生桥接源码禁止引入 Android / JVM 标准库依赖。
     */
    @Test
    fun iosAndOhosBridgeSourcesMustStayFreeOfAndroidAndJvmImports() {
        val repoRoot = listOf(File(".."), File("."))
            .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?: fail("Could not locate repository root containing settings.gradle.kts")

        val bridgeRoots = listOf(
            File(repoRoot, "shared/src/iosMain/kotlin"),
            File(repoRoot, "ui-shared/src/iosMain/kotlin"),
            File(repoRoot, "ohos/src/ohosMain/kotlin"),
        )
        val forbiddenPrefixes = listOf(
            "import android.",
            "import java.",
            "import javax.",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (root in bridgeRoots) {
            assertTrue(root.isDirectory, "Expected bridge root directory: ${root.absolutePath}")
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .sortedBy { it.invariantSeparatorsPath }
                .forEach { file ->
                    val cleaned = stripKotlinComments(file.readText())
                    val hits = cleaned.lines().mapIndexedNotNull { idx, line ->
                        val trimmed = line.trim()
                        if (forbiddenPrefixes.any { trimmed.startsWith(it) }) {
                            "L${idx + 1}: $trimmed"
                        } else {
                            null
                        }
                    }
                    if (hits.isNotEmpty()) {
                        violations[file.relativeTo(repoRoot).invariantSeparatorsPath] = hits
                    }
                }
        }

        assertMatchesBaseline(
            ruleName = "iosAndOhosBridgeSourcesMustStayFreeOfAndroidAndJvmImports",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    /**
     * 统一多端设计系统单一真相源守卫：
     * - NexioUI 与 SoftGlass 必须统一内联在根目录 `third_party/{nexioui,softglass}` 并通过本地 Gradle 模块接入；
     * - 严禁在 `settings.gradle.kts` 重新引入远程 `jitpack.io` / `HaoZai000/NexioUI/maven-repo` 坐标；
     * - 严禁在 `ohos/third_party` 维护重复的副本目录。
     */
    @Test
    fun unifiedThirdPartyDesignSystemMustStayLocalAndSingleSource() {
        val repoRoot = listOf(File(".."), File("."))
            .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?: fail("Could not locate repository root containing settings.gradle.kts")

        assertTrue(
            File(repoRoot, "third_party/softglass/build.gradle.kts").isFile,
            "Missing unified local SoftGlass module: third_party/softglass/build.gradle.kts",
        )
        assertTrue(
            File(repoRoot, "third_party/nexioui/build.gradle.kts").isFile,
            "Missing unified local NexioUI module: third_party/nexioui/build.gradle.kts",
        )
        assertFalse(
            File(repoRoot, "ohos/third_party").exists(),
            "Duplicate ohos/third_party directory must not exist; ohos/build.gradle.kts must share root third_party/.",
        )

        val settingsText = File(repoRoot, "settings.gradle.kts").readText()
        assertTrue(
            settingsText.contains("""include(":third_party:softglass")""") &&
                settingsText.contains("""include(":third_party:nexioui")"""),
            "settings.gradle.kts must include :third_party:softglass and :third_party:nexioui.",
        )
        assertFalse(
            settingsText.contains("jitpack.io") || settingsText.contains("HaoZai000/NexioUI"),
            "settings.gradle.kts must not declare remote NexioUI/SoftGlass Maven repositories.",
        )
    }

    /**
     * NexioUI 组件与 SoftGlass G2 圆角规范守卫（对齐 NexioUI AGENT.md §14 红线）：
     * - 业务 UI 页面严禁使用 `androidx.compose.foundation.shape.RoundedCornerShape` / `CircleShape`（统一使用 SoftGlass G2 `ContinuousRoundedRectangle` / `ContinuousCapsule`）；
     * - 业务 UI 页面严禁使用原始 `BasicText`（统一使用 `NexioText`）。
     */
    @Test
    fun nexioUiPagesMustUseSoftGlassG2ShapesAndNexioText() {
        val repoRoot = listOf(File(".."), File("."))
            .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?: fail("Could not locate repository root containing settings.gradle.kts")

        val allowedFiles = setOf(
            // HWUI 熔融胶囊规避封装，显式保留 CircleShape
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/core/ui/components/FloatingGlassPillButton.kt",
        )
        val uiRoots = listOf(
            File(repoRoot, "ui-shared/src/commonMain/kotlin"),
            File(repoRoot, "app/src/main/kotlin"),
        )
        val forbiddenImports = listOf(
            "import androidx.compose.foundation.shape.RoundedCornerShape",
            "import androidx.compose.foundation.shape.CircleShape",
            "import androidx.compose.foundation.text.BasicText",
        )

        val violations = linkedMapOf<String, List<String>>()
        for (root in uiRoots) {
            if (!root.isDirectory) continue
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .sortedBy { it.invariantSeparatorsPath }
                .forEach { file ->
                    val rel = file.relativeTo(repoRoot).invariantSeparatorsPath
                    if (rel in allowedFiles) return@forEach
                    val hits = file.readLines().mapIndexedNotNull { idx, line ->
                        val trimmed = line.trim()
                        if (forbiddenImports.any { trimmed == it }) "L${idx + 1}: $trimmed" else null
                    }
                    if (hits.isNotEmpty()) {
                        violations[rel] = hits
                    }
                }
        }

        assertMatchesBaseline(
            ruleName = "nexioUiPagesMustUseSoftGlassG2ShapesAndNexioText",
            actualViolations = violations,
            baselineAllowlist = emptySet(),
        )
    }

    private data class SourceFile(
        val relativePath: String,
        val file: File,
    )

    private fun productionKotlinFiles(): List<SourceFile> {
        val root = locateProductionKotlinRoot()
        val files = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { file ->
                val rawRelative = file.relativeTo(root).invariantSeparatorsPath
                val normalized = rawRelative.removePrefix(ROOT_PACKAGE_PREFIX)
                SourceFile(relativePath = normalized, file = file)
            }
            .sortedBy { it.relativePath }
            .toList()
        assertTrue(
            files.isNotEmpty(),
            "Expected production Kotlin sources under ${root.absolutePath}, found none.",
        )
        return files
    }

    private fun locateProductionKotlinRoot(): File {
        val candidates = listOf(
            File("src/main/kotlin"),
            File("app/src/main/kotlin"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: fail(
                "Could not locate production Kotlin source root. Checked: " +
                    candidates.joinToString { it.absolutePath },
            )
    }

    private fun locateNetworkSecurityConfigFile(): File {
        val candidates = listOf(
            File("src/main/res/xml/network_security_config.xml"),
            File("app/src/main/res/xml/network_security_config.xml"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: fail(
                "Could not locate network_security_config.xml. Checked: " +
                    candidates.joinToString { it.absolutePath },
            )
    }

    private fun isUiLayerFile(relativePath: String): Boolean {
        return relativePath.startsWith("ui/") ||
            relativePath.startsWith("core/ui/") ||
            relativePath.startsWith("core/navigation/") ||
            FEATURE_UI_REGEX.matches(relativePath)
    }

    private fun isUiNonViewModelFile(relativePath: String): Boolean {
        if (!isUiLayerFile(relativePath)) return false
        if (relativePath.startsWith("ui/viewmodel/")) return false
        if (relativePath.contains("/viewmodel/")) return false
        if (relativePath.endsWith("ViewModel.kt")) return false
        return true
    }

    private fun isDataOrCoreInfraFile(relativePath: String): Boolean {
        return relativePath.startsWith("data/") ||
            FEATURE_DATA_REGEX.matches(relativePath) ||
            relativePath.startsWith("core/network/") ||
            relativePath.startsWith("core/storage/") ||
            relativePath.startsWith("core/sync/") ||
            relativePath.startsWith("core/account/") ||
            relativePath.startsWith("core/di/")
    }

    private fun isToolOrCoreNonUiFile(relativePath: String): Boolean {
        return relativePath.startsWith("tool/") ||
            relativePath.startsWith("core/common/") ||
            relativePath.startsWith("core/network/") ||
            relativePath.startsWith("core/storage/") ||
            relativePath.startsWith("core/sync/") ||
            relativePath.startsWith("core/account/") ||
            relativePath.startsWith("core/platform/")
    }

    private fun isDataOrCoreFile(relativePath: String): Boolean {
        return relativePath.startsWith("data/") ||
            relativePath.startsWith("core/") ||
            FEATURE_DATA_REGEX.matches(relativePath)
    }

    private fun findForbiddenUiKoinInjects(sourceText: String): List<String> {
        val cleaned = stripKotlinComments(sourceText)
        val hits = mutableListOf<String>()
        cleaned.lines().forEachIndexed { index, line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("import ") || !trimmed.contains("koinInject")) {
                return@forEachIndexed
            }
            val matchedTypes = mutableListOf<String>()
            KOIN_INJECT_GENERIC_REGEX.findAll(trimmed).forEach { match ->
                matchedTypes += simpleTypeName(match.groupValues[1])
            }
            KOIN_INJECT_TYPED_DECL_REGEX.findAll(trimmed).forEach { match ->
                matchedTypes += simpleTypeName(match.groupValues[1])
            }
            val forbidden = matchedTypes.filter { FORBIDDEN_UI_INJECT_TYPE_REGEX.matches(it) }
            if (forbidden.isNotEmpty()) {
                hits += "L${index + 1} (${forbidden.distinct().joinToString()}): $trimmed"
            }
        }
        return hits
    }

    private fun simpleTypeName(rawType: String): String {
        return rawType.trim().removeSuffix("?").substringAfterLast('.')
    }

    private fun stripKotlinComments(source: String): String {
        val withoutBlockComments = BLOCK_COMMENT_REGEX.replace(source) { match ->
            match.value.map { ch -> if (ch == '\n') '\n' else ' ' }.joinToString("")
        }
        return withoutBlockComments.lines().joinToString("\n") { line ->
            val idx = findLineCommentStart(line)
            if (idx >= 0) line.substring(0, idx) else line
        }
    }

    private fun findLineCommentStart(line: String): Int {
        var inString = false
        var escaped = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                if (ch == '"') {
                    inString = true
                } else if (ch == '/' && i + 1 < line.length && line[i + 1] == '/') {
                    return i
                }
            }
            i++
        }
        return -1
    }

    private fun assertMatchesBaseline(
        ruleName: String,
        actualViolations: Map<String, List<String>>,
        baselineAllowlist: Set<String>,
    ) {
        val unexpected = (actualViolations.keys - baselineAllowlist).sorted()
        val stale = (baselineAllowlist - actualViolations.keys).sorted()

        if (unexpected.isEmpty() && stale.isEmpty()) return

        val message = buildString {
            appendLine("Architecture boundary rule '$ruleName' failed.")
            if (unexpected.isNotEmpty()) {
                appendLine()
                appendLine("New violations (${unexpected.size}) not in baseline allowlist:")
                for (path in unexpected) {
                    appendLine("  - $path")
                    actualViolations[path].orEmpty().forEach { detail ->
                        appendLine("      $detail")
                    }
                }
            }
            if (stale.isNotEmpty()) {
                appendLine()
                appendLine(
                    "Stale baseline entries (${stale.size}) — please remove these fixed files from the allowlist:",
                )
                for (path in stale) {
                    appendLine("  - $path")
                }
            }
        }
        fail(message)
    }

    @Test
    fun versionFilesMustMatchGradleProperties() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Unable to locate repository root")
        val gradleProps = File(repoRoot, "gradle.properties").readText()
        val expectedName = Regex("""^nanxin\.versionName=(.+)$""", RegexOption.MULTILINE)
            .find(gradleProps)?.groupValues?.get(1)?.trim()
            ?: error("gradle.properties missing nanxin.versionName")
        val expectedCode = Regex("""^nanxin\.versionCode=(\d+)$""", RegexOption.MULTILINE)
            .find(gradleProps)?.groupValues?.get(1)?.trim()
            ?: error("gradle.properties missing nanxin.versionCode")

        val iosConfig = File(repoRoot, "iosApp/Configuration/Config.xcconfig").readText()
        val iosName = Regex("""^APP_VERSION\s*=\s*(.+)$""", RegexOption.MULTILINE)
            .find(iosConfig)?.groupValues?.get(1)?.trim()
        val iosCode = Regex("""^APP_BUILD\s*=\s*(\d+)$""", RegexOption.MULTILINE)
            .find(iosConfig)?.groupValues?.get(1)?.trim()
        if (iosName != expectedName || iosCode != expectedCode) {
            fail("iOS Config.xcconfig ($iosName/$iosCode) drifted from gradle.properties ($expectedName/$expectedCode). Run `python tools/sync_version.py`.")
        }

        val ohosJson = File(repoRoot, "ohosApp/AppScope/app.json5").readText()
        val ohosName = Regex(""""versionName"\s*:\s*"([^"]+)"""").find(ohosJson)?.groupValues?.get(1)
        val ohosCode = Regex(""""versionCode"\s*:\s*(\d+)""").find(ohosJson)?.groupValues?.get(1)
        if (ohosName != expectedName || ohosCode != expectedCode) {
            fail("HarmonyOS app.json5 ($ohosName/$ohosCode) drifted from gradle.properties ($expectedName/$expectedCode). Run `python tools/sync_version.py`.")
        }
    }

    @Test
    fun noDuplicatedSharedProtocolsInApp() {
        val root = locateProductionKotlinRoot()
        val forbiddenPaths = listOf(
            "com/wild0408/nanxinshiguang/feature/bulletin/data/BulletinClient.kt",
            "com/wild0408/nanxinshiguang/feature/bulletin/data/BulletinParser.kt",
            "com/wild0408/nanxinshiguang/feature/library/data/LibraryPublicClient.kt",
            "com/wild0408/nanxinshiguang/feature/portal/data/PortalQrHelper.kt",
            "com/wild0408/nanxinshiguang/core/network/VpnEndpointParser.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/Ipv4Tcp.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/TunnelFrame.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/TunnelConnection.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/TunnelMultiplexer.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/TunnelTcpConnection.kt",
            "com/wild0408/nanxinshiguang/core/network/tunnel/TunnelProxyServer.kt",
        )
        val reappeared = forbiddenPaths.filter { File(root, it).exists() }
        if (reappeared.isNotEmpty()) {
            fail("Previously deduplicated shared protocol files reappeared in app/: ${reappeared.joinToString()}")
        }
    }

    @Test
    fun uiSharedAppFilesMustStayModular() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Unable to locate repository root")
        val appDir = File(repoRoot, "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/app")
        assertTrue(appDir.isDirectory, "Missing ui-shared app dir: ${appDir.absolutePath}")
        val maxLines = 650
        val oversized = appDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(appDir).path.replace('\\', '/') to it.readLines().size }
            .filter { (_, lines) -> lines > maxLines }
            .toList()
        if (oversized.isNotEmpty()) {
            val detail = oversized.joinToString { (name, lines) -> "$name ($lines > $maxLines)" }
            fail("ui-shared app layer files exceeded modular size limit: $detail")
        }
    }

    @Test
    fun sharedAndUiSharedFeaturesMustStayAligned() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Unable to locate repository root")
        val sharedFeatures = File(repoRoot, "shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/feature")
            .listFiles().orEmpty().filter { it.isDirectory }.map { it.name }.toSet()
        val uiSharedFeatures = File(repoRoot, "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/feature")
            .listFiles().orEmpty().filter { it.isDirectory }.map { it.name }.toSet()
        if (sharedFeatures != uiSharedFeatures) {
            fail(
                "shared/feature and ui-shared/feature domain directories drifted: " +
                    "onlyInShared=${sharedFeatures - uiSharedFeatures}, onlyInUiShared=${uiSharedFeatures - sharedFeatures}",
            )
        }
    }

    @Test
    fun noEmptySourceDirectories() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Unable to locate repository root")
        val roots = listOf("app/src", "shared/src", "ui-shared/src", "desktopApp/src", "ohos/src")
            .map { File(repoRoot, it) }
            .filter { it.isDirectory }
        val emptyDirs = roots.flatMap { root ->
            root.walkTopDown()
                .filter { it.isDirectory && it.listFiles().isNullOrEmpty() }
                .map { it.relativeTo(repoRoot).path.replace('\\', '/') }
                .toList()
        }
        if (emptyDirs.isNotEmpty()) {
            fail("Empty source directories found (remove leftover folders): ${emptyDirs.joinToString()}")
        }
    }

    /**
     * KMP 统一 ViewModel 守卫：已收敛到 `:ui-shared` 官方 KMP `androidx.lifecycle.ViewModel` 基类的
     * 6 个 Android 业务 ViewModel 必须直接继承对应 `Shared*ViewModel`，防止回退为重复样板实现。
     */
    @Test
    fun sharedFeatureViewModelsMustBackAndroidViewModels() {
        val root = locateProductionKotlinRoot()
        val expectedBases = mapOf(
            "com/wild0408/nanxinshiguang/feature/bus/ui/BusMapViewModel.kt" to "SharedBusMapViewModel",
            "com/wild0408/nanxinshiguang/feature/classroom/ui/FreeClassroomViewModel.kt" to "SharedFreeClassroomViewModel",
            "com/wild0408/nanxinshiguang/feature/library/ui/LibraryViewModel.kt" to "SharedLibraryViewModel",
            "com/wild0408/nanxinshiguang/feature/bulletin/ui/BulletinViewModel.kt" to "SharedBulletinViewModel",
            "com/wild0408/nanxinshiguang/feature/bulletin/ui/BulletinDetailViewModel.kt" to "SharedBulletinDetailViewModel",
            "com/wild0408/nanxinshiguang/feature/campusmap/ui/CampusMapViewModel.kt" to "SharedCampusMapViewModel",
            "com/wild0408/nanxinshiguang/feature/electricity/ui/ElectricityViewModel.kt" to "SharedElectricityViewModel",
            "com/wild0408/nanxinshiguang/feature/express/ui/ExpressViewModel.kt" to "SharedExpressViewModel",
            "com/wild0408/nanxinshiguang/feature/campuscard/ui/CampusCardViewModel.kt" to "SharedCampusCardViewModel",
        )
        val regressions = mutableListOf<String>()
        for ((relPath, expectedBase) in expectedBases) {
            val file = File(root, relPath)
            assertTrue(file.isFile, "Missing Android ViewModel: ${file.absolutePath}")
            val text = stripKotlinComments(file.readText())
            if (!text.contains(": $expectedBase")) {
                regressions += "$relPath must inherit from $expectedBase"
            }
        }
        assertTrue(
            regressions.isEmpty(),
            "Android ViewModel base-class convergence regressed:\n${regressions.joinToString("\n")}",
        )
    }

    /**
     * 成熟 KMP 工程骨架守卫：`build-logic/` 约定插件、纯 Kotlin `MultiplatformAppGraph`、
     * 共享 `SharedFeatureViewModels` 与 `@Serializable SharedRoute` + `DestinationRouteBridge` 必须保持完整。
     */
    @Test
    fun kmpArchitectureInfrastructureMustRemainIntact() {
        val repoRoot = generateSequence(File(".").canonicalFile) { it.parentFile }
            .firstOrNull { File(it, "gradle.properties").isFile && File(it, "settings.gradle.kts").isFile }
            ?: fail("Unable to locate repository root")

        val requiredFiles = listOf(
            "build-logic/settings.gradle.kts",
            "build-logic/build.gradle.kts",
            "build-logic/src/main/kotlin/NanxinKmpLibraryConventionPlugin.kt",
            "build-logic/src/main/kotlin/NanxinCmpLibraryConventionPlugin.kt",
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/app/MultiplatformAppGraph.kt",
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/core/ui/viewmodel/SharedFeatureViewModels.kt",
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/app/SharedRoute.kt",
            "app/src/main/kotlin/com/wild0408/nanxinshiguang/core/navigation/DestinationRouteBridge.kt",
        )
        val missing = requiredFiles.filterNot { File(repoRoot, it).isFile }
        assertTrue(
            missing.isEmpty(),
            "Missing core KMP architecture infrastructure files:\n${missing.joinToString("\n")}",
        )

        val settingsText = File(repoRoot, "settings.gradle.kts").readText()
        assertTrue(
            settingsText.contains("""includeBuild("build-logic")"""),
            "settings.gradle.kts must includeBuild(\"build-logic\") for Gradle convention plugins.",
        )

        val sharedRouteText = File(
            repoRoot,
            "ui-shared/src/commonMain/kotlin/com/wild0408/nanxinshiguang/app/SharedRoute.kt",
        ).readText()
        assertTrue(
            sharedRouteText.contains("@Serializable") && sharedRouteText.contains("sealed interface SharedRoute"),
            "SharedRoute must remain a public @Serializable sealed interface.",
        )
    }

    companion object {
        private const val MAX_PRODUCTION_KOTLIN_LINES = 1200
        private const val ROOT_PACKAGE_PREFIX = "com/wild0408/nanxinshiguang/"
        private val FEATURE_UI_REGEX = Regex("""^feature/[^/]+/ui/.*""")
        private val FEATURE_DATA_REGEX = Regex("""^feature/[^/]+/data/.*""")
        private val KOIN_INJECT_GENERIC_REGEX = Regex("""\bkoinInject\s*<\s*([A-Za-z0-9_.?]+)\s*>""")
        private val KOIN_INJECT_TYPED_DECL_REGEX = Regex(""":\s*([A-Za-z0-9_.?]+)\s*=\s*koinInject\b""")
        private val FORBIDDEN_UI_INJECT_TYPE_REGEX = Regex(
            """(.*(?:Repository|Api|Client|Gateway|Detector|Database|Dao)|PortalSession|OnboardingBackgroundSyncer)$""",
        )
        private val X509_TRUST_MANAGER_REGEX = Regex("""\bX509TrustManager\b""")
        private val ANDROID_UTIL_LOG_IMPORT_REGEX = Regex("""^import\s+android\.util\.Log\b""")
        private val RUN_BLOCKING_REGEX = Regex("""\brunBlocking\b""")
        private val SHARED_PREFERENCES_REGEX = Regex("""\b(?:SharedPreferences|getSharedPreferences)\b""")
        private val BLOCK_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
        private val XML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    }
}

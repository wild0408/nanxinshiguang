param(
    [ValidateSet("debug", "release")]
    [string]$Mode = "debug",
    [ValidateSet("all", "arm64", "x64")]
    [string]$Abi = "arm64",
    [switch]$KeepSymbols,
    [switch]$SkipSign,
    [switch]$SkipKotlin,
    [switch]$AssembleApp,
    [string]$KeystoreFile = "",
    [string]$KeyAlias = "",
    [string]$KeyPassword = "",
    [string]$CertFile = "",
    [string]$ProfileFile = ""
)

# One-click build for HarmonyOS NEXT unsigned / test-signed HAP.
# Requires HarmonyOS Command Line Tools (SDK, hvigor, ohpm, hap-sign-tool).
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$tools = if ($env:OHOS_SDK_HOME) {
    $p = $env:OHOS_SDK_HOME
    while ($p -and (Split-Path -Leaf $p) -ine "command-line-tools") {
        $p = Split-Path -Parent $p
    }
    if ($p) { $p } else { "D:\SDK\HarmonyOS\command-line-tools" }
} else {
    "D:\SDK\HarmonyOS\command-line-tools"
}
if (-not (Test-Path "$tools\bin\hvigorw.bat")) {
    throw "HarmonyOS Command Line Tools not found: $tools (set OHOS_SDK_HOME or install to default path)."
}

$env:OHOS_SDK_HOME = "$tools\sdk\default\openharmony"
$env:DEVECO_SDK_HOME = "$tools\sdk"
$env:PATH = "$tools\bin;$tools\tool\node;$tools\sdk\default\openharmony\toolchains;$env:PATH"

$modeCap = if ($Mode -eq "release") { "Release" } else { "Debug" }
$buildMode = $Mode
$abiLabel = if ($Abi -eq "all") { "universal" } else { $Abi }
$abiFilters = switch ($Abi) {
    "all" { @("arm64-v8a", "x86_64") }
    "arm64" { @("arm64-v8a") }
    "x64" { @("x86_64") }
}

$hasCustomSign = $KeystoreFile -and $KeyAlias -and $KeyPassword -and $CertFile -and $ProfileFile
if ($hasCustomSign) {
    $KeystoreFile = (Resolve-Path $KeystoreFile).Path
    $CertFile = (Resolve-Path $CertFile).Path
    $ProfileFile = (Resolve-Path $ProfileFile).Path
}

if (-not $SkipKotlin) {
    # Clean stale symbol symlinks left by prior hvigor assembleApp runs so Gradle copy never fails.
    Remove-Item -Recurse -Force "$root\ohosApp\build\outputs\default\symbol", "$root\ohosApp\entry\build\default\outputs\default\symbol" -ErrorAction SilentlyContinue
    Write-Host "[1/4] Link and publish libkn.so ($Abi) + Compose resources ..."
    & "$PSScriptRoot\gradlew.bat" -p "$PSScriptRoot" "-PohosAbi=$Abi" "publish${modeCap}BinariesToHarmonyApp" --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle publish failed" }

    # Strip only staged copies. Gradle link outputs retain symbols for debugging.
    if (-not $KeepSymbols) {
        $strip = "$env:OHOS_SDK_HOME\native\llvm\bin\llvm-strip.exe"
        foreach ($arch in $abiFilters) {
            $library = "$root\ohosApp\entry\libs\$arch\libkn.so"
            $before = (Get-Item -LiteralPath $library).Length
            & $strip --strip-unneeded $library
            if ($LASTEXITCODE -ne 0) { throw "llvm-strip failed for $arch" }
            Write-Host "$arch libkn.so: $before -> $((Get-Item -LiteralPath $library).Length) bytes"
        }
    }
} else {
    Write-Host "[1/4] Skipping Kotlin/Native build (-SkipKotlin) ..."
}

Write-Host "[2/4] Install OHPM dependencies ..."
Push-Location "$root\ohosApp"
$profilePath = Join-Path $root "ohosApp\entry\build-profile.json5"
$profileOriginal = [System.IO.File]::ReadAllText($profilePath)
try {
    & "$tools\bin\ohpm.bat" install --all
    if ($LASTEXITCODE -ne 0) { throw "ohpm install failed" }

    $filtersJson = ($abiFilters | ForEach-Object { '        "' + $_ + '"' }) -join "`n"
    $replacement = '"abiFilters": [' + "`n" + $filtersJson + "`n      ]"
    $profilePatched = [regex]::Replace($profileOriginal, '"abiFilters"\s*:\s*\[[^\]]*\]', $replacement)
    if ($Abi -ne "all") {
        # abiFilters only controls CMake. Also filter transitive libraries from HARs.
        $excluded = if ($Abi -eq "arm64") { "x86_64" } else { "arm64-v8a" }
        $filter = '"nativeLib": {"filter":{"excludes":["**/' + $excluded + '/*.so"]}},'
        $profilePatched = $profilePatched.Replace('"externalNativeOptions":', $filter + '"externalNativeOptions":')
    }
    [System.IO.File]::WriteAllText($profilePath, $profilePatched, (New-Object System.Text.UTF8Encoding($false)))

    Write-Host "[3/4] Build HAP with hvigor ($Mode, $Abi) ..."
    & "$tools\bin\hvigorw.bat" assembleHap --mode module -p product=default -p module=entry@default -p "buildMode=$buildMode" --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "hvigor assembleHap failed" }

    $unsigned = Join-Path $root "ohosApp\entry\build\default\outputs\default\entry-default-unsigned.hap"
    if (-not (Test-Path $unsigned)) {
        throw "HAP output not found: $unsigned"
    }
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($unsigned)
    try {
        foreach ($arch in $abiFilters) {
            foreach ($name in @("libentry.so", "libkn.so", "libskikobridge.so", "libc++_shared.so")) {
                $entry = $archive.GetEntry("libs/$arch/$name")
                if (-not $entry -or $entry.Length -eq 0) { throw "Missing native library: $arch/$name" }
                Write-Host "$arch/$name bytes: $($entry.Length) -> $($entry.CompressedLength)"
            }
        }
        foreach ($entry in $archive.Entries) {
            if ($entry.FullName -match '^libs/([^/]+)/.+[.]so$' -and $Matches[1] -notin $abiFilters) {
                throw "Unexpected ABI: $($entry.FullName)"
            }
        }
    } finally {
        $archive.Dispose()
    }
    $outDir = Join-Path $root "build\harmony"
    New-Item -ItemType Directory -Force -Path $outDir | Out-Null
    $appJson = Get-Content (Join-Path $root "ohosApp\AppScope\app.json5") -Raw
    $ohosVersion = if ($appJson -match '"versionName"\s*:\s*"([^"]+)"') { $Matches[1] } else { "2.19.0" }
    $baseName = "nanxinshiguang-v$ohosVersion-harmonyos-$abiLabel-$Mode"
    if ($KeepSymbols) { $baseName += "-symbols" }
    Copy-Item -Force $unsigned (Join-Path $outDir "$baseName-unsigned.hap")

    if (-not $SkipSign) {
        if ($hasCustomSign) {
            Write-Host "[4/4] Sign HAP with provided HarmonyOS certificate & profile ..."
            $lib = "$tools\sdk\default\openharmony\toolchains\lib"
            $signTool = "$lib\hap-sign-tool.jar"
            $env:JAVA_TOOL_OPTIONS = "-Duser.language=en"
            $signed = Join-Path $outDir "$baseName-signed.hap"
            & java -jar $signTool sign-app -mode localSign -keyAlias $KeyAlias -keyPwd $KeyPassword `
                -appCertFile (Resolve-Path $CertFile).Path -profileFile (Resolve-Path $ProfileFile).Path -inFile $unsigned `
                -signAlg SHA256withECDSA -keystoreFile (Resolve-Path $KeystoreFile).Path -keystorePwd $KeyPassword -outFile $signed `
                -compatibleVersion 17 -signCode 1
            if ($LASTEXITCODE -ne 0) { throw "sign-app failed" }
            Write-Host "Signed HAP: $signed"

            if ($AssembleApp) {
                Write-Host "[4/4+] Assemble and sign APP pack for Huawei AGC ..."
                & "$tools\bin\hvigorw.bat" assembleApp --mode project -p product=default -p "buildMode=$buildMode" --no-daemon
                if ($LASTEXITCODE -ne 0) { throw "hvigor assembleApp failed" }
                $appUnsigned = Get-ChildItem (Join-Path $root "ohosApp\build\outputs\default") -Filter "*-unsigned.app" -ErrorAction SilentlyContinue | Select-Object -First 1
                if (-not $appUnsigned) { throw "Unsigned .app output not found" }
                $appRepacked = Join-Path $outDir "$baseName-unsigned.app"
                $appOut = Join-Path $outDir "$baseName-signed.app"
                Copy-Item -Force $appUnsigned.FullName $appRepacked
                $appZip = [System.IO.Compression.ZipFile]::Open($appRepacked, [System.IO.Compression.ZipArchiveMode]::Update)
                try {
                    $oldHap = $appZip.GetEntry("entry-default.hap")
                    if ($oldHap) { $oldHap.Delete() }
                    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                        $appZip,
                        $signed,
                        "entry-default.hap",
                        [System.IO.Compression.CompressionLevel]::Optimal
                    ) | Out-Null
                } finally {
                    $appZip.Dispose()
                }
                & java -jar $signTool sign-app -mode localSign -keyAlias $KeyAlias -keyPwd $KeyPassword `
                    -appCertFile $CertFile -profileFile $ProfileFile -inFile $appRepacked -inForm zip `
                    -signAlg SHA256withECDSA -keystoreFile $KeystoreFile -keystorePwd $KeyPassword -outFile $appOut `
                    -signCode 0
                if ($LASTEXITCODE -ne 0) { throw "sign-app (.app) failed" }
                Remove-Item $appRepacked -ErrorAction SilentlyContinue
                Write-Host "Signed APP: $appOut"
            }
        } else {
            Write-Host "[4/4] Sign HAP with OpenHarmony test profile ..."
            $lib = "$tools\sdk\default\openharmony\toolchains\lib"
            $signTool = "$lib\hap-sign-tool.jar"
            $work = Join-Path $env:TEMP "nanxin-ohos-sign"
            New-Item -ItemType Directory -Force -Path $work | Out-Null
            $env:JAVA_TOOL_OPTIONS = "-Duser.language=en"
            $profileJson = Join-Path $work "profile.json"
            $p12 = "$lib\OpenHarmony.p12"
            $keyPwd = "123456"

            & keytool -exportcert -rfc -alias "openharmony application root ca" -keystore $p12 -storepass $keyPwd -file "$work\root-ca.cer" | Out-Null
            & keytool -exportcert -rfc -alias "openharmony application ca" -keystore $p12 -storepass $keyPwd -file "$work\sub-ca.cer" | Out-Null

            $template = Get-Content "$lib\UnsgnedReleasedProfileTemplate.json" -Raw | ConvertFrom-Json
            $leaf = $template.'bundle-info'.'distribution-certificate'.Trim()
            $chain = $leaf + "`n" + (Get-Content "$work\sub-ca.cer" -Raw).Trim() + "`n" + (Get-Content "$work\root-ca.cer" -Raw).Trim() + "`n"
            Set-Content -Path "$work\app-cert-chain.cer" -Value $chain -Encoding ASCII

            $template.'bundle-info'.'bundle-name' = "com.wild0408.nanxinshiguang"
            $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
            $template.validity.'not-before' = $now - 3600
            $template.validity.'not-after' = $now + 31536000 * 2
            $template.uuid = [guid]::NewGuid().ToString()
            $template | ConvertTo-Json -Depth 20 | Set-Content -Encoding UTF8 $profileJson

            & java -jar $signTool sign-profile -mode localSign -keyAlias "openharmony application profile release" -keyPwd $keyPwd `
                -profileCertFile "$lib\OpenHarmonyProfileRelease.pem" -inFile $profileJson -signAlg SHA256withECDSA `
                -keystoreFile $p12 -keystorePwd $keyPwd -outFile "$work\profile.p7b" | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "sign-profile failed" }

            $signed = Join-Path $outDir "$baseName-signed-test.hap"
            & java -jar $signTool sign-app -mode localSign -keyAlias "openharmony application release" -keyPwd $keyPwd `
                -appCertFile "$work\app-cert-chain.cer" -profileFile "$work\profile.p7b" -inFile $unsigned `
                -signAlg SHA256withECDSA -keystoreFile $p12 -keystorePwd $keyPwd -outFile $signed `
                -compatibleVersion 17 -signCode 1 | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "sign-app failed" }
            Write-Host "Signed HAP: $signed"
        }
    }
    Get-ChildItem $outDir | Select-Object Name, Length
} finally {
    [System.IO.File]::WriteAllText($profilePath, $profileOriginal, (New-Object System.Text.UTF8Encoding($false)))
    Pop-Location
}

param(
    [ValidateSet("debug", "release")]
    [string]$Mode = "debug",
    [switch]$SkipSign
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

Write-Host "[1/4] Link and publish libkn.so (arm64-v8a + x86_64) + Compose resources ..."
& "$PSScriptRoot\gradlew.bat" -p "$PSScriptRoot" "publish${modeCap}BinariesToHarmonyApp" --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle publish failed" }

Write-Host "[2/4] Install OHPM dependencies ..."
Push-Location "$root\ohosApp"
try {
    & "$tools\bin\ohpm.bat" install --all
    if ($LASTEXITCODE -ne 0) { throw "ohpm install failed" }

    Write-Host "[3/4] Build HAP with hvigor ($Mode) ..."
    & "$tools\bin\hvigorw.bat" assembleHap --mode module -p product=default -p module=entry@default -p "buildMode=$buildMode" --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "hvigor assembleHap failed" }

    $unsigned = Join-Path $root "ohosApp\entry\build\default\outputs\default\entry-default-unsigned.hap"
    if (-not (Test-Path $unsigned)) {
        throw "HAP output not found: $unsigned"
    }
    $outDir = Join-Path $root "build\harmony"
    New-Item -ItemType Directory -Force -Path $outDir | Out-Null
    $baseName = "nanxinshiguang-v2.17.0-harmonyos-universal-$Mode"
    Copy-Item -Force $unsigned (Join-Path $outDir "$baseName-unsigned.hap")

    if (-not $SkipSign) {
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

        $template.'bundle-info'.'bundle-name' = "com.wild0408.nanxinshiguang.ohos"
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
    Get-ChildItem $outDir | Select-Object Name, Length
} finally {
    Pop-Location
}

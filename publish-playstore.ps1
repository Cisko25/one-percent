# One Percent - Build and sign Android App Bundle (.aab) for Google Play Store
# Usage:
#   .\publish-playstore.ps1
#   .\publish-playstore.ps1 -StorePassword "your_keystore_password"

[CmdletBinding()]
param(
    [string]$KeystorePath = "onepercent-release.keystore",
    [string]$Alias = "onepercent",
    [string]$KeyPassword,
    [string]$StorePassword
)

$ErrorActionPreference = "Stop"

$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Definition
Set-Location $scriptRoot

$envScript = Join-Path $scriptRoot "build-env.ps1"
if (-not (Test-Path $envScript)) { throw "build-env.ps1 not found at $envScript" }

Write-Host "Loading local build environment..." -ForegroundColor Cyan
. $envScript

$resolvedKeystore = if ([System.IO.Path]::IsPathRooted($KeystorePath)) { $KeystorePath } else { Join-Path $scriptRoot $KeystorePath }

if (-not $StorePassword) {
    if ($env:KEYSTORE_PASSWORD) {
        $StorePassword = $env:KEYSTORE_PASSWORD
    } else {
        $promptMsg = if (Test-Path $resolvedKeystore) { "Enter keystore password" } else { "Create a NEW keystore password (min 6 chars, save this safely!)" }
        $secureStore = Read-Host $promptMsg -AsSecureString
        $BSTR = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureStore)
        $StorePassword = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR)
    }
}

if (-not $KeyPassword) {
    $KeyPassword = $StorePassword
}

# Seamless first-time keystore creation if not present yet
if (-not (Test-Path $resolvedKeystore)) {
    Write-Host ""
    Write-Host "Release keystore not found. Generating new keystore at $resolvedKeystore..." -ForegroundColor Yellow
    $keytool = Join-Path $env:JAVA_HOME "bin\keytool.exe"
    & $keytool -genkeypair -v `
        -keystore $resolvedKeystore `
        -alias $Alias `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -storepass $StorePassword `
        -keypass $KeyPassword `
        -dname "CN=One Percent, OU=Games, O=OnePercent, L=Manila, S=NCR, C=PH"
    if ($LASTEXITCODE -ne 0) {
        throw "keytool failed to generate keystore (exit code $LASTEXITCODE)"
    }
    Write-Host "Keystore created! Back up '$resolvedKeystore' and its password safely." -ForegroundColor Green
}

# Ensure Gradle wrapper jar exists
$wrapperJar = Join-Path $scriptRoot "gradle\wrapper\gradle-wrapper.jar"
if (-not (Test-Path $wrapperJar)) {
    Write-Host "Downloading Gradle 8.11.1 wrapper jar..." -ForegroundColor Cyan
    New-Item -ItemType Directory -Force -Path (Split-Path $wrapperJar) | Out-Null
    Invoke-WebRequest -Uri "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper/gradle-wrapper.jar" -OutFile $wrapperJar
}

$outputDir = Join-Path $scriptRoot "publish\playstore"
if (Test-Path $outputDir) {
    Remove-Item $outputDir -Recurse -Force -ErrorAction SilentlyContinue
}
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null

Write-Host ""
Write-Host "Building signed Android App Bundle (.aab) for Google Play..." -ForegroundColor Cyan
Write-Host "  App ID           : com.onepercent.game" -ForegroundColor DarkGray
Write-Host "  Configuration    : Release (R8 minified + resource shrinking)" -ForegroundColor DarkGray
Write-Host "  Keystore         : $resolvedKeystore" -ForegroundColor DarkGray
Write-Host "  Alias            : $Alias" -ForegroundColor DarkGray
Write-Host "  Target SDK       : API 35 (Android 15)" -ForegroundColor DarkGray
Write-Host ""

& .\gradlew.bat bundleRelease
if ($LASTEXITCODE -ne 0) {
    throw "Gradle bundleRelease failed with exit code $LASTEXITCODE"
}

$sourceAab = Join-Path $scriptRoot "app\build\outputs\bundle\release\app-release.aab"
if (-not (Test-Path $sourceAab)) {
    throw "Release bundle not found at $sourceAab"
}

$finalAabPath = Join-Path $outputDir "com.onepercent.game-Signed.aab"
Copy-Item $sourceAab $finalAabPath -Force

# Sign the bundle with the release certificate
$jarsigner = Join-Path $env:JAVA_HOME "bin\jarsigner.exe"
& $jarsigner -sigalg SHA384withRSA -digestalg SHA-256 `
    -keystore $resolvedKeystore -storepass $StorePassword -keypass $KeyPassword `
    $finalAabPath $Alias

if ($LASTEXITCODE -ne 0) {
    throw "jarsigner failed with exit code $LASTEXITCODE. Please check your keystore password."
}

# Verify signature
& $jarsigner -verify $finalAabPath | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "jarsigner verification failed!"
}

$finalFile = Get-Item $finalAabPath
$sizeMb = [Math]::Round($finalFile.Length / 1MB, 2)
Write-Host ""
Write-Host "SUCCESS! Google Play Store package ready:" -ForegroundColor Green
Write-Host "  Bundle: $($finalFile.FullName)" -ForegroundColor Green
Write-Host "  Size  : $sizeMb MB" -ForegroundColor Green
Write-Host ""
Write-Host "Upload this .aab file to Google Play Console -> Testing / Production." -ForegroundColor Yellow

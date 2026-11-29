$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# Resolve adb from PATH or ANDROID_HOME
$adb = Get-Command adb -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
if (-not $adb) {
    $fallbackAdb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
    if (Test-Path $fallbackAdb) {
        $adb = $fallbackAdb
    } else {
        Write-Error "adb not found in PATH or ANDROID_HOME\platform-tools."
        exit 1
    }
}

# Fetch Gradle wrapper jar if missing
$wrapperJar = Join-Path $PSScriptRoot "gradle\wrapper\gradle-wrapper.jar"
if (-not (Test-Path $wrapperJar)) {
    Write-Host "Downloading Gradle 8.11.1 wrapper jar..." -ForegroundColor Cyan
    New-Item -ItemType Directory -Force -Path (Split-Path $wrapperJar) | Out-Null
    Invoke-WebRequest -Uri "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper/gradle-wrapper.jar" -OutFile $wrapperJar
}

# Verify a connected device
$devices = & $adb devices | Select-String -Pattern "\tdevice$"
if (-not $devices) {
    Write-Host "No connected Android device found. Connect via USB or run: adb connect <IP>:<PORT>" -ForegroundColor Yellow
    exit 1
}

# Build debug APK (avoid Gradle ddmlib installDebug which can hang over Wireless ADB)
Write-Host "Building One Percent..." -ForegroundColor Cyan
& .\gradlew.bat assembleDebug
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

# Install via native adb (--no-streaming avoids Wi-Fi ADB stalls)
Write-Host "Installing APK via adb..." -ForegroundColor Cyan
& $adb install -r --no-streaming "app\build\outputs\apk\debug\app-debug.apk"
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

# Launch the app
Write-Host "Launching One Percent..." -ForegroundColor Green
& $adb shell am start -n com.onepercent.game/.MainActivity

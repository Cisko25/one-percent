# One Percent - Build environment
# Dot-source this before building:  . .\build-env.ps1

$ErrorActionPreference = "Stop"

if (-not $env:ANDROID_HOME -or -not (Test-Path $env:ANDROID_HOME)) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk"
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

if (-not $env:JAVA_HOME -or -not (Test-Path $env:JAVA_HOME)) {
    $jdk = Get-ChildItem "C:\Program Files\Microsoft" -Directory -Filter "jdk-21*" -EA SilentlyContinue |
           Sort-Object Name -Descending | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}

$prepend = @(
    (Join-Path $env:JAVA_HOME "bin")
    (Join-Path $env:ANDROID_HOME "platform-tools")
    (Join-Path $env:ANDROID_HOME "emulator")
    (Join-Path $env:ANDROID_HOME "cmdline-tools\latest\bin")
) -join ";"
$env:PATH = "$prepend;$env:PATH"

Write-Host "One Percent build env ready:" -ForegroundColor Cyan
Write-Host ("  JAVA_HOME     = " + $env:JAVA_HOME)
Write-Host ("  ANDROID_HOME  = " + $env:ANDROID_HOME)

# Build Hex Countdown debug APKs.
param(
  [ValidateSet("phone", "wear", "all")]
  [string]$Target = "phone"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$android = Join-Path $root "android"
$wrapper = Join-Path $android "gradlew.bat"

function Fail([string]$msg) {
  Write-Host "BLOCKED: $msg" -ForegroundColor Yellow
  exit 2
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
  Fail "JDK not on PATH (need 17+)."
}

$lean = Join-Path $root ".android-sdk"
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk -and (Test-Path $lean)) { $sdk = $lean }
# Shared lean SDK used by sibling Pulse Glance / pulse-hex-smartwatch builds on this desk
if (-not $sdk) {
  $sibling = Join-Path (Split-Path (Split-Path $root -Parent) -Parent) "pulse-hex-smartwatch\.android-sdk"
  if (Test-Path $sibling) { $sdk = $sibling }
}
if (-not $sdk) {
  $guess = Join-Path $env:LOCALAPPDATA "Android\Sdk"
  if (Test-Path $guess) { $sdk = $guess }
}
if (-not $sdk -or -not (Test-Path $sdk)) {
  Fail "Android SDK missing."
}

$props = Join-Path $android "local.properties"
$sdkProp = ($sdk -replace '\\', '/')
"sdk.dir=$sdkProp" | Set-Content -Path $props -Encoding ASCII

$tasks = switch ($Target) {
  "phone" { @(":app:assembleDebug") }
  "wear" { @(":wear:assembleDebug") }
  "all" { @(":app:assembleDebug", ":wear:assembleDebug") }
}

Push-Location $android
try {
  foreach ($task in $tasks) {
    & .\gradlew.bat $task --no-daemon
    if ($LASTEXITCODE -ne 0) { Fail "Gradle failed: $task" }
  }
  if ($Target -eq "phone" -or $Target -eq "all") {
    $apk = Join-Path $android "app\build\outputs\apk\debug\app-debug.apk"
    if (Test-Path $apk) { Write-Host "Phone APK: $apk" } else { Fail "Phone APK missing at $apk" }
  }
  if ($Target -eq "wear" -or $Target -eq "all") {
    $apk = Join-Path $android "wear\build\outputs\apk\debug\wear-debug.apk"
    if (Test-Path $apk) { Write-Host "Wear APK: $apk" } else { Fail "Wear APK missing at $apk" }
  }
} finally {
  Pop-Location
}

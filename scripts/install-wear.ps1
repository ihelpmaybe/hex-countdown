# Install Hex Countdown Wear debug APK onto a connected adb watch.
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$apk = Join-Path $root "android\wear\build\outputs\apk\debug\wear-debug.apk"

if (-not (Test-Path $apk)) {
  Write-Host "Building Wear APK first…"
  & (Join-Path $PSScriptRoot "build-apk.ps1") -Target wear
}

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
  Write-Host "BLOCKED: adb not on PATH" -ForegroundColor Yellow
  exit 2
}

$devices = adb devices | Select-String -Pattern "\tdevice$"
if (-not $devices) {
  Write-Host "BLOCKED: no adb device. Connect the watch (wireless debug)." -ForegroundColor Yellow
  exit 2
}

# Prefer a watch serial when multiple devices are attached
$watch = $null
foreach ($line in (adb devices -l)) {
  if ($line -match "device\s+.*model:SM_R" -or $line -match "device\s+.*wear") {
    $watch = ($line -split "\s+")[0]
    break
  }
}
if (-not $watch) {
  $watch = ((adb devices | Select-String "\tdevice$")[0].ToString() -split "\s+")[0]
}

Write-Host "Installing on $watch"
adb -s $watch install -r $apk
Write-Host "Done. Open Hex Countdown on the watch, then Sync from the phone app."

$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$BuildRoot = Join-Path $ProjectRoot '.android-build'
$OutputRoot = Join-Path $ProjectRoot 'dist'

Write-Host 'BatchFilter Studio - Android APK builder' -ForegroundColor Cyan
$Flutter = Get-Command flutter -ErrorAction SilentlyContinue
if (-not $Flutter) {
    throw 'Flutter is not installed or not on PATH. Install Flutter, add its bin folder to PATH, then reopen PowerShell. See https://docs.flutter.dev/install.'
}

Write-Host 'Checking Flutter and Android toolchain...' -ForegroundColor Yellow
flutter --version
flutter doctor -v

if (Test-Path $BuildRoot) { Remove-Item $BuildRoot -Recurse -Force }
New-Item -ItemType Directory -Path $BuildRoot -Force | Out-Null

Write-Host 'Generating Android project...' -ForegroundColor Yellow
flutter create --platforms=android --project-name batch_filter_studio --org com.silabs.ovaai $BuildRoot
if ($LASTEXITCODE -ne 0) { throw 'flutter create failed.' }

Copy-Item (Join-Path $ProjectRoot 'pubspec.yaml') (Join-Path $BuildRoot 'pubspec.yaml') -Force
if (Test-Path (Join-Path $BuildRoot 'lib')) { Remove-Item (Join-Path $BuildRoot 'lib') -Recurse -Force }
Copy-Item (Join-Path $ProjectRoot 'lib') (Join-Path $BuildRoot 'lib') -Recurse -Force

$KotlinGradle = Join-Path $BuildRoot 'android/app/build.gradle.kts'
$GroovyGradle = Join-Path $BuildRoot 'android/app/build.gradle'
if (Test-Path $KotlinGradle) {
    $GradleText = Get-Content $KotlinGradle -Raw
    $GradleText = $GradleText -replace 'minSdk\s*=\s*flutter\.minSdkVersion', 'minSdk = 24'
    Set-Content -Path $KotlinGradle -Value $GradleText -Encoding utf8
} elseif (Test-Path $GroovyGradle) {
    $GradleText = Get-Content $GroovyGradle -Raw
    $GradleText = $GradleText -replace 'minSdkVersion\s+flutter\.minSdkVersion', 'minSdkVersion 24'
    Set-Content -Path $GroovyGradle -Value $GradleText -Encoding utf8
} else {
    throw 'Could not locate the generated Android Gradle app file.'
}

Push-Location $BuildRoot
try {
    Write-Host 'Resolving packages...' -ForegroundColor Yellow
    flutter pub get
    if ($LASTEXITCODE -ne 0) { throw 'flutter pub get failed.' }

    Write-Host 'Running Dart analyzer...' -ForegroundColor Yellow
    flutter analyze
    if ($LASTEXITCODE -ne 0) { throw 'flutter analyze reported errors. Review the messages above.' }

    Write-Host 'Building release APK...' -ForegroundColor Yellow
    flutter build apk --release
    if ($LASTEXITCODE -ne 0) { throw 'APK build failed. Review the Flutter/Gradle messages above.' }

    $Apk = Join-Path $BuildRoot 'build/app/outputs/flutter-apk/app-release.apk'
    if (-not (Test-Path $Apk)) { throw 'Build finished but the expected APK was not found.' }

    New-Item -ItemType Directory -Path $OutputRoot -Force | Out-Null
    $Destination = Join-Path $OutputRoot 'BatchFilter-Studio.apk'
    Copy-Item $Apk $Destination -Force
    Write-Host ''
    Write-Host "SUCCESS: $Destination" -ForegroundColor Green
} finally {
    Pop-Location
}

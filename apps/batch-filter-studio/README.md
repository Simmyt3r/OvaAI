# BatchFilter Studio

An offline-first Flutter photo editor inside OvaAI. It applies one consistent photographic look to batches of images, including batches larger than ten pictures.

## Features

- Select multiple photos at once and add more to the same batch.
- Apply Original, Warm, Cool, Mono, Vintage, Vivid, or Bright presets.
- Adjust filter intensity before processing.
- Process one full-resolution image at a time in a background isolate to limit peak memory use.
- Preview the edited batch in a thumbnail grid.
- Save completed images to a device gallery album.
- Export all completed images together as a ZIP archive.
- No sign-in, server, or photo upload is required.

## Project layout

```text
apps/batch-filter-studio/
├── lib/main.dart
├── pubspec.yaml
├── .gitignore
└── README.md
```

## Build an Android APK

The folder contains the Flutter app source and package configuration. Generate a separate Android project wrapper, then copy the source into it:

```bash
cd apps/batch-filter-studio
flutter create --platforms=android --project-name batch_filter_studio ../batch-filter-studio-android
cp pubspec.yaml ../batch-filter-studio-android/pubspec.yaml
cp -r lib ../batch-filter-studio-android/lib
cd ../batch-filter-studio-android
flutter pub get
flutter run
```

Build a release APK:

```bash
flutter build apk --release
```

The GitHub Actions workflow generates the Android wrapper and builds the APK automatically when these app files change. The APK is published as a workflow artifact.

## Editing and export notes

BatchFilter Studio is intended for personal editing of photographs you own or are authorized to modify. AI-assisted denoising, cleanup, sharpening, or retouching does not by itself make a photograph wholly AI-generated.

Edited copies are decoded and re-encoded on-device. This can discard some embedded source metadata. It does not guarantee that a social platform will suppress an AI label: platforms may apply their own analysis or labeling rules. This filter-only app does not erase visible logos, signatures, or marks that are part of the image pixels.

## Current validation status

The source has been committed to OvaAI. An APK has not yet been compiled or device-tested in this workspace; use the GitHub Actions build to validate it on the hosted Android toolchain.


## Windows build without GitHub Actions

Install the Flutter SDK and Android Studio, then ensure `flutter` is available in PowerShell and run:

```powershell
flutter doctor --android-licenses
Set-ExecutionPolicy -Scope Process Bypass
.\build-apk-windows.ps1
```

The script creates a separate Android build folder, resolves dependencies, runs `flutter analyze`, builds the release APK, and copies it to `dist/BatchFilter-Studio.apk`.

Official setup guides:
- Flutter SDK: https://docs.flutter.dev/install
- Android toolchain: https://docs.flutter.dev/platform-integration/android/setup

This local route does not require GitHub Actions or a GitHub browser sign-in. It does require internet access on the first build to download packages and Android build dependencies.

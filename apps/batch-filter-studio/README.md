# BatchFilter Studio

An offline-first Flutter app for applying a consistent photographic look to a large batch of images.

## Features
- Select 10 or more photographs in one batch (and add more later).
- Apply consistent Warm, Cool, Mono, Vintage, Vivid, Bright, or Original presets.
- Adjust filter strength.
- Process full-resolution files sequentially on-device.
- Save edited copies to the device gallery.
- Export all completed images as one ZIP archive.
- No sign-in, server, or photo upload is required.

## Photo editing and provenance
This app is intended for editing photographs the user owns or is authorized to modify. AI-assisted denoising, cleanup, sharpening, and retouching do not by themselves make a photograph wholly AI-generated.

The export pipeline re-encodes edited copies. Some embedded metadata may not be preserved. This app does not promise to control AI labels applied independently by social platforms. Visible logos, signatures, and watermarks that are part of the image pixels are not removed by the filter pipeline.

## Project status
Starter source is being added. The Android APK has not yet been compiled or device-tested.

## Build
Install Flutter and Android SDK, then run:

```bash
flutter pub get
flutter run
```

For a release APK:

```bash
flutter build apk --release
```

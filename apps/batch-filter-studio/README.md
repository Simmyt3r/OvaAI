# BatchFilter Studio (Capacitor)

BatchFilter Studio is an offline-first Android batch photo editor in OvaAI. The Android app is built with Capacitor and a local web interface. Photo filtering runs on the device; photos are not sent to a server.

## What it does

- Select multiple photos in one pick and add more photos to the same batch.
- Apply one consistent preset to the entire batch: Original, Warm, Cool, Mono, Vintage, Vivid, or Bright.
- Adjust filter strength from 0% to 100%.
- Process images sequentially at their decoded dimensions to limit peak memory use.
- Preview edited thumbnails before export.
- Save finished images into a **BatchFilter Studio** Gallery album on Android.
- Export the completed batch as one ZIP using the Android share sheet.
- No sign-in, server, subscription, or upload is required.
- No watermark is added by this app.

## Android build with GitHub Actions

The workflow is:

`.github/workflows/batch-filter-android.yml`

It runs on pushes that change this app or its workflow, and can also be started manually from the repository's **Actions** tab.

The workflow installs Node.js and the Android toolchain, builds the web app, generates the Capacitor Android project, syncs native plugins, and builds an installable debug APK.

### Get the APK

1. Open the repository's **Actions** tab.
2. Open the latest **Build BatchFilter Studio Android APK (Capacitor)** run.
3. Wait for the build job to finish successfully.
4. Download the `BatchFilter-Studio-Android-debug` artifact.
5. Extract the ZIP and install `app-debug.apk` on your Android phone. Android may ask you to allow installation from the browser or file manager you used.

The debug APK is intended for device testing and direct installation. A separate release-signing setup is required before publishing updates through Google Play.

## Local development

Requirements: Node.js 22.12 or later, Android Studio/Android SDK, and Java 21.

```bash
cd apps/batch-filter-studio
npm install
npm run build
npx cap add android
npx cap sync android
npx cap open android
```

To build from a terminal after the Android platform has been generated:

```bash
cd android
./gradlew assembleDebug
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

## Technical notes

- **Offline processing:** the app uses the browser's local image decoder and Canvas API inside the Capacitor WebView. No image-processing API or remote service is called.
- **Gallery:** `@capacitor-community/media` creates/uses the app's own Gallery album and saves the edited copies there.
- **ZIP sharing:** the archive is assembled locally and passed to the native Android share sheet.
- **Large batches:** processing is sequential rather than parallel. Very large batches of high-resolution photos can still require substantial free storage and device memory; keep the app open until processing and export finish.
- **Formats:** common JPEG, PNG, and WebP images are supported when the Android WebView can decode them. When you apply a filter to an animated GIF, only its displayed frame is processed. Original (or 0% strength) keeps the original file unchanged.
- **Metadata:** filtered images are re-encoded from the image pixels, so some embedded source metadata may not be retained. Choosing Original (or setting strength to 0%) copies the original file bytes. This app does not remove visible marks embedded in pixels or control external platform AI labels.
- **No watermark:** BatchFilter Studio does not stamp its own logo or text onto exported pictures.

## Project layout

```text
apps/batch-filter-studio/
├── index.html
├── capacitor.config.json
├── package.json
└── src/
    ├── main.js
    └── style.css
```

# BatchFilter Studio (Android)

BatchFilter Studio is an offline-first native Android batch photo editor built with Kotlin and Jetpack Compose. All image decoding, filtering, Gallery saving, and ZIP packaging run locally on your device.

## Features

- **Multi-photo batch selection**: Pick multiple images at once via the zero-permission Android Photo Picker and add more photos to the same batch, or remove individual items.
- **7 photographic presets**: `Original`, `Warm`, `Cool`, `Mono`, `Vintage`, `Vivid`, and `Bright`, matched with a `0%–100%` filter strength blend slider.
- **Full-resolution sequential processing**: Processes one photo at a time using Android `ImageDecoder` and `ColorMatrix` blending to preserve full resolution while keeping peak memory bounded.
- **Live progress & thumbnails**: Updates edited thumbnail previews and progress counts as each photo completes.
- **Save to Gallery & ZIP export**: Save edited images to the `BatchFilter Studio` album via `MediaStore`, or package the batch into a single ZIP archive and open the Android share sheet via `FileProvider`.
- **Private & offline**: Requires zero storage or internet permissions.

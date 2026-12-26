# ZAIR

**ZAIR** is an Android air-drawing application built with a native multi-language stack.

## Technology

- **Kotlin + Jetpack Compose:** Android application, camera lifecycle, interface and drawing surface.
- **Rust:** native performance core connected to Kotlin through JNI.
- **Python:** development-time tooling, including procedural generation of ZAIR artwork. Python is not bundled into the Android runtime, keeping the APK lean.

## Features in the Android app

- Live front-camera preview
- MediaPipe Hand Landmarker for hand tracking
- Air-drawing with the index finger
- Two-finger eraser gesture
- Pinch gesture to pause/end the current stroke
- Thumb-up gesture for undo
- Color palette, brush-size control, clear and PNG export

## Build

GitHub Actions builds the Rust library for Android ARM64, downloads the MediaPipe hand-landmarker model, then builds the Kotlin Android debug APK.

1. Open **Actions → ZAIR Android Build**.
2. Select **Run workflow**.
3. Download the `ZAIR-debug-apk` artifact after the run succeeds.

The build targets Android 7.0 (API 24) and newer, ARM64.

## Project layout

- `app/` — Kotlin Android application
- `rust/` — Rust native library and JNI bridge
- `tools/` — Python development utilities
- `.github/workflows/android.yml` — CI build pipeline

# GPS Camera (Android)

A native Android CameraX app. It captures a photo, burns a date/time + latitude/longitude + GPS accuracy watermark into the JPEG, writes coordinates into EXIF GPS metadata, and saves the result to `Pictures/GPS Camera`.

## Build the APK automatically with GitHub Actions

1. Create a GitHub repository named `GPS-Camera`.
2. Extract this ZIP. Upload the **contents of the `GPSCamera` folder** to the repository root (so `app/`, `build.gradle.kts`, `settings.gradle.kts`, and `.github/` are at the top level).
3. Commit the files to the `main` branch.
4. Open the repository's **Actions** tab. The workflow **Build GPS Camera APK** will run automatically. You can also select **Run workflow** to start it manually.
5. Open the completed workflow run, scroll to **Artifacts**, and download `GPS-Camera-debug-APK`.
6. Extract the downloaded artifact ZIP. It contains `app-debug.apk`. Transfer it to your Android phone and install it. If Android asks, allow installation from that source.

The workflow uses JDK 17, Gradle 8.9, and Android SDK Platform 35. No Gradle wrapper is required because GitHub Actions installs Gradle for the build.

## Local build

With JDK 17+, Gradle 8.9, and Android SDK Platform 35 installed, run:

```bash
gradle --no-daemon :app:assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## App behaviour and limitations

- Camera and location permissions are requested on first launch.
- A photo taken before a location fix is clearly marked as not location verified and does not receive EXIF GPS coordinates.
- For best GPS accuracy, enable device Location and capture outdoors with a clear view of the sky.
- Coordinates work without an internet connection when the device GPS provider has a fix.
- Address reverse-geocoding, front-camera selection, zoom/flash controls, and an in-app gallery are not included in this starter version.

# GPS Camera Pro

Android GPS-tagged camera built with Kotlin and CameraX.

## Features in this upgrade

- CameraX live preview and high-quality JPEG capture.
- Rear/front camera switching.
- Rear-camera torch/flash control.
- Zoom in/out and tap-to-focus / auto-exposure metering.
- Video recording (silent) saved to `Movies/GPS Camera`.
- GPS/network location, accuracy, altitude and reverse-geocoded address when available.
- Date, coordinates, accuracy and address burned into captured photo; latitude/longitude stored in JPEG EXIF.
- Google Maps SDK map dialog with current-location marker and a button to open the location in Google Maps.
- Portrait and landscape layouts follow device rotation automatically.
- Photos saved to `Pictures/GPS Camera`.

Camera capabilities vary by device. Manual shutter speed, ISO, lens selection, HDR and RAW capture are not included in this version. Front-camera torch is not available on most phones. Location/address requires permission, device location and network/GPS availability.

## Build with GitHub Actions

1. In repository Settings → Secrets and variables → Actions, create a repository secret named `GOOGLE_MAPS_API_KEY`.
2. The key must have Maps SDK for Android enabled. Restrict it to Android app `com.example.gpscamera` and the signing certificate used by the build. For a debug APK, add the debug certificate SHA-1; obtain it from the Gradle `signingReport` task or your local Android debug keystore.
3. Push to `main`/`master`, or run **Build GPS Camera Pro APK** manually from Actions.
4. Download artifact `GPS-Camera-Pro-debug-APK` from the successful workflow run.

The API key is injected during the GitHub Actions build and is not committed to the repository. Debug APKs are signed with the standard debug key and are intended for testing, not Play Store release.

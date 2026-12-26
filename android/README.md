# Kannada Companion for Android

This is the native floating companion for the Kannada Companion PWA. It uses an Android application overlay and a foreground service. The small draggable bubble expands into a compact translator with Kannada listening, Hindi speech input, Hindi text input, Kannada translation, and Kannada audio playback.

## Android permissions

The first launch asks the user to allow display over other apps. The app also asks for microphone access and notification permission. The app starts the foreground service from the visible setup activity after those permissions are handled. Android requires the overlay permission for application overlay windows; microphone foreground services must be declared and started under Android's microphone and while-in-use rules.

## Configure the API

The Android app calls the existing Node API over HTTPS. Enter the deployed API origin on the setup screen, for example `https://your-project.vercel.app`. Keep `SARVAM_API_KEY` configured in the Node hosting environment; the Android app never receives that credential. The local Node API on plain HTTP is intentionally rejected by the Android client.

The existing API paths used by the app are:

- `POST /api/speech/transcribe` with `language_code=kn-IN` or `hi-IN`
- `POST /api/translation/kannada-to-hindi`
- `POST /api/translation/hindi-to-kannada`
- `POST /api/voice/kannada`

## Build

Install JDK 17, Android Studio with Android SDK Platform 36, and Gradle 9.6.0. From this directory, generate the wrapper once if one is not already present:

```sh
gradle wrapper --gradle-version 9.6.0
```

Then build and install a debug APK on a connected Android device or emulator:

```sh
./gradlew assembleDebug
./gradlew installDebug
```

On Windows PowerShell, use `gradlew.bat assembleDebug` and `gradlew.bat installDebug`.

This workspace did not have Java, Gradle, or the Android SDK installed, so an APK could not be built or installed here yet.

## Runtime notes

- Minimum Android version is API 26 because the overlay uses `TYPE_APPLICATION_OVERLAY`.
- The microphone recording stops after 30 seconds and the temporary audio file is deleted after the request.
- The user starts the overlay while the app is visible. The service has an ongoing notification while the floating control is active.
- Battery management and overlay behavior vary by Android manufacturer. Validate on a physical device before distribution.

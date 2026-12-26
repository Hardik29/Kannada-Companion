# Kannada Companion for Android

Kannada Companion is a native Android floating translator backed by a small Node.js API. The Android app shows a draggable overlay above other apps. It can listen in Kannada, accept typed or spoken Hindi replies, translate between the two languages, and play Kannada speech.

## Project layout

- `android/` — native Android overlay app and build notes.
- `server.ts` and `server/` — Express API used by Android. It keeps the Sarvam key on the server.
- `.env.example` — server environment template.

## Sarvam services

- Saaras v4 transcribes clips up to 30 seconds in Kannada (`kn-IN`) or Hindi (`hi-IN`).
- Mayura v1 translates Kannada ↔ Hindi in a conversational style.
- Bulbul v3 generates Kannada speech with the Kannada-recommended `shubh` voice.

The API calls use the documented Sarvam endpoints: [Saaras](https://docs.sarvam.ai/api/api-guides-tutorials/speech-to-text/rest-api), [Mayura](https://docs.sarvam.ai/api/api-guides-tutorials/text-processing/translation), and [Bulbul](https://docs.sarvam.ai/api/api-guides-tutorials/text-to-speech/rest-api).

## API setup

Install Node.js 20.19+ or 22.12+ and npm. Copy `.env.example` to `.env` and set:

```dotenv
SARVAM_API_KEY=your_sarvam_subscription_key
PORT=3001
```

Keep the key in the server environment. Never put it in Android resources or source code.

Run the API locally:

```sh
npm install
npm run dev
```

Build and start the API:

```sh
npm run build
npm start
```

The Express entry point is root-level `server.ts`, which Vercel can detect as an Express app. For Vercel, deploy this repository and add `SARVAM_API_KEY` in the project's Environment Variables for Production and Preview. The Android app needs the deployed HTTPS origin, such as `https://your-project.vercel.app`.

## Android setup

See [android/README.md](android/README.md). The app requires Android SDK 36, JDK 17, and Gradle 9.6.0. On first launch, Android asks the user for display-over-other-apps and microphone permissions. The floating service starts from the visible setup activity and shows an ongoing notification.

## Limitations

- Microphone clips are capped at 30 seconds.
- The Android companion requires an HTTPS Node API URL.
- Overlay placement, battery management, and microphone behavior vary by Android version and manufacturer; validate on a physical device.
- This workspace has no Java, Gradle, Android SDK, emulator, or connected device, so an APK build and device run have not been verified here.

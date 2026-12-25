# Kannada Companion

A mobile-first Progressive Web App for short, in-person Kannada ↔ Hindi conversations in Bengaluru. It records a clip, transcribes Kannada, translates it to Hindi, and lets you translate a Hindi reply back into Kannada and play it aloud.

## Repository structure

The repository started empty. The app is split into a React/TypeScript client under `src/` and an Express API under `server/`. The browser only calls the same-origin `/api` routes; Sarvam credentials and upstream requests stay on the Node server.

## Architecture

- `src/services/interfaces.ts` defines browser-independent speech recognition, translation, and text-to-speech interfaces.
- `src/services/api.ts` contains HTTP implementations used by the UI.
- `src/core/conversation.ts` contains pure conversation state helpers.
- `server/speechService.ts` wraps Saaras speech-to-text.
- `server/translationService.ts` wraps Mayura text translation.
- `server/voiceService.ts` wraps Bulbul text-to-speech.
- Conversation turns are kept in React memory only. No conversation text or API result is persisted or cached. Audio and text are sent to the server and forwarded to Sarvam for processing.

## Sarvam API choices

The implementation follows Sarvam's current official API docs:

- **Speech input:** `POST https://api.sarvam.ai/speech-to-text`, multipart `file`, `model=saaras:v4`, `mode=transcribe`, `language_code=kn-IN`. REST clips are limited to 30 seconds. Saaras `mode=translate` outputs English, so the app transcribes Kannada first, then calls Mayura for Hindi.
- **Text translation:** `POST https://api.sarvam.ai/translate`, `model=mayura:v1`, modern-colloquial style and native output script. The app sends explicit `kn-IN → hi-IN` or `hi-IN → kn-IN` language codes. Mayura accepts up to 1,000 characters.
- **Kannada voice:** `POST https://api.sarvam.ai/text-to-speech`, `model=bulbul:v3`, `language_code=kn-IN`, `speaker=shubh`, MP3 output. The official voice catalog recommends Shubh for Kannada. The response's base64 audio is returned to the browser for playback.

Sarvam documents: [Saaras REST](https://docs.sarvam.ai/api/api-guides-tutorials/speech-to-text/rest-api), [Mayura translation](https://docs.sarvam.ai/api/api-guides-tutorials/text-processing/translation), [Bulbul REST](https://docs.sarvam.ai/api/api-guides-tutorials/text-to-speech/rest-api), and [speaker recommendations](https://docs.sarvam.ai/api/api-guides-tutorials/text-to-speech/how-to/change-the-speaker-voice).

## Setup

Requirements: Node.js 20.19+ or 22.12+ and npm.

```sh
npm install
```

Copy `.env.example` to `.env` and set the API key on the **server only**:

```dotenv
SARVAM_API_KEY=your_sarvam_subscription_key
PORT=3001
```

Do not prefix the key with `VITE_`; Vite variables are public to the browser bundle. If `SARVAM_API_KEY` is not present, the app displays **Demo mode**. Demo mode can load one clearly labelled local sample conversation; it does not fabricate results or claim live translation.

## Run locally

```sh
npm run dev
```

Vite serves the client at `http://localhost:5173` and proxies `/api` requests to Express on port 3001. Microphone access is available on localhost or an HTTPS deployment. The browser asks for permission only after Listen is tapped. If permission was denied, allow the microphone in the site's browser permissions and retry.

## Checks

```sh
npm test
npm run lint
npm run build
```

## Build and deploy

```sh
npm run build
npm run build:server
```

Deploy the Vite `dist/` static assets and Node `dist-server/` API on a host that supports Node and server environment variables. Route `/api/*` to the Node process and serve the SPA from the same origin. Set `SARVAM_API_KEY` and `PORT` in the hosting provider's secret/environment settings. The generated service worker caches static assets only; API routes are excluded.

## PWA and browser limitations

The Vite PWA plugin generates an installable manifest and service worker. An SVG icon is included as an `any maskable` icon; some older install surfaces may prefer PNG icons. The offline fallback explains that translation needs a connection. Browsers vary in supported recording MIME types, microphone permission prompts, and audio autoplay behavior. Audio includes native controls if autoplay is blocked. Saaras REST accepts short recordings up to 30 seconds; this MVP records one clip and does not provide partial live captions.

## Testing status

Conversation state helpers have unit tests. The API adapters surface network and provider errors in the UI. The full live Sarvam flow requires a valid key and was not exercisable without credentials; permission denial, responsive behavior, and PWA installation need browser/device checks in the deployment environment.

## Future Android floating overlay

The web app deliberately does not implement a floating overlay. A future Android companion can reuse the translation/conversation contracts while implementing audio capture, playback, overlay permissions, and Android foreground-service lifecycle in native Android modules.

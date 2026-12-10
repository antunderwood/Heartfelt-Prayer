# Android app is a Capacitor shell over the live site, plus a native Auto service

The phone UI is the existing Svelte app inside a Capacitor WebView loading the deployed site (`server.url`), so web deploys reach the app immediately and cookie auth stays same-origin with no CORS changes. Only the Android Auto media service is native Kotlin, because Auto requires one. The project lives in `android/` in this repo and ships via Play closed testing.

We considered a fully native Compose app (double the UI to maintain) and an Auto-only companion (phone users stay on the PWA). A bundled build inside the APK was rejected because it forces cross-origin auth and ties UI updates to Play releases.

Consequence: the phone UI needs signal on first load, softened by the existing service worker.

# NEGM APK Builder — Free Zero-API-Key Build Engine

Real isolated Node.js build engine that converts `.zip` projects (**Expo**, **React Native**, **Android Native**) into verified `.apk` / `.aab` files **without requiring any paid API key or `EXPO_TOKEN`**.

## How Zero-API-Key Mode Works
- **Expo projects** (when no `EXPO_TOKEN` is set): runs `npm install`, `tsc --noEmit` (if configured), `npx expo prebuild --platform android --no-install`, and compiles a real signed/debug APK directly with **Android SDK + Gradle**.
- **React Native & Android Native**: runs Gradle directly in an isolated temporary workspace.
- **Optional EAS Cloud Mode**: if you later choose to provide an `EXPO_TOKEN`, it can also delegate Expo builds to EAS.

## 1) Free 1-Click Cloud Deploy (Render / Koyeb / Railway)
Push this repository to GitHub and deploy using `render.yaml` (free tier Docker blueprint, zero API keys needed), then paste your deployed `https://<your-service>.onrender.com` URL into the app once (or set `NEGM_BUILD_SERVER_URL` in `.env` before building the APK).

## 2) Run Locally with Docker
```bash
docker compose up --build
```
The engine starts on `http://localhost:4000` (`http://10.0.2.2:4000` from Android Emulator, or `adb reverse tcp:4000 tcp:4000` on a physical phone).

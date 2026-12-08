# NEGM APK Builder — Real Build Engine Backend

Node.js build server for converting uploaded `.zip` projects (**Expo**, **React Native**, **Android Native**) into verified `.apk` / `.aab` artifacts.

## Prerequisites
- Node.js 20+
- PostgreSQL 15+ (optional; falls back to in-memory queue map if `DATABASE_URL` is omitted)
- Android SDK + Gradle (for Android Native & bare React Native builds)
- `EXPO_TOKEN` (for Expo EAS Android builds)

## Quick Start
```bash
cd backend
cp .env.example .env
npm install
psql "$DATABASE_URL" -f schema.sql
npm start
```

## Security Controls
- Strict ZIP Slip, symlink, zip-bomb, and dangerous binary rejection (`src/security/zipValidator.js`).
- Per-build isolated workspace under `WORKSPACE_ROOT/<buildId>` with automatic cleanup.
- Secrets (`EXPO_TOKEN`, `BUILDER_API_KEY`, `X-Keystore-Password`) are accepted via headers/env and never returned in responses.
- Every output artifact is verified for `PK\x03\x04` signature, `AndroidManifest.xml`, and SHA-256 digest before marking a build `SUCCEEDED`.

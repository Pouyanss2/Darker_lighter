# Cyrus SS2 — Android project

A cinematic Persian/English Compose app concept for Cyrus the Great. Includes a real-photo hero and feature imagery loaded from Wikimedia Commons, subtle animated dust particles, RTL/LTR switching, responsive cards, and a music-control UI placeholder.

## Build

- Android Studio with JDK 17, or GitHub Actions (`.github/workflows/android.yml`).
- `gradle :app:assembleDebug`

## Important implementation notes

- Photos are loaded from Wikimedia Commons at runtime, so the first launch needs internet. The selected photos are genuine photographs, not generated artwork.
- The hero photo is by A. Davey, licensed CC BY 2.0: https://commons.wikimedia.org/wiki/File:Cyrus_the_Great_Tomb,_Pasargadae.jpg
- Persepolis photo by Stefano Vigorelli, CC0 1.0: https://commons.wikimedia.org/wiki/File:Persepolis,_Iran(1).jpg
- Music controls are currently visual controls only; no music file is bundled yet. Add an appropriately licensed audio file and connect MediaPlayer before claiming playback works.
- The map card currently reuses a photograph until a separately verified map asset is added.
- This is a source project scaffold, not a verified release build. GitHub Actions performs the Android build.

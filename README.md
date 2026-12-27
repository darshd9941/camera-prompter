# Camera Prompter

A native Android (Kotlin + Jetpack Compose + CameraX) teleprompter app that keeps your eyes locked near the front camera lens and moves the script automatically as you speak.

## Features

- **Eye-line positioning:** Script sits in a narrow translucent reading window right below the front camera punch-hole/notch (adjustable width, font size, and top offset).
- **3 Scroll Modes:**
  1. **Voice Match** — Live word-by-word tracking using Android `SpeechRecognizer` with partial results and fuzzy forward matching (dims already-read words, highlights the current word).
  2. **Voice Pace** — Uses low-latency `AudioRecord` microphone energy detection: scrolls smoothly while you speak and pauses immediately when you pause.
  3. **Fixed Speed** — Classic steady WPM auto-scroll.
- **Built-in Front Camera & Recording:** CameraX preview behind the script plus MP4 video recording saved directly to `Movies/CameraPrompter`.
- **Countdown, Mirror Mode & Persistence:** 0/3/5s pre-roll countdown, horizontal mirror for physical teleprompter glass, and automatic saving of scripts/settings.

## Known Limitations (v1)

- **`SpeechRecognizer` pauses & beep:** Android's built-in `SpeechRecognizer` is designed for short utterances, so it automatically stops after a few seconds of silence and restarts. On some phones, restarting may play a quiet system chime or drop a word at the boundary.
- **Mic sharing during video recording:** Some Android devices restrict holding the microphone simultaneously for both `VideoCapture` audio and `SpeechRecognizer`/`AudioRecord`. The app handles this gracefully by falling back to steady WPM scrolling (or you can toggle off "Record Audio in Video" in Settings if using an external mic).
- **Offline vs. online accuracy:** Built-in `SpeechRecognizer` works with zero app bloat, but offline accuracy depends on whether Google's on-device speech pack is downloaded. For 100% offline streaming without system beeps, upgrading to `sherpa-onnx` or `Vosk` is the natural next step.
- **No floating overlay yet:** This version runs as a standalone camera + prompter app (not an overlay over TikTok/Instagram/stock camera).

## Building the APK

### Locally
```powershell
.\gradlew.bat assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Via GitHub Actions
Every push to `main` automatically runs `.github/workflows/android-build.yml` and uploads `camera-prompter-debug-apk` as a downloadable artifact.

# Mili

A voice assistant that lives on your Android phone. You talk, Mili answers out loud, sees your screen and does the taps, scrolls and typing for you.

Built on the Gemini Live API from Google AI Studio plus Android's AccessibilityService. Open source, MIT licence.

## What it does

- Live voice conversation in Hindi, English and Hinglish, with a choice of Gemini voices.
- Reads the screen you are on and reports it back as a numbered list of elements.
- Acts for you: tap, tap by text, type into a field, scroll, back, home, open an app, look at the screen.
- Anything that sends, posts, pays, deletes or calls stops and asks you first, with the exact thing it is about to do.
- Keeps listening while another app is in front, with a floating bubble you can drag, and a Stop button in the notification.
- Dark and light themes, following the system by default, switchable in Settings.

## What it cannot do

- Apps that block accessibility (most banking apps) cannot be controlled.
- Screens that block screenshots cannot be shown to the model, only their text.
- It needs your own free API key from https://aistudio.google.com/apikey. No key is built in.

## Build

Requirements: JDK 17, Android SDK platform 35, Gradle 8.7 or newer (or open the folder in Android Studio).

```
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleRelease
```

The APK lands in `app/build/outputs/apk/release/app-release.apk`.

The release build is signed with `app/mili-release.jks` (password `mili-release`, alias `mili`) so the APK installs straight away. Replace that keystore with your own before publishing anything.

## Install

1. Copy the APK to the phone and open it. Allow "install unknown apps" for the file manager if Android asks.
2. Open Mili, paste your AI Studio key, save.
3. Allow microphone, screen control (accessibility), floating bubble and notifications.
4. Tap the orb and talk.

## How it is put together

| Part | File |
| --- | --- |
| Live session, WebSocket and tools | `live/LiveSession.kt` |
| Mic and speaker, 16 kHz in / 24 kHz out | `live/AudioEngine.kt` |
| Screen reading and gestures | `agent/MiliAccessibility.kt`, `agent/MiliAccessibilityService.kt` |
| Running the model's actions, with the safety gate | `agent/ToolRunner.kt` |
| Foreground service and floating bubble | `service/MiliService.kt`, `service/BubbleView.kt` |
| UI | `ui/` (Jetpack Compose) |
| Encrypted key storage | `MiliPrefs.kt` |

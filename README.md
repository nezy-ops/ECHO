# ECHO - Personal AI Assistant (Stage 3)
Installable Android app for Redmi A3. Kotlin, Jetpack Compose, Material 3. Deep charcoal + frosted glass + cyan identity.

## Works in Stage 3 (voice)
- **Real speech-to-text** - Android `SpeechRecognizer` behind the Home mic button. Tap the mic, allow the microphone, speak: the recognized text appears in the same conversation as typed messages and goes through the Stage 2 AI flow. Partial text shows while you speak.
- **Real text-to-speech** - Android `TextToSpeech` speaks AI replies when Auto-speak is on. Voice selection (from voices Android exposes), speaking-speed slider (0.5x-2.0x), Test voice and Stop speaking live in Settings > Voice.
- **Push-to-talk + continuous mode** - mic button starts/stops listening with a clear permission explanation first. Continuous mode listens again after a reply. Stop buttons interrupt listening and speech. The ECHO core shows Listening / Thinking / Speaking from the real voice engine state.
- **Honest unavailable states** - no mic permission, no speech service, no-speech, network failure in recognition, or missing text-to-speech each show a plain, recoverable message. ECHO never pretends to listen or speak when it can't. Typing always still works.
- **Wake phrase prototype ("Hey Echo")** - configurable in Settings (default "Hey Echo"). When ON, a foreground service listens in short bursts with a persistent notification and opens ECHO (or updates the notification for you to tap) when it hears the phrase. See limits below - this is a prototype, and the Home mic button always works.
- **Stage 1/2 intact** - 5-tab navigation, encrypted AI provider key, live chat + history, memory, Explore research, reduced-animation toggle.

## Permissions (Stage 3)
- `RECORD_AUDIO` - microphone for voice. Asked only when you tap the mic (with an explanation) or turn the wake prototype on. Revoke anytime in Android Settings > Apps > ECHO > Permissions.
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE` - required by Android 14+ for the wake-prototype foreground service while it is ON.
- `POST_NOTIFICATIONS` - Android 13+ notification permission for the wake prototype's persistent notification.
- `INTERNET` - AI provider calls (Stage 2).

## Honest wake-word limits on Redmi A3
Android does not give a normal (non-system) app a low-power, always-on wake-word engine like Google Assistant's. ECHO's wake phrase is therefore a **prototype**: a user-controlled foreground service that listens in short SpeechRecognizer bursts and checks the text. Consequences:
- It uses more battery than a true always-on detector. Keep it OFF unless you are testing it.
- Android / Xiaomi battery saver may stop or throttle it, especially in the background. If it stops, the mic button on Home still works.
- Android may block background launches, so when the phrase is heard ECHO updates its persistent notification - tap it to open ECHO.
- No audio is saved by ECHO and there is no silent background recording: the service runs only while its notification is shown and you turned it ON in Settings.
- Recognition still depends on Android's speech service (which may need network on some devices).

## Privacy
Audio is handled by Android's speech service on the phone. The recognized text is sent only to the AI provider you configured in Settings (with the key you already added in Stage 2), when you send a message. ECHO does not save audio.

## Test voice on Redmi A3 (exact steps)
1. Install the Stage 3 APK: GitHub Actions -> Artifacts -> **ECHO-stage3-debug-apk** (download the zip, unzip `app-debug.apk`, install). Open ECHO once.
2. **Push-to-talk test:** on Home, tap the mic button, tap Continue, allow Microphone. Say something like "hello ECHO". Your words should appear as your message, ECHO should think, then reply - and speak the reply if Auto-speak stayed on (Settings > Voice). Tap Stop while it speaks to interrupt it.
3. **Optional wake prototype test:** Settings > Voice - set the wake phrase (default "Hey Echo"), tap Save wake phrase, turn Wake listening prototype ON, allow mic + notifications. A persistent "ECHO wake listening" notification should appear. Say the phrase near the phone, then tap the notification (or open ECHO) - ECHO should be listening. Turn the prototype OFF in Settings afterwards to save battery.

If voice fails, check the message ECHO shows (permission / speech service / no speech) - it tells you the fix. Typing still works regardless.

## Planned (not built yet)
- Stage 4 Android control (app launching, intents, Shizuku/Accessibility/Notification access); Stage 5 autonomous task execution; Stage 6 vision/files/productivity. These tabs stay honestly marked Planned.

## Build
GitHub Actions builds `assembleDebug` and uploads **ECHO-stage3-debug-apk**. Install on Redmi A3 and launch.

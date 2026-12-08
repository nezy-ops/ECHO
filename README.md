# ECHO - Personal AI Assistant (Stage 2)
Installable Android app for Redmi A3. Kotlin, Jetpack Compose, Material 3. Deep charcoal + frosted glass + cyan identity.

## Works in Stage 2
- **AI provider system** - modular OpenAI-compatible HTTP client (Base URL + model + optional fallback model). API key entered once in-app and stored encrypted on the phone (EncryptedSharedPreferences) - never hardcoded, never logged.
- **Live conversations** - real chat with the provider, thinking state, Stop + Regenerate, conversation history, rename / new chat. Last 10 messages sent as context so follow-ups work. Conversations persist on-device.
- **Honest offline / no-key state** - without a provider key, Home and Explore say so plainly and offer Settings. No fake replies are ever shown as AI.
- **Memory** - save / list / search / edit / delete, categories (preferences, facts, projects, custom), import / export (JSON share file), clear-all, enable/disable. Only saves when you tap Save, use the memory input, or start a message with "remember I like...". Anything that looks like a password/key is blocked.
- **Research (Explore)** - search input wired to the provider, research history, saved sources (link + note), summaries with source attribution. Research uses the provider's knowledge, not live browsing - verify linked sources.
- **Stage 1 intact** - 5-tab navigation, Home core (Idle/Listening/Thinking/Speaking), reduced-animation toggle, voice button honestly says Stage 3.

## Planned (not built yet)
- Stage 3 voice + wake phrase; Stage 4 Android control (Shizuku/Accessibility); Stage 5 autonomous task execution; Stage 6 vision/files/productivity.

## To turn on live AI (Redmi A3)
1. Install the APK from GitHub Actions -> Artifacts -> ECHO-stage2-debug-apk (download zip, unzip app-debug.apk).
2. In ECHO open Settings -> AI provider: set Base URL (e.g. https://api.openai.com/v1), Model, paste your API key, tap Save, then Test connection.
3. Go Home, type a message, tap Send. ECHO replies live. Try "remember I like..." to save a memory, and the Explore tab to research.

## Build
GitHub Actions builds assembleDebug and uploads ECHO-stage2-debug-apk. Install on Redmi A3 and launch.

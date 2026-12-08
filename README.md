# ECHO - Personal AI Assistant (Stage 1)
Installable Android app for Redmi A3. Kotlin, Jetpack Compose, Material 3. Deep charcoal + frosted glass + cyan identity.
## Works in Stage 1
- 5-tab navigation: Home, Explore, Tasks, Memory, Settings
- Home: ECHO core Idle/Listening/Thinking/Speaking, header status, conversation shell, voice shell, quick actions
- Voice button honestly says Voice arrives in Stage 3
- Settings reduced-animation toggle saved
- Explore/Tasks/Memory marked Planned Stage N
- core/ stubs: AiProvider, MemoryManager, VoiceEngine, TaskEngine, ToolIntegration, AndroidIntegration, SecurityManager, SettingsManager, ConversationStore
## Planned
- Stage 2 AI + memory + research; Stage 3 voice + wake phrase; Stage 4 Android control; Stage 5 task execution; Stage 6 vision/files/productivity
## Build
GitHub Actions builds assembleDebug and uploads ECHO-stage1-debug-apk. Install APK on Redmi A3 and launch.

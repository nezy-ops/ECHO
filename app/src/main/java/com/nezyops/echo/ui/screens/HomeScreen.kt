package com.nezyops.echo.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nezyops.echo.core.AiMessage
import com.nezyops.echo.core.ChatMessage
import com.nezyops.echo.core.Conversation
import com.nezyops.echo.core.ConversationStore
import com.nezyops.echo.core.MemoryStore
import com.nezyops.echo.core.ProviderSettings
import com.nezyops.echo.core.AndroidVoiceEngine
import com.nezyops.echo.core.VoicePhase
import com.nezyops.echo.core.VoiceSettings
import androidx.compose.runtime.collectAsState
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nezyops.echo.ui.EchoColors
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun HomeScreen(reduced: Boolean, onOpenSettings: () -> Unit, onOpenExplore: () -> Unit, onOpenTasks: () -> Unit, onOpenMemory: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var conversations by remember { mutableStateOf(ConversationStore(ctx).load()) }
    var currentId by remember { mutableStateOf(conversations.firstOrNull()?.id) }
    var text by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameText by remember { mutableStateOf("") }
    var coreState by remember { mutableStateOf(CoreState.Idle) }
    var voicePrefs by remember { mutableStateOf(VoiceSettings.load(ctx)) }
    var micGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var partialText by remember { mutableStateOf("") }
    var voiceSessionActive by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    val engine = remember { AndroidVoiceEngine(ctx.applicationContext) }
    val vPhase by engine.phase.collectAsState()
    val ttsReady by engine.ttsReady.collectAsState()
    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }

    val store = remember { ConversationStore(ctx) }
    fun persist(list: List<Conversation>) {
        conversations = list
        store.save(list)
    }
    fun persistCurrent() { persist(conversations) }

    fun stopVoice() {
        voiceSessionActive = false
        engine.stopAll()
    }

    fun startListeningNow() {
        if (!voicePrefs.enabled) { error = "Voice is off. Turn it on in Settings > Voice."; return }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { error = "Speech recognition not available on this device. You can still type messages."; return }
        engine.setSpeechRate(voicePrefs.speed)
        engine.setVoiceName(voicePrefs.ttsVoice)
        voiceSessionActive = true
        engine.startListening()
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (granted) {
            engine.setSpeechRate(voicePrefs.speed)
            engine.setVoiceName(voicePrefs.ttsVoice)
            voiceSessionActive = true
            engine.startListening()
        } else {
            error = "Microphone permission denied, so voice can't listen yet. Grant it in Android Settings > Apps > ECHO > Permissions, then tap the mic again. You can still type."
        }
    }

    fun onMicTapped() {
        if (!voicePrefs.enabled) { note = "Voice is off. Turn it on in Settings > Voice."; return }
        if (vPhase == VoicePhase.Listening) { stopVoice(); return }
        if (thinking) return
        if (micGranted) startListeningNow() else showMicRationale = true
    }

    val current = conversations.find { it.id == currentId }
    val messages = current?.messages ?: emptyList()
    val stateLabel = when {
        thinking -> "Thinking"
        vPhase == VoicePhase.Speaking -> "Speaking"
        vPhase == VoicePhase.Listening -> "Listening"
        else -> "Idle"
    }
    val providerReady = ProviderSettings.provider(ctx) != null

    fun runAi(convId: String, history: List<ChatMessage>) {
        val prov = ProviderSettings.provider(ctx) ?: run {
            error = "Add an AI provider key in Settings to enable live replies."
            thinking = false
            return
        }
        thinking = true
        error = null
        note = null
        coreState = CoreState.Thinking
        job = scope.launch {
            val ctxMsgs = history.takeLast(10).map { AiMessage(it.role, it.text) }
            val system = AiMessage("system", "You are ECHO, a calm helpful personal assistant for Nezy on his Redmi A3. Keep replies concise and conversational. Never claim you did something you did not do.")
            val result = prov.chat(listOf(system) + ctxMsgs)
            thinking = false
            result.fold(
                onSuccess = { reply ->
                    val conv = conversations.find { it.id == convId } ?: return@launch
                    val updated = conv.copy(messages = conv.messages + ChatMessage(UUID.randomUUID().toString(), "assistant", reply))
                    persist(listOf(updated) + conversations.filter { it.id != convId })
                    if (voicePrefs.enabled && voicePrefs.autoSpeak) {
                        coreState = CoreState.Speaking
                        engine.speak(reply)
                    } else {
                        coreState = CoreState.Speaking
                        scope.launch {
                            delay(1400)
                            if (!thinking) coreState = CoreState.Idle
                            if (voicePrefs.continuous && voiceSessionActive && micGranted) startListeningNow()
                        }
                    }
                },
                onFailure = { e ->
                    error = e.message ?: "AI request failed."
                    coreState = CoreState.Idle
                }
            )
        }
    }

    fun sendMessage(raw: String) {
        val msg = raw.trim()
        if (msg.isBlank() || thinking) return
        val prov = ProviderSettings.provider(ctx)
        if (prov == null) {
            error = "Add an AI provider key in Settings to enable live replies."
            return
        }
        // Memory shortcut: "remember I like X" -> explicit save, no silent auto-save
        if (msg.startsWith("remember ", ignoreCase = true)) {
            val rest = msg.removePrefix("remember ").removePrefix("Remember ").trim()
            val memResult = MemoryStore(ctx).add(rest, "facts")
            note = memResult.fold(onSuccess = { "Saved to memory." }, onFailure = { it.message })
            text = ""
            return
        }
        text = ""
        val userMsg = ChatMessage(UUID.randomUUID().toString(), "user", msg)
        val convId = currentId ?: run {
            val newConv = Conversation(UUID.randomUUID().toString(), msg.take(28), System.currentTimeMillis(), emptyList())
            persist(listOf(newConv) + conversations)
            currentId = newConv.id
            newConv.id
        }
        val conv = conversations.find { it.id == convId }!!
        val updatedConv = conv.copy(messages = conv.messages + userMsg)
        persist(listOf(updatedConv) + conversations.filter { it.id != convId })
        runAi(convId, updatedConv.messages)
    }

    fun send() { sendMessage(text) }

    fun regenerate() {
        if (thinking) return
        val conv = conversations.find { it.id == currentId } ?: return
        val msgs = conv.messages.toMutableList()
        if (msgs.lastOrNull()?.role == "assistant") msgs.removeAt(msgs.lastIndex)
        val lastUser = msgs.lastOrNull { it.role == "user" } ?: return
        persist(listOf(conv.copy(messages = msgs)) + conversations.filter { it.id != conv.id })
        runAi(conv.id, msgs)
    }

    fun newConversation() {
        if (thinking) return
        val c = Conversation(UUID.randomUUID().toString(), "New chat", System.currentTimeMillis(), emptyList())
        persist(listOf(c) + conversations)
        currentId = c.id
        error = null
        note = null
        showHistory = false
    }

    LaunchedEffect(engine) {
        engine.setSpeechRate(voicePrefs.speed)
        engine.setVoiceName(voicePrefs.ttsVoice)
        launch { engine.partials.collect { partialText = it } }
        launch { engine.errors.collect { error = it } }
        launch { engine.results.collect { heard -> if (!thinking) sendMessage(heard) } }
        launch { engine.utteranceDone.collect { if (voicePrefs.continuous && voiceSessionActive) startListeningNow() } }
    }

    LaunchedEffect(vPhase) {
        coreState = when (vPhase) {
            VoicePhase.Listening -> CoreState.Listening
            VoicePhase.Speaking -> CoreState.Speaking
            VoicePhase.Idle -> if (thinking) CoreState.Thinking else CoreState.Idle
        }
    }

    DisposableEffect(engine, ctx) {
        val activity = ctx as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                voicePrefs = VoiceSettings.load(ctx)
                micGranted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                engine.setSpeechRate(voicePrefs.speed)
                engine.setVoiceName(voicePrefs.ttsVoice)
                val sp = ctx.getSharedPreferences("echo_settings", android.content.Context.MODE_PRIVATE)
                val ts = sp.getLong("wake_triggered_at", 0L)
                if (ts > 0L) {
                    sp.edit().putLong("wake_triggered_at", 0L).apply()
                    if (voicePrefs.wakeEnabled) {
                        note = "Heard \"" + voicePrefs.wakePhrase + "\" - ECHO is listening."
                        if (micGranted) startListeningNow() else error = "Microphone permission needed for voice. Tap the mic and allow it, or grant it in Android Settings > Apps > ECHO > Permissions."
                    }
                }
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose {
            activity?.lifecycle?.removeObserver(observer)
            engine.shutdown()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("ECHO", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text("Personal AI assistant - Stage 3", style = MaterialTheme.typography.labelMedium, color = EchoColors.Muted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clip(CircleShape).background(Color(0xFF1E2A36)).border(1.dp, EchoColors.Border, CircleShape).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(EchoColors.Cyan))
                    Text(stateLabel, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Settings", tint = MaterialTheme.colorScheme.onBackground) }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(22.dp), modifier = Modifier.border(1.dp, EchoColors.Border, RoundedCornerShape(22.dp))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EchoCore(state = if (thinking) CoreState.Thinking else coreState, reduced = reduced)
                Text(when { thinking -> "Thinking..."; vPhase == VoicePhase.Listening -> "Listening... speak now."; vPhase == VoicePhase.Speaking -> "Speaking..."; else -> "Good evening, Nezy. I am ECHO - ready when you are." }, style = MaterialTheme.typography.titleMedium)
                Text("Stage 3: tap the mic to talk, replies can be spoken. Wake phrase is a prototype - the mic button always works.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.Muted)
            }
        }

        if (!providerReady) {
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live replies are off", style = MaterialTheme.typography.titleMedium)
                    Text("Add an AI provider key in Settings to enable live replies.", color = EchoColors.Muted)
                    Button(onClick = onOpenSettings) { Text("Open Settings") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { showHistory = !showHistory }) { Icon(Icons.Filled.History, "History") }
            Text("Conversation", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { newConversation() }) { Icon(Icons.Filled.Add, "New"); Spacer(Modifier.size(4.dp)); Text("New chat") }
        }

        if (showHistory) {
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (conversations.isEmpty()) Text("No conversations yet - send a message to start one.", modifier = Modifier.padding(8.dp), color = EchoColors.Muted)
                    conversations.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { currentId = c.id; showHistory = false }, modifier = Modifier.weight(1f)) {
                                Text((if (c.id == currentId) "> " else "") + c.title, maxLines = 1)
                            }
                            TextButton(onClick = { renameTarget = c; renameText = c.title }) { Text("Rename") }
                        }
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            Text("No messages yet. Try starting with \"remember I like ...\" to save a memory, or ask ECHO a question once a provider key is set.", color = EchoColors.Muted)
        }
        messages.forEach { m ->
            val isUser = m.role == "user"
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isUser) Color(0xFF1E2A36) else EchoColors.Glass),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isUser) "Nezy" else "ECHO", style = MaterialTheme.typography.labelMedium, color = EchoColors.Cyan)
                    Text(m.text)
                    if (!isUser) {
                        TextButton(onClick = {
                            val memResult = MemoryStore(ctx).add(m.text, "custom")
                            note = memResult.fold(onSuccess = { "Saved this reply to memory." }, onFailure = { it.message })
                        }) { Icon(Icons.Filled.Save, "Save"); Spacer(Modifier.size(4.dp)); Text("Save to memory") }
                    }
                }
            }
        }

        if (thinking) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = EchoColors.Cyan)
                Text("Thinking...", color = EchoColors.Muted)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { job?.cancel(); thinking = false; stopVoice(); coreState = CoreState.Idle }) { Icon(Icons.Filled.Close, "Stop"); Spacer(Modifier.size(4.dp)); Text("Stop") }
            }
        }
        if (!thinking && messages.any { it.role == "assistant" }) {
            TextButton(onClick = { regenerate() }) { Icon(Icons.Filled.Refresh, "Regenerate"); Spacer(Modifier.size(4.dp)); Text("Regenerate last reply") }
        }
        if (error != null) Text(error!!, color = Color(0xFFFF9D9D))
        if (note != null) Text(note!!, color = EchoColors.IceDim)

        OutlinedTextField(
            value = text, onValueChange = { text = it },
            placeholder = { Text("Ask ECHO...") },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            trailingIcon = {
                IconButton(onClick = { send() }) { Icon(Icons.Filled.Send, "Send") }
            }
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onMicTapped() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Mic, "Mic"); Spacer(Modifier.size(8.dp))
                    Text(if (vPhase == VoicePhase.Listening) "Stop listening" else "Tap mic to talk")
                }
                if (vPhase == VoicePhase.Listening || vPhase == VoicePhase.Speaking) {
                    OutlinedButton(onClick = { stopVoice() }) { Text("Stop") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text("Continuous", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.continuous, onCheckedChange = { on ->
                        val updated = voicePrefs.copy(continuous = on)
                        voicePrefs = updated
                        VoiceSettings.save(ctx, updated)
                        if (on && !thinking) {
                            if (micGranted) startListeningNow() else showMicRationale = true
                        }
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text("Auto-speak", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.autoSpeak, onCheckedChange = { on ->
                        val updated = voicePrefs.copy(autoSpeak = on)
                        voicePrefs = updated
                        VoiceSettings.save(ctx, updated)
                        if (!on) engine.stopSpeaking()
                    })
                }
            }
            if (partialText.isNotBlank()) Text("Hearing: " + partialText, color = EchoColors.IceDim)
            when {
                !voicePrefs.enabled -> Text("Voice is off. Turn it on in Settings > Voice.", color = EchoColors.Muted)
                !recognizerAvailable -> Text("Speech recognition not available on this device - you can still type messages.", color = EchoColors.Muted)
                !micGranted -> Text("Microphone permission not granted yet - tap the mic to allow it.", color = EchoColors.Muted)
                !ttsReady -> Text("Text-to-speech is not ready yet (or not available on this device). Listening still works.", color = EchoColors.Muted)
            }
            if (voicePrefs.wakeEnabled) {
                Text("Wake prototype on for \"" + voicePrefs.wakePhrase + "\" - listening in short bursts with a persistent notification. Prototype only; the mic above always works.", color = EchoColors.Muted)
            }
        }

        Text("Quick actions", style = MaterialTheme.typography.titleMedium)
        val actions = listOf("Research" to onOpenExplore, "Manage tasks" to onOpenTasks, "Open apps" to onOpenExplore, "Create reminder" to onOpenTasks, "Analyze image" to onOpenExplore)
        actions.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (label, action) ->
                    Card(onClick = action, colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
                        Box(Modifier.fillMaxWidth().padding(14.dp)) { Text(label, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Tip: start a message with \"remember I like...\" to save that to memory (you approve every save, nothing is stored silently).", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename conversation") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, label = { Text("Title") }) },
            confirmButton = {
                TextButton(onClick = {
                    val t = renameTarget!!
                    val title = renameText.trim().ifBlank { t.title }
                    persist(conversations.map { if (it.id == t.id) it.copy(title = title) else it })
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            title = { Text("Allow microphone?") },
            text = { Text("ECHO uses the microphone only when you tap the mic, or while the wake-phrase prototype is ON in Settings. Audio is handled by Android's speech service, and the recognized text is sent to the AI provider you configured in Settings when you send it. Nothing is recorded silently, and no audio is saved by ECHO. You can turn this off anytime in Android Settings > Apps > ECHO > Permissions.") },
            confirmButton = {
                TextButton(onClick = {
                    showMicRationale = false
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showMicRationale = false }) { Text("Not now") } }
        )
    }
}

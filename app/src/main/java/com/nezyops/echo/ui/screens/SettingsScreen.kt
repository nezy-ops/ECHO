package com.nezyops.echo.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nezyops.echo.core.AndroidVoiceEngine
import com.nezyops.echo.core.ProviderSettings
import com.nezyops.echo.core.VoicePrefs
import com.nezyops.echo.core.VoiceSettings
import com.nezyops.echo.core.WakeListenService
import androidx.compose.runtime.collectAsState
import androidx.core.content.ContextCompat
import com.nezyops.echo.ui.EchoColors
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(reduced: Boolean, onToggleReduced: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var baseUrl by remember { mutableStateOf(ProviderSettings.baseUrl(ctx)) }
    var model by remember { mutableStateOf(ProviderSettings.model(ctx)) }
    var fallback by remember { mutableStateOf(ProviderSettings.fallbackModel(ctx)) }
    var apiKey by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(ProviderSettings.hasKey(ctx)) }
    var status by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var voicePrefs by remember { mutableStateOf(VoiceSettings.load(ctx)) }
    var wakePhraseText by remember { mutableStateOf(voicePrefs.wakePhrase) }
    var micGrantedState by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var voiceMsg by remember { mutableStateOf("") }
    var pendingWakeStart by remember { mutableStateOf(false) }
    var voiceExpanded by remember { mutableStateOf(false) }
    val settingsEngine = remember { AndroidVoiceEngine(ctx.applicationContext) }
    val settingsTtsReady by settingsEngine.ttsReady.collectAsState()
    val settingsVoices by settingsEngine.voices.collectAsState()

    fun persistVoice(prefs: VoicePrefs) {
        voicePrefs = prefs
        VoiceSettings.save(ctx, prefs)
        settingsEngine.setSpeechRate(prefs.speed)
        settingsEngine.setVoiceName(prefs.ttsVoice)
    }

    fun stopWake() {
        try { ctx.stopService(Intent(ctx, WakeListenService::class.java)) } catch (_: Exception) { }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        voiceMsg = if (granted) "Notifications allowed - the wake prototype can show its persistent notification." else "Notifications not allowed, so the wake prototype notification may be hidden. You can allow it in Android Settings > Apps > ECHO > Notifications."
    }

    fun startWake() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, WakeListenService::class.java))
            voiceMsg = "Wake prototype ON - ECHO listens in short bursts for \"" + voicePrefs.wakePhrase + "\" with a persistent notification. Android or battery saver may stop it; the Home mic button always works."
        } catch (e: Exception) {
            voiceMsg = "Could not start wake listening: " + (e.message ?: "service error") + ". Use the mic button on Home instead."
        }
    }

    val micVoiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGrantedState = granted
        if (granted) {
            voiceMsg = "Microphone allowed."
            if (pendingWakeStart) { pendingWakeStart = false; startWake() }
        } else {
            pendingWakeStart = false
            voiceMsg = "Microphone permission denied. Voice needs it - grant it here or in Android Settings > Apps > ECHO > Permissions. Typing still works."
        }
    }

    fun setWake(on: Boolean) {
        if (on) {
            if (!voicePrefs.enabled) { voiceMsg = "Turn Voice on first, then wake listening."; return }
            val phrase = wakePhraseText.trim().ifBlank { "Hey Echo" }
            wakePhraseText = phrase
            persistVoice(voicePrefs.copy(wakeEnabled = true, wakePhrase = phrase))
            micGrantedState = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (micGrantedState) startWake() else { pendingWakeStart = true; micVoiceLauncher.launch(Manifest.permission.RECORD_AUDIO) }
        } else {
            persistVoice(voicePrefs.copy(wakeEnabled = false))
            stopWake()
            voiceMsg = "Wake prototype off."
        }
    }

    LaunchedEffect(settingsEngine) {
        settingsEngine.setSpeechRate(voicePrefs.speed)
        settingsEngine.setVoiceName(voicePrefs.ttsVoice)
        settingsEngine.errors.collect { voiceMsg = it }
    }

    DisposableEffect(settingsEngine) {
        onDispose { settingsEngine.shutdown() }
    }

    fun saveAll(saveKey: Boolean): Boolean {
        if (baseUrl.trim().isBlank() || model.trim().isBlank()) {
            status = "Base URL and Model are needed before live replies work."
            return false
        }
        ProviderSettings.saveConfig(ctx, baseUrl, model, fallback)
        if (saveKey) {
            if (apiKey.trim().isNotBlank()) ProviderSettings.setApiKey(ctx, apiKey)
            apiKey = ""
        }
        hasKey = ProviderSettings.hasKey(ctx)
        status = "Saved."
        return true
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        ListItem(
            headlineContent = { Text("Low-resource / reduced animation") },
            supportingContent = { Text("Keeps ECHO smooth on the Redmi A3 (3GB RAM).") },
            trailingContent = { Switch(checked = reduced, onCheckedChange = { onToggleReduced() }) }
        )

        Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("AI provider", style = MaterialTheme.typography.titleMedium)
                Text(if (hasKey) "Key is set (stored encrypted on this phone, never in code)." else "No key yet - live replies stay off until you add one.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
                OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL") }, placeholder = { Text("https://api.openai.com/v1") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, placeholder = { Text("e.g. gpt-4o-mini") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = fallback, onValueChange = { fallback = it }, label = { Text("Fallback model (optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(
                    value = apiKey, onValueChange = { apiKey = it },
                    label = { Text("API key") }, placeholder = { Text(if (hasKey) "Leave blank to keep saved key" else "Paste your provider key here") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { saveAll(true) }) { Text("Save") }
                    OutlinedButton(onClick = {
                        ProviderSettings.clearApiKey(ctx)
                        hasKey = false
                        status = "Key cleared."
                    }) { Text("Clear key") }
                }
                OutlinedButton(onClick = {
                    if (!saveAll(true)) return@OutlinedButton
                    val prov = ProviderSettings.provider(ctx)
                    if (prov == null) { status = "No key/model set."; return@OutlinedButton }
                    testing = true
                    status = "Testing connection..."
                    scope.launch {
                        val result = prov.testConnection()
                        testing = false
                        status = result.fold(onSuccess = { it }, onFailure = { it.message ?: "Test failed." })
                    }
                }, enabled = !testing) { Text(if (testing) "Testing..." else "Test connection") }
                if (status != null) Text(status!!, color = EchoColors.IceDim)
                Text("Your key is sent only to the provider you set, over HTTPS, and is never shown in chat or logs.", style = MaterialTheme.typography.labelSmall, color = EchoColors.Muted)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Voice", style = MaterialTheme.typography.titleMedium)
                Text("Real Android speech: tap the mic on Home to talk, ECHO can speak replies back. No fake voice - if the mic, speech service or text-to-speech is missing, the app says so.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Enable voice", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.enabled, onCheckedChange = { on ->
                        if (on) persistVoice(voicePrefs.copy(enabled = true))
                        else { persistVoice(voicePrefs.copy(enabled = false, wakeEnabled = false)); stopWake(); settingsEngine.stopAll() }
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Speak AI replies (auto-speak)", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.autoSpeak, onCheckedChange = { on -> persistVoice(voicePrefs.copy(autoSpeak = on)); if (!on) settingsEngine.stopSpeaking() }, enabled = voicePrefs.enabled)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Continuous conversation (listen again after a reply)", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.continuous, onCheckedChange = { on -> persistVoice(voicePrefs.copy(continuous = on)) }, enabled = voicePrefs.enabled)
                }
                Text("Speaking speed: " + String.format("%.1fx", voicePrefs.speed), style = MaterialTheme.typography.bodyMedium)
                Slider(value = voicePrefs.speed, onValueChange = { persistVoice(voicePrefs.copy(speed = it)) }, valueRange = 0.5f..2.0f, enabled = voicePrefs.enabled)
                Text("Voice: " + (voicePrefs.ttsVoice ?: "Android default"), style = MaterialTheme.typography.bodyMedium)
                if (settingsVoices.isEmpty()) {
                    Text(if (settingsTtsReady) "Android text-to-speech lists no extra voices." else "Loading voices - text-to-speech is not ready yet (or not available on this device).", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
                } else {
                    Box {
                        OutlinedButton(onClick = { voiceExpanded = true }, enabled = voicePrefs.enabled && settingsTtsReady) { Text("Choose voice") }
                        DropdownMenu(expanded = voiceExpanded, onDismissRequest = { voiceExpanded = false }) {
                            DropdownMenuItem(text = { Text("Android default") }, onClick = { voiceExpanded = false; persistVoice(voicePrefs.copy(ttsVoice = null)) })
                            settingsVoices.forEach { v ->
                                DropdownMenuItem(text = { Text(v) }, onClick = { voiceExpanded = false; persistVoice(voicePrefs.copy(ttsVoice = v)) })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        settingsEngine.setSpeechRate(voicePrefs.speed)
                        settingsEngine.setVoiceName(voicePrefs.ttsVoice)
                        settingsEngine.speak("Hello Nezy, I am ECHO. Voice is working.")
                    }, enabled = voicePrefs.enabled && settingsTtsReady) { Text("Test voice") }
                    OutlinedButton(onClick = { settingsEngine.stopSpeaking() }) { Text("Stop speaking") }
                }
                HorizontalDivider(color = EchoColors.Border)
                Text("Wake phrase (prototype)", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = wakePhraseText, onValueChange = { wakePhraseText = it }, label = { Text("Wake phrase") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val phrase = wakePhraseText.trim().ifBlank { "Hey Echo" }
                        wakePhraseText = phrase
                        val wasOn = voicePrefs.wakeEnabled
                        persistVoice(voicePrefs.copy(wakePhrase = phrase))
                        voiceMsg = "Wake phrase saved: \"" + phrase + "\""
                        if (wasOn) { stopWake(); startWake() }
                    }) { Text("Save wake phrase") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Wake listening prototype", modifier = Modifier.weight(1f))
                    Switch(checked = voicePrefs.wakeEnabled, onCheckedChange = { on -> setWake(on) }, enabled = voicePrefs.enabled)
                }
                Text("Prototype only, Nezy: ECHO listens in short bursts via a foreground service with a persistent notification, and checks for your phrase. Android does not give a normal app reliable always-on wake-word, and battery saver may stop this. If the phrase is heard, ECHO opens (or shows its notification for you to tap). The mic button on Home always works. No silent recording - audio is not saved by ECHO.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
                HorizontalDivider(color = EchoColors.Border)
                Text("Microphone permission: " + if (micGrantedState) "Allowed" else "Not granted", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        micGrantedState = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (!micGrantedState) micVoiceLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }) { Text("Grant / refresh") }
                    OutlinedButton(onClick = {
                        try {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                            ctx.startActivity(intent)
                        } catch (_: Exception) { voiceMsg = "Could not open app settings. Open Android Settings > Apps > ECHO > Permissions yourself." }
                    }) { Text("Open app permissions") }
                }
                Text("Privacy: audio goes to Android's speech service on this phone. Recognized text is sent only to the AI provider you configured above, when you send a message. ECHO does not save audio.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
                if (voiceMsg.isNotBlank()) Text(voiceMsg, color = EchoColors.IceDim)
            }
        }
        PlannedCard("Android control", "Planned - Stage 4", "App launching, intents, Shizuku/Accessibility/Notification access - each permission explained.")
        PlannedCard("Autonomous tasks", "Planned - Stage 5", "Planning + execution with approvals before sensitive actions.")
    }
}

@Composable fun PlannedCard(title: String, badge: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(badge, color = EchoColors.Cyan, style = MaterialTheme.typography.labelMedium)
            Text(body)
        }
    }
}

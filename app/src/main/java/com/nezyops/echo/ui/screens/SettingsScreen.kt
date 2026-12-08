package com.nezyops.echo.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nezyops.echo.core.ProviderSettings
import com.nezyops.echo.ui.EchoColors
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

        PlannedCard("Voice + wake phrase", "Planned - Stage 3", "Speech, voice selection, speed and Hey Echo with honest background limits.")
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

package com.nezyops.echo.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nezyops.echo.core.AiMessage
import com.nezyops.echo.core.ProviderSettings
import com.nezyops.echo.core.ResearchStore
import com.nezyops.echo.ui.EchoColors
import kotlinx.coroutines.launch

@Composable
fun ExploreScreen(onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var research by remember { mutableStateOf(ResearchStore(ctx).loadResearch()) }
    var sources by remember { mutableStateOf(ResearchStore(ctx).loadSources()) }
    var url by remember { mutableStateOf("") }
    var srcNote by remember { mutableStateOf("") }
    val store = remember { ResearchStore(ctx) }
    val ready = ProviderSettings.provider(ctx) != null

    fun refresh() {
        research = store.loadResearch()
        sources = store.loadSources()
    }

    fun runResearch() {
        val q = query.trim()
        if (q.isBlank() || thinking) return
        val prov = ProviderSettings.provider(ctx) ?: run {
            error = "Connect an AI provider to research."
            return
        }
        thinking = true
        error = null
        scope.launch {
            val system = AiMessage("system", "You are ECHO's research assistant. Answer the research question concisely, separate verified facts from estimates, and end with a short list of sources with URLs where you know them. Be honest about uncertainty.")
            val user = AiMessage("user", "Research: " + q)
            val result = prov.chat(listOf(system, user))
            thinking = false
            result.fold(
                onSuccess = { summary -> store.addResearch(q, summary); query = ""; refresh() },
                onFailure = { e -> error = e.message ?: "Research failed." }
            )
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Explore - Research", style = MaterialTheme.typography.headlineSmall)

        if (!ready) {
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(20.dp))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Connect a provider to research", style = MaterialTheme.typography.titleMedium, color = EchoColors.Cyan)
                    Text("Research runs through your AI provider. Add an AI provider key in Settings to enable live research - ECHO shows no fake results in the meantime.")
                    Button(onClick = onOpenSettings) { Text("Open Settings") }
                }
            }
        } else {
            Text("Research uses your AI provider's knowledge, not live browsing - always verify the linked sources.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("What should ECHO research?") },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { runResearch() }),
            trailingIcon = { IconButton(onClick = { runResearch() }) { Icon(Icons.Filled.Search, "Research") } }
        )
        if (thinking) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = EchoColors.Cyan)
                Text("Researching...", color = EchoColors.Muted)
            }
        }
        if (error != null) Text(error!!, color = androidx.compose.ui.graphics.Color(0xFFFF9D9D))

        Text("Research history", style = MaterialTheme.typography.titleMedium)
        if (research.isEmpty()) Text("Nothing researched yet.", color = EchoColors.Muted)
        research.forEach { r ->
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(r.query, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { store.deleteResearch(r.id); refresh() }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                    Text(r.summary)
                    Text("Source: AI provider summary - verify links before trusting.", style = MaterialTheme.typography.labelSmall, color = EchoColors.Muted)
                }
            }
        }

        Text("Saved sources", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = url, onValueChange = { url = it }, placeholder = { Text("Paste source link (https://...)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
        OutlinedTextField(value = srcNote, onValueChange = { srcNote = it }, placeholder = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
        Button(onClick = {
            if (url.trim().isNotBlank()) { store.addSource(url, srcNote); url = ""; srcNote = ""; refresh() }
        }) { Text("Save source") }
        if (sources.isEmpty()) Text("No saved sources yet.", color = EchoColors.Muted)
        sources.forEach { s ->
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(16.dp))) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.url, color = EchoColors.Cyan)
                        if (s.note.isNotBlank()) Text(s.note, color = EchoColors.Muted)
                    }
                    IconButton(onClick = { store.deleteSource(s.id); refresh() }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            }
        }
    }
}

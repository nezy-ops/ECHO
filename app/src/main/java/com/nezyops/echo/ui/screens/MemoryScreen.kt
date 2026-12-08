package com.nezyops.echo.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nezyops.echo.core.MemoryItem
import com.nezyops.echo.core.MemoryStore
import com.nezyops.echo.ui.EchoColors

val MEMORY_CATEGORIES = listOf("preferences", "facts", "projects", "custom")

@Composable
fun MemoryScreen() {
    val ctx = LocalContext.current
    val store = remember { MemoryStore(ctx) }
    var items by remember { mutableStateOf(store.load()) }
    var enabled by remember { mutableStateOf(store.enabled) }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var newText by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("facts") }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    var editText by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("facts") }
    var confirmClear by remember { mutableStateOf(false) }

    fun refresh() { items = store.load() }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val result = store.importJson(text)
                message = result.fold(onSuccess = { "Imported " + it + " memories (credential-looking items skipped)." }, onFailure = { it.message })
                refresh()
            } catch (_: Exception) {
                message = "Import failed: could not read that file."
            }
        }
    }

    val filtered = remember(items, search, category) {
        var out = if (search.isNotBlank()) store.search(search) else items
        if (category != "All") out = out.filter { it.category == category }
        out
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Memory", style = MaterialTheme.typography.headlineSmall)
        Text("Only you approve what gets saved. ECHO never stores passwords, keys or secrets as memory.", style = MaterialTheme.typography.bodySmall, color = EchoColors.Muted)

        ListItem(
            headlineContent = { Text("Memory enabled") },
            supportingContent = { Text("Turn off to pause remembering (saved memories stay on this phone).") },
            trailingContent = { Switch(checked = enabled, onCheckedChange = { enabled = it; store.enabled = it }) }
        )

        OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search memories...") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = category == "All", onClick = { category = "All" }, label = { Text("All") })
            MEMORY_CATEGORIES.forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(18.dp))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add a memory", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = newText, onValueChange = { newText = it }, placeholder = { Text("e.g. I like short replies") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = {
                    val result = store.add(newText, newCategory)
                    message = result.fold(onSuccess = { "Saved." }, onFailure = { it.message })
                    if (result.isSuccess) newText = ""
                    refresh()
                }))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MEMORY_CATEGORIES.forEach { c ->
                        FilterChip(selected = newCategory == c, onClick = { newCategory = c }, label = { Text(c) })
                    }
                }
                Button(onClick = {
                    val result = store.add(newText, newCategory)
                    message = result.fold(onSuccess = { "Saved." }, onFailure = { it.message })
                    if (result.isSuccess) newText = ""
                    refresh()
                }) { Text("Save memory") }
            }
        }

        if (message != null) Text(message!!, color = EchoColors.IceDim)

        Text("Saved (" + filtered.size + ")", style = MaterialTheme.typography.titleMedium)
        if (filtered.isEmpty()) Text("No memories found.", color = EchoColors.Muted)
        filtered.forEach { m ->
            Card(colors = CardDefaults.cardColors(containerColor = EchoColors.Glass), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().border(1.dp, EchoColors.Border, RoundedCornerShape(16.dp))) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(m.text)
                        Text(m.category, style = MaterialTheme.typography.labelSmall, color = EchoColors.Cyan)
                    }
                    TextButton(onClick = { editing = m; editText = m.text; editCategory = m.category }) { Text("Edit") }
                    IconButton(onClick = { store.delete(m.id); refresh() }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "ECHO memory export")
                    putExtra(Intent.EXTRA_TEXT, store.exportJson())
                }
                ctx.startActivity(Intent.createChooser(intent, "Share memory export"))
            }) { Text("Export") }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) { Text("Import") }
        }
        OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("Clear all memories") }
    }

    if (editing != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editText, onValueChange = { editText = it }, label = { Text("Memory") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MEMORY_CATEGORIES.forEach { c ->
                            FilterChip(selected = editCategory == c, onClick = { editCategory = c }, label = { Text(c) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val result = store.update(editing!!.id, editText, editCategory)
                    message = result.fold(onSuccess = { "Updated." }, onFailure = { it.message })
                    if (result.isSuccess) { editing = null; refresh() }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all memories?") },
            text = { Text("This deletes every saved memory on this phone. Export first if you want a copy.") },
            confirmButton = { TextButton(onClick = { store.clearAll(); refresh(); confirmClear = false; message = "All memories cleared." }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

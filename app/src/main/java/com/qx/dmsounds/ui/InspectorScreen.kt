package com.qx.dmsounds.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.storage.InspectorEntry
import java.text.DateFormat
import java.util.Date

/**
 * Milestone 1: shows what Instagram exposes to Android for each notification, so we can tell whether
 * conversations can be identified by a stable ID or only by name. Everything stays on the phone.
 */
@Composable
fun InspectorScreen(
    entries: List<InspectorEntry>,
    enabled: Boolean,
    onSetEnabled: (Boolean) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopBar("Notification inspector", onBack = onBack) {
                TextButton(onClick = onClear, enabled = entries.isNotEmpty()) { Text("Clear") }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard("How to test") {
                    Hint("1. Grant notification access on the home screen.\n2. Ask a friend to send you a DM (keep Instagram closed).\n3. Each Instagram notification appears below.\n\nLook at “→ identifiers”: a shortcut, locus, tag or person ID means the conversation can be identified reliably. Message text is never shown or saved — only its length.")
                    SwitchRow("Record notifications", "Keeps the last 40, on this phone only", enabled, onSetEnabled)
                    if (entries.isNotEmpty()) {
                        TextButton(onClick = { copy(context, entries.joinToString("\n\n") { it.asText() }) }) {
                            Text("Copy all to clipboard")
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                item { Hint("No Instagram notifications recorded yet.") }
            }
            items(entries, key = { it.time.toString() + it.fields.hashCode() }) { entry ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.summary, style = MaterialTheme.typography.titleSmall)
                        Hint(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(entry.time)) + " · " + entry.packageName)
                        SelectionContainer {
                            Column {
                                entry.fields.forEach { f ->
                                    Text(
                                        "${f.name} = ${f.value}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { copy(context, entry.asText()) }) { Text("Copy") }
                    }
                }
            }
        }
    }
}

private fun InspectorEntry.asText(): String = buildString {
    appendLine("# $summary @ ${Date(time)} ($packageName)")
    fields.forEach { appendLine("${it.name} = ${it.value}") }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("Instagram notification metadata", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

package com.qx.dmsounds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import com.qx.dmsounds.conversations.MatchKeys
import java.text.DateFormat
import java.util.Date

private enum class Filter(val label: String) { ALL("All"), DMS("DMs"), GROUPS("Groups") }

/**
 * Search and pick a DM or group. The list is built from Instagram notifications received on this
 * phone (Instagram offers personal accounts no way to list or search conversations).
 */
@Composable
fun ConversationPickerScreen(
    detected: List<DetectedConversation>,
    rules: List<Conversation>,
    onPick: (DetectedConversation) -> Unit,
    onOpenRule: (Conversation) -> Unit,
    onAddByName: (String) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }

    val q = query.trim().lowercase()
    val results = detected.filter { det ->
        (filter == Filter.ALL || (filter == Filter.GROUPS) == det.isGroup) &&
            (q.isEmpty() || det.label.lowercase().contains(q) || det.identifiers.any { MatchKeys.valueOf(it).contains(q) })
    }
    fun ruleFor(det: DetectedConversation) = rules.firstOrNull { r -> r.matchKeys.any { it in det.identifiers } }

    Scaffold(topBar = { TopBar("Choose a conversation", onBack = onBack) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by name or username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.forEach { f ->
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                    }
                }
            }
            if (results.isEmpty()) {
                item {
                    SectionCard(if (detected.isEmpty()) "Waiting for a DM…" else "No match") {
                        Hint(
                            if (detected.isEmpty()) "Conversations appear here as soon as one of their notifications arrives. This list updates live."
                            else "Only conversations that sent you a notification since setup are listed.",
                        )
                        if (query.isNotBlank()) {
                            OutlinedButton(onClick = { onAddByName(query.trim()) }) { Text("Add “${query.trim()}” by name") }
                        }
                    }
                }
            }
            items(results, key = { it.identifiers.first() }) { det ->
                val rule = ruleFor(det)
                OutlinedCard(
                    Modifier.fillMaxWidth().clickable { if (rule != null) onOpenRule(rule) else onPick(det) },
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(det.label, style = MaterialTheme.typography.bodyLarge)
                            Hint(
                                (if (det.isGroup) "Group" else "DM") + " · last message " +
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(det.lastSeen)),
                            )
                            if (det.identifiers.none(MatchKeys::isStable)) Hint("Identified by name only")
                        }
                        Text(
                            if (rule != null) "♪ ${rule.soundName ?: "set up"}" else "Choose ›",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

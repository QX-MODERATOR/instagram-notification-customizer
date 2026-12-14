package com.qx.dmsounds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.MatchKeys

@Composable
fun ConversationScreen(
    initial: Conversation,
    isNew: Boolean,
    savedCount: Int,
    /** Opens saved messages; receives the current edits so they are kept (saved) first. */
    onOpenMessages: (Conversation) -> Unit,
    onSave: (Conversation) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.displayName) }
    var keys by remember { mutableStateOf(initial.matchKeys.map(MatchKeys::normalize)) }
    var soundUri by remember { mutableStateOf(initial.soundUri) }
    var soundName by remember { mutableStateOf(initial.soundName) }
    var saveMessages by remember { mutableStateOf(initial.saveMessages) }
    var newKey by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    // A rule created by name gets that name as its match key, so "Add by name" just works.
    val effectiveKeys = keys.ifEmpty { listOfNotNull(name.trim().takeIf { it.isNotEmpty() }?.let { MatchKeys.normalize(it) }) }
    val canSave = name.isNotBlank() && effectiveKeys.isNotEmpty()
    fun current() = initial.copy(
        displayName = name, matchKeys = effectiveKeys, soundUri = soundUri, soundName = soundName, saveMessages = saveMessages,
    )

    Scaffold(topBar = { TopBar(if (isNew) "New conversation" else "Edit conversation", onBack = onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionCard("Matches notifications with") {
                if (keys.isEmpty()) {
                    Hint(
                        if (name.isBlank()) "Add a name or ID below."
                        else "Will match the name “${name.trim()}” as shown in Instagram's notification.",
                    )
                }
                keys.forEach { key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(describeKey(key), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { keys = keys - key }) { Text("Remove") }
                    }
                }
                if (effectiveKeys.isNotEmpty() && effectiveKeys.none(MatchKeys::isStable)) {
                    Text(
                        "Name-only matching: it stops working if this person changes their Instagram name. " +
                            "Check the Inspector for a stable ID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newKey,
                        onValueChange = { newKey = it },
                        label = { Text("Name, or kind:value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        enabled = newKey.isNotBlank(),
                        onClick = {
                            keys = (keys + MatchKeys.normalize(newKey)).distinct()
                            newKey = ""
                        },
                    ) { Text("Add") }
                }
                Hint("Plain text matches the sender/conversation name. Paste an ID from the Inspector as e.g. shortcut:1234…")
            }

            SoundPicker(
                soundUri = soundUri,
                soundName = soundName,
                onPicked = { uri, n -> soundUri = uri; soundName = n },
                onClear = { soundUri = null; soundName = null },
            )

            SectionCard("Store messages") {
                SwitchRow(
                    "Save this conversation's messages",
                    "Messages are saved as their notifications arrive, encrypted on this phone. " +
                        "Earlier history can't be fetched, and messages you read inside Instagram before a notification shows may be missed.",
                    saveMessages,
                ) { saveMessages = it }
                if (!isNew) {
                    OutlinedButton(enabled = canSave, onClick = { onOpenMessages(current()) }) { Text("View saved messages ($savedCount)") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = canSave,
                    onClick = {
                        onSave(current())
                    },
                ) { Text("Save") }
                if (!isNew) {
                    if (confirmDelete) {
                        TextButton(onClick = onDelete) { Text("Really delete?", color = MaterialTheme.colorScheme.error) }
                    } else {
                        TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

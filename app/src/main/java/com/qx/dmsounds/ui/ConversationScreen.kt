package com.qx.dmsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.ui.components.ActionRow
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.Avatar
import com.qx.dmsounds.ui.components.Divider
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.GradientButton
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.PillField
import com.qx.dmsounds.ui.components.SectionLabel
import com.qx.dmsounds.ui.components.SettingRow
import com.qx.dmsounds.ui.components.SoftButton
import com.qx.dmsounds.ui.components.TopBar
import com.qx.dmsounds.ui.theme.Brand

@Composable
fun ConversationScreen(
    initial: Conversation,
    isNew: Boolean,
    savedCount: Int,
    /** Whether the optional chat reader (Accessibility) is switched on. */
    chatReaderEnabled: Boolean,
    /** Opens saved messages; receives the current edits so they are kept (saved) first. */
    onOpenMessages: (Conversation) -> Unit,
    onSave: (Conversation) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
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

    AppBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            TopBar(if (isNew) "New sound" else "Edit sound", onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero: avatar + editable name
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(name.ifBlank { "?" }, initial.isGroup, 96.dp)
                    Spacer(Modifier.size(12.dp))
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(color = Brand.Text, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Brand.Pink),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.Center) {
                                if (name.isEmpty()) {
                                    Text("Name", style = MaterialTheme.typography.headlineSmall, color = Brand.TextFaint)
                                }
                                inner()
                            }
                        },
                    )
                    Muted(if (initial.isGroup) "Group chat · tap the name to rename" else "Direct message · tap the name to rename", color = Brand.TextFaint)
                }

                SoundPicker(
                    soundUri = soundUri,
                    soundName = soundName,
                    onPicked = { uri, n -> soundUri = uri; soundName = n },
                    onClear = { soundUri = null; soundName = null },
                )

                SectionLabel("Messages")
                GlassCard {
                    SettingRow(
                        Icons.Rounded.Lock, "Save messages",
                        "Store this chat's incoming messages, encrypted on this phone",
                        saveMessages, tint = Brand.Violet,
                    ) { saveMessages = it }
                    if (saveMessages) {
                        Divider()
                        if (chatReaderEnabled) {
                            val last by com.qx.dmsounds.notifications.InstagramChatReader.lastScan
                                .collectAsStateWithLifecycle()
                            ReaderStatusRow(last)
                        } else {
                            ActionRow(
                                Icons.Rounded.Visibility,
                                "Save my messages too",
                                "Off · only the other side is saved (from notifications). Tap to turn on",
                                Brand.Amber,
                            ) { openChatReaderSettings(context) }
                        }
                    }
                    if (!isNew || savedCount > 0) {
                        Divider()
                        ActionRow(Icons.AutoMirrored.Rounded.Chat, "View saved messages", "$savedCount saved", Brand.Pink) {
                            if (canSave) onOpenMessages(current())
                        }
                    }
                    Muted(
                        if (chatReaderEnabled) "Incoming messages come from notifications; yours are read from the open chat. Older history is saved as you scroll through it."
                        else "Saved from notifications as they arrive · no older history.",
                        color = Brand.TextFaint,
                    )
                }

                SectionLabel("Recognised by")
                GlassCard {
                    if (effectiveKeys.isEmpty()) Muted("Add a name or an ID from the inspector.")
                    effectiveKeys.forEach { key ->
                        KeyRow(key, removable = key in keys) { keys = keys - key }
                    }
                    if (effectiveKeys.isNotEmpty() && effectiveKeys.none(MatchKeys::isStable)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = Brand.Amber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Muted("Name only: this stops matching if they change their Instagram name.", color = Brand.Amber)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillField(newKey, { newKey = it }, "Another name or kind:value", Modifier.weight(1f))
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .background(if (newKey.isNotBlank()) Brand.Gradient else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.SurfaceHigher, Brand.SurfaceHigher)))
                                .clickable(enabled = newKey.isNotBlank()) {
                                    keys = (effectiveKeys + MatchKeys.normalize(newKey)).distinct()
                                    newKey = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, "Add", tint = Brand.Text) }
                    }
                }

                if (!isNew) {
                    SoftButton(
                        if (confirmDelete) "Tap again to delete" else "Delete this sound",
                        { if (confirmDelete) onDelete() else confirmDelete = true },
                        icon = Icons.Rounded.DeleteOutline,
                        tint = Brand.Red,
                    )
                }
                Spacer(Modifier.size(8.dp))
            }

            GradientButton(
                if (isNew) "Save sound" else "Save changes",
                { onSave(current()) },
                Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp),
                icon = Icons.Rounded.Check,
                enabled = canSave,
            )
        }
    }
}

@Composable
private fun KeyRow(key: String, removable: Boolean, onRemove: () -> Unit) {
    val kind = MatchKeys.kindOf(key)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (kind?.stable == true) Icons.Rounded.Fingerprint else Icons.AutoMirrored.Rounded.Chat,
            null,
            tint = if (kind?.stable == true) Brand.Green else Brand.TextMuted,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(kind?.label ?: "Key", style = MaterialTheme.typography.labelMedium, color = Brand.TextMuted)
            Text(MatchKeys.valueOf(key), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (removable) {
            Icon(
                Icons.Rounded.Close, "Remove", tint = Brand.TextFaint,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onRemove).padding(6.dp),
            )
        }
    }
}

@Composable
private fun ReaderStatusRow(last: com.qx.dmsounds.notifications.InstagramChatReader.ReaderStatus?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        com.qx.dmsounds.ui.components.IconTile(Icons.Rounded.Visibility, Brand.Green)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Save my messages too · On", style = MaterialTheme.typography.titleSmall)
            Text(
                when {
                    last == null -> "Open this chat in Instagram and your messages will be saved"
                    !last.matched -> "Last chat opened: ${last.chatTitle} (not this one) · ${relativeTime(last.time)}"
                    else -> "Last read: ${last.chatTitle} · ${last.messagesRead} messages" +
                        (if (last.mediaRead > 0) " (${last.mediaRead} media)" else "") + " · ${relativeTime(last.time)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Brand.TextMuted,
            )
        }
    }
}

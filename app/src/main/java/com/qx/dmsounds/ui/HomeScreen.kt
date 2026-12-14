package com.qx.dmsounds.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import com.qx.dmsounds.storage.AppData
import com.qx.dmsounds.storage.Settings as AppSettings
import com.qx.dmsounds.ui.components.ActionRow
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.Avatar
import com.qx.dmsounds.ui.components.BrandSwitch
import com.qx.dmsounds.ui.components.Divider
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.GradientButton
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.SectionLabel
import com.qx.dmsounds.ui.components.SettingRow
import com.qx.dmsounds.ui.components.SoftButton
import com.qx.dmsounds.ui.components.SoundChip
import com.qx.dmsounds.ui.components.SoundWaves
import com.qx.dmsounds.ui.components.StatusBarScrim
import com.qx.dmsounds.ui.components.StatusPill
import com.qx.dmsounds.ui.theme.Brand

@Composable
fun HomeScreen(
    data: AppData,
    accessGranted: Boolean,
    listenerConnected: Boolean,
    onOpenRule: (Conversation) -> Unit,
    onAssignDetected: (DetectedConversation) -> Unit,
    onForgetDetected: (DetectedConversation) -> Unit,
    onAddManual: () -> Unit,
    onOpenPicker: () -> Unit,
    onRunSetup: () -> Unit,
    savedCounts: Map<String, Int>,
    onToggleRule: (Conversation) -> Unit,
    onOpenInspector: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onUpdateSettings { it.copy(showCompanionNotification = granted) }
    }
    val ruleKeys = data.conversations.flatMap { it.matchKeys }.toSet()
    val unassigned = data.detected.filter { det -> det.identifiers.none { it in ruleKeys } }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    AppBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DM Sounds", style = MaterialTheme.typography.displaySmall)
                            Muted("A sound for every conversation")
                        }
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Brand.Gradient),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.GraphicEq, null, tint = Color.White) }
                    }
                    when {
                        !accessGranted -> StatusPill("Access needed · tap to fix", Brand.Red, onClick = { openListenerSettings(context) })
                        !listenerConnected -> StatusPill("Starting…", Brand.Yellow, pulsing = true)
                        else -> StatusPill("Listening for DMs", Brand.Green, pulsing = true)
                    }
                }
            }

            if (!accessGranted) {
                item {
                    GlassCard(highlighted = true) {
                        Text("Finish setup", style = MaterialTheme.typography.titleLarge)
                        Muted("Allow notification access so the app can hear Instagram's DM notifications.")
                        GradientButton("Allow notification access", { openListenerSettings(context) }, Modifier.fillMaxWidth())
                        Muted("Greyed out? App info → ⋮ → Allow restricted settings.", color = Brand.TextFaint)
                    }
                }
            }

            // Stats
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("${data.conversations.size}", "Sounds", Modifier.weight(1f))
                    Stat("${savedCounts.values.sum()}", "Saved", Modifier.weight(1f))
                    Stat("${unassigned.size}", "New", Modifier.weight(1f), highlight = unassigned.isNotEmpty())
                }
            }

            // New conversations
            if (unassigned.isNotEmpty()) {
                item {
                    SectionLabel("New in your notifications") {
                        Text(
                            "See all",
                            color = Brand.Pink,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenPicker).padding(6.dp),
                        )
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(unassigned.take(10), key = { it.identifiers.first() }) { det ->
                            NewChatCard(det, onAdd = { onAssignDetected(det) }, onDismiss = { onForgetDetected(det) })
                        }
                    }
                }
            }

            // Conversations
            item { SectionLabel("Your conversations") }
            if (data.conversations.isEmpty()) {
                item { EmptyConversations(onOpenPicker, onAddManual) }
            }
            items(data.conversations, key = { it.id }) { rule ->
                RuleCard(rule, savedCounts[rule.id] ?: 0, onClick = { onOpenRule(rule) }, onToggle = { onToggleRule(rule) })
            }
            if (data.conversations.isNotEmpty()) {
                item { Muted("Everyone else → Instagram's usual behaviour", Modifier.padding(start = 4.dp), Brand.TextFaint) }
            }

            // Settings
            item { SectionLabel("Behaviour") }
            item {
                GlassCard {
                    SettingRow(Icons.Rounded.Forum, "Only direct messages", "Ignore likes, comments and follows", data.settings.onlyDms) { on ->
                        onUpdateSettings { it.copy(onlyDms = on) }
                    }
                    Divider()
                    SettingRow(
                        Icons.Rounded.DoNotDisturbOn, "Respect silent & Do Not Disturb", "No sound when your phone is on silent or DND",
                        data.settings.respectSilentMode, tint = Brand.Amber,
                    ) { on -> onUpdateSettings { it.copy(respectSilentMode = on) } }
                    Divider()
                    SettingRow(
                        Icons.Rounded.NotificationsActive, "Extra notification", "Show who messaged and which sound played",
                        data.settings.showCompanionNotification, tint = Brand.Pink,
                    ) { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 && !AppGraph.notifications.canPost()) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateSettings { it.copy(showCompanionNotification = on) }
                        }
                    }
                }
            }

            item { SectionLabel("Tools") }
            item {
                GlassCard {
                    ActionRow(Icons.Rounded.VolumeOff, "Mute Instagram's DM sound", "Opens Instagram › Messages · set Sound to Silent", Brand.Amber) {
                        openInstagramNotificationSettings(context)
                    }
                    Divider()
                    ActionRow(Icons.Rounded.ManageSearch, "Notification inspector", "${data.inspector.size} recorded · what Instagram exposes") {
                        onOpenInspector()
                    }
                    Divider()
                    ActionRow(Icons.Rounded.Replay, "Run setup again", null, Brand.TextMuted, onRunSetup)
                }
            }

            item {
                Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Lock, null, tint = Brand.TextFaint, modifier = Modifier.padding(top = 2.dp).size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Everything is encrypted (AES-256, key locked in this phone's Keystore). No internet access, no Instagram password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.TextFaint,
                    )
                }
            }
        }

        StatusBarScrim()
        GradientButton(
            "Add conversation",
            onOpenPicker,
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            icon = Icons.Rounded.Add,
        )
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, highlight: Boolean = false) {
    GlassCard(modifier, highlighted = highlight, contentPadding = PaddingValues(14.dp)) {
        Column {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RuleCard(rule: Conversation, savedCount: Int, onClick: () -> Unit, onToggle: () -> Unit) {
    GlassCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(rule.displayName, rule.isGroup, 52.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(rule.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SoundChip(rule.soundName, Modifier.weight(1f, fill = false))
                    if (rule.saveMessages || savedCount > 0) {
                        Row(
                            Modifier.clip(CircleShape).background(Brand.Violet.copy(alpha = .15f)).padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = Brand.Violet, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("$savedCount", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            BrandSwitch(rule.enabled) { onToggle() }
        }
    }
}

@Composable
private fun NewChatCard(det: DetectedConversation, onAdd: () -> Unit, onDismiss: () -> Unit) {
    Box {
        GlassCard(Modifier.width(150.dp), onClick = onAdd, contentPadding = PaddingValues(16.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Avatar(det.label, det.isGroup, 60.dp)
                Text(det.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (det.isGroup) "Group" else "DM", style = MaterialTheme.typography.bodySmall, color = Brand.TextMuted)
                Row(
                    Modifier.clip(CircleShape).background(Brand.Gradient).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Set sound", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Icon(
            Icons.Rounded.Close, "Dismiss", tint = Brand.TextFaint,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(5.dp),
        )
    }
}

@Composable
private fun EmptyConversations(onOpenPicker: () -> Unit, onAddManual: () -> Unit) {
    GlassCard(contentPadding = PaddingValues(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                SoundWaves(Modifier.fillMaxSize())
                Box(Modifier.size(64.dp).clip(CircleShape).background(Brand.Gradient), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            Text("No custom sounds yet", style = MaterialTheme.typography.titleLarge)
            Muted("Pick a DM or group and give it a sound of its own.")
            Spacer(Modifier.height(4.dp))
            GradientButton("Choose a conversation", onOpenPicker, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            SoftButton("Add by name", onAddManual)
        }
    }
}

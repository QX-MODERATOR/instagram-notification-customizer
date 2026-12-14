package com.qx.dmsounds.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.notifications.InstagramListener
import com.qx.dmsounds.notifications.NotificationParser
import com.qx.dmsounds.storage.AppData
import com.qx.dmsounds.storage.Settings as AppSettings
import java.text.DateFormat
import java.util.Date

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
) {
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onUpdateSettings { it.copy(showCompanionNotification = granted) }
    }
    // Conversations that already have a rule aren't offered again.
    val ruleKeys = data.conversations.flatMap { it.matchKeys }.toSet()
    val unassigned = data.detected.filter { det -> det.identifiers.none { it in ruleKeys } }

    Scaffold(topBar = { TopBar("Custom DM Sounds") }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { SetupCard(context, accessGranted, listenerConnected) }

            item {
                SectionCard("Your conversations") {
                    if (data.conversations.isEmpty()) {
                        Hint("No custom sounds yet. Add a DM or group to get started.")
                    }
                    data.conversations.forEach { rule ->
                        RuleRow(rule, savedCounts[rule.id] ?: 0, onClick = { onOpenRule(rule) }, onToggle = { onToggleRule(rule) })
                        HorizontalDivider()
                    }
                    Hint("Anyone else → Instagram's normal behaviour.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenPicker) { Text("Add a DM or group") }
                        TextButton(onClick = onAddManual) { Text("Add by name") }
                    }
                }
            }

            if (unassigned.isNotEmpty()) {
                item { Text("New conversations", style = MaterialTheme.typography.titleMedium) }
                items(unassigned.take(3), key = { it.identifiers.first() }) { det ->
                    DetectedRow(det, onAssign = { onAssignDetected(det) }, onForget = { onForgetDetected(det) })
                }
                if (unassigned.size > 3) {
                    item { TextButton(onClick = onOpenPicker) { Text("See all ${unassigned.size}") } }
                }
            }

            item {
                SectionCard("Settings") {
                    SwitchRow(
                        "Only direct messages", "Ignore likes, comments, follows and other Instagram alerts",
                        data.settings.onlyDms,
                    ) { on -> onUpdateSettings { it.copy(onlyDms = on) } }
                    SwitchRow(
                        "Respect silent mode & Do Not Disturb", "No custom sound when the phone wouldn't ring for Instagram",
                        data.settings.respectSilentMode,
                    ) { on -> onUpdateSettings { it.copy(respectSilentMode = on) } }
                    SwitchRow(
                        "Extra notification", "Also post a silent notification naming who messaged and which sound played",
                        data.settings.showCompanionNotification,
                    ) { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 && !com.qx.dmsounds.AppGraph.notifications.canPost()) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateSettings { it.copy(showCompanionNotification = on) }
                        }
                    }
                }
            }

            item {
                SectionCard("Notification inspector") {
                    Hint("See exactly what Instagram exposes for each notification (names and IDs; message text is hidden). Use it to check that a conversation is identified reliably.")
                    OutlinedButton(onClick = onOpenInspector) { Text("Open inspector (${data.inspector.size})") }
                    TextButton(onClick = onRunSetup) { Text("Run setup again") }
                }
            }

            item {
                Hint("🔒 Privacy: all app data (rules, saved messages, logs) is encrypted with AES-256 using a key locked in this phone's Android Keystore. The app has no internet permission, so nothing leaves the phone. Your Instagram password is never asked for.")
            }
        }
    }
}

@Composable
private fun SetupCard(context: Context, accessGranted: Boolean, listenerConnected: Boolean) {
    SectionCard("Setup") {
        StatusLine(
            ok = accessGranted && listenerConnected,
            text = when {
                !accessGranted -> "1. Notification access: not granted"
                !listenerConnected -> "1. Notification access: granted, waiting for Android to start the listener…"
                else -> "1. Notification access: active"
            },
        )
        if (!accessGranted) {
            Button(onClick = { openListenerSettings(context) }) { Text("Grant notification access") }
            Hint("On Android 13+ the switch may be greyed out (“Restricted setting”) for apps not installed from the Play Store. Open App info → ⋮ menu → “Allow restricted settings”, then try again.")
            TextButton(onClick = { openAppInfo(context) }) { Text("Open App info") }
        }

        StatusLine(ok = null, text = "2. Silence Instagram's own DM sound")
        Hint("In Instagram's notification settings, set the Direct messages category to Silent (keep it visible). Otherwise you'll hear both sounds.")
        OutlinedButton(onClick = { openInstagramNotificationSettings(context) }) { Text("Open Instagram notification settings") }
    }
}

@Composable
private fun StatusLine(ok: Boolean?, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (ok) { true -> "● "; false -> "● "; null -> "○ " },
            color = when (ok) { true -> Color(0xFF2E7D32); false -> Color(0xFFC62828); null -> MaterialTheme.colorScheme.onSurfaceVariant },
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RuleRow(rule: Conversation, savedCount: Int, onClick: () -> Unit, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(rule.displayName, style = MaterialTheme.typography.bodyLarge)
            Text(
                rule.matchKeys.joinToString(" · ") { describeKey(it) }.ifEmpty { "No match keys" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Text(
                "♪ " + (rule.soundName ?: "No sound chosen"),
                style = MaterialTheme.typography.bodySmall,
                color = if (rule.soundUri == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            if (rule.saveMessages || savedCount > 0) {
                Text(
                    "🔒 $savedCount saved message(s)" + if (rule.saveMessages) "" else " · saving off",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = rule.enabled, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun DetectedRow(det: DetectedConversation, onAssign: () -> Unit, onForget: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(det.label + if (det.isGroup) "  (group)" else "", style = MaterialTheme.typography.bodyLarge)
            det.identifiers.forEach { Hint(describeKey(it)) }
            Hint(
                "${det.count} notification(s) · last " +
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(det.lastSeen)),
            )
            if (det.identifiers.none(MatchKeys::isStable)) {
                Text(
                    "Only a name was found — matching will break if they rename.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAssign) { Text("Choose sound") }
                TextButton(onClick = onForget) { Text("Dismiss") }
            }
        }
    }
}

fun describeKey(key: String): String {
    val kind = MatchKeys.kindOf(key) ?: return key
    return "${kind.label}: ${MatchKeys.valueOf(key)}"
}

fun openListenerSettings(context: Context) {
    val detail = if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, InstagramListener::class.java).flattenToString(),
        )
    } else null
    val started = detail != null && runCatching { context.startActivity(detail) }.isSuccess
    if (!started) runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
}

fun openAppInfo(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
}

fun openInstagramNotificationSettings(context: Context) {
    val pkg = NotificationParser.INSTAGRAM_PACKAGES.firstOrNull { p ->
        runCatching { context.packageManager.getPackageInfo(p, 0) }.isSuccess
    } ?: "com.instagram.android"
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
        }
    }
}

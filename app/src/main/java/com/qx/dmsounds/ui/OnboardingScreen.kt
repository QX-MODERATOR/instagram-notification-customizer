package com.qx.dmsounds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * First-launch flow: 1. connect to Instagram's notifications, 2. silence Instagram's own DM sound,
 * 3. pick a DM or group (continues in the conversation picker).
 */
@Composable
fun OnboardingScreen(
    accessGranted: Boolean,
    listenerConnected: Boolean,
    onPickConversation: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(topBar = { TopBar("Set up Custom DM Sounds") }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LinearProgressIndicator(progress = { (step + 1) / 3f }, modifier = Modifier.padding(vertical = 4.dp))
            Text("Step ${step + 1} of 3", style = MaterialTheme.typography.labelLarge)

            when (step) {
                0 -> {
                    Text("Connect to Instagram", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "This app reads the notifications Instagram shows on this phone. No Instagram login: " +
                            "Instagram doesn't let apps connect to personal accounts, and giving your password to " +
                            "an unofficial app can get your account locked.",
                    )
                    SectionCard("Allow notification access") {
                        Hint(
                            when {
                                accessGranted && listenerConnected -> "✓ Connected. Instagram notifications will reach this app."
                                accessGranted -> "✓ Access granted. Android is starting the listener…"
                                else -> "Tap the button, find “Custom DM Sounds” and turn it on."
                            },
                        )
                        if (!accessGranted) {
                            Button(onClick = { openListenerSettings(context) }) { Text("Allow notification access") }
                            Hint("Switch greyed out (“Restricted setting”)? Open App info → ⋮ → Allow restricted settings, then try again.")
                            TextButton(onClick = { openAppInfo(context) }) { Text("Open App info") }
                        }
                    }
                    Hint("🔒 Everything the app stores is encrypted with a key that never leaves this phone, and the app has no internet access.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = accessGranted, onClick = { step = 1 }) { Text("Next") }
                        TextButton(onClick = onSkip) { Text("Skip setup") }
                    }
                }

                1 -> {
                    Text("Silence Instagram's DM sound", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Your custom sounds replace Instagram's. In Instagram's notification settings, set the " +
                            "direct-message category to Silent but keep it on, so the notification still shows " +
                            "and reaches this app.",
                    )
                    OutlinedButton(onClick = { openInstagramNotificationSettings(context) }) {
                        Text("Open Instagram notification settings")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { step = 0 }) { Text("Back") }
                        Button(onClick = { step = 2 }) { Text("Next") }
                    }
                }

                else -> {
                    Text("Pick a DM or group", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Search conversations that have sent you a notification, then choose a sound and decide " +
                            "whether to save their messages. Nothing there yet? Ask someone to send you a DM: they " +
                            "appear in the list as soon as the notification arrives.",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { step = 1 }) { Text("Back") }
                        Button(onClick = onPickConversation) { Text("Search conversations") }
                    }
                }
            }
        }
    }
}

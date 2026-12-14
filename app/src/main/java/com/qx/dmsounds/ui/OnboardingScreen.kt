package com.qx.dmsounds.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.GradientButton
import com.qx.dmsounds.ui.components.HeroIcon
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.SoftButton
import com.qx.dmsounds.ui.components.StatusPill
import com.qx.dmsounds.ui.theme.Brand

/**
 * First-launch flow: 1. connect to Instagram's notifications, 2. mute Instagram's own DM sound,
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

    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
            // Top row: step dots + skip
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i -> StepDot(active = i == step, done = i < step) }
                }
                SoftButton("Skip", onSkip)
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it / 4 * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * dir } + fadeOut())
                },
                modifier = Modifier.weight(1f),
                label = "step",
            ) { s ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (s) {
                        0 -> StepConnect(accessGranted, listenerConnected, context)
                        1 -> StepMute(context)
                        else -> StepPick()
                    }
                }
            }

            // Bottom actions
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) {
                    SoftButton("Back", { step-- })
                    Spacer(Modifier.width(12.dp))
                }
                when (step) {
                    0 -> if (accessGranted) {
                        GradientButton("Continue", { step = 1 }, Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.ArrowForward)
                    } else {
                        GradientButton("Allow notification access", { openListenerSettings(context) }, Modifier.weight(1f))
                    }
                    1 -> GradientButton("Continue", { step = 2 }, Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.ArrowForward)
                    else -> GradientButton("Search conversations", onPickConversation, Modifier.weight(1f), icon = Icons.Rounded.Search)
                }
            }
        }
    }
}

@Composable
private fun StepDot(active: Boolean, done: Boolean) {
    val width by animateDpAsState(if (active) 28.dp else 8.dp, label = "dot")
    Box(
        Modifier.height(8.dp).width(width).clip(CircleShape)
            .background(if (active || done) Brand.Gradient else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.TextFaint.copy(alpha = .55f), Brand.TextFaint.copy(alpha = .55f)))),
    )
}

@Composable
private fun StepTitle(kicker: String, title: String, body: String) {
    Text(kicker.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Pink)
    Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Muted(body, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

@Composable
private fun StepConnect(accessGranted: Boolean, listenerConnected: Boolean, context: android.content.Context) {
    HeroIcon(Icons.Rounded.NotificationsActive)
    StepTitle(
        "Step 1 · Connect",
        "Let the app hear your DMs",
        "Custom DM Sounds listens to the notifications Instagram shows on this phone. No Instagram password, no login, no account risk.",
    )
    when {
        accessGranted && listenerConnected -> StatusPill("Connected", Brand.Green, pulsing = true)
        accessGranted -> StatusPill("Access granted · starting…", Brand.Yellow, pulsing = true)
        else -> StatusPill("Not connected yet", Brand.Red)
    }
    if (!accessGranted) {
        GlassCard {
            Text("In the next screen", style = MaterialTheme.typography.titleSmall)
            Muted("Find “Custom DM Sounds” and switch it on.")
            Muted("Switch greyed out? Open App info → ⋮ → Allow restricted settings, then try again.", color = Brand.TextFaint)
            SoftButton("Open App info", { openAppInfo(context) })
        }
    }
    PrivacyNote()
}

@Composable
private fun StepMute(context: android.content.Context) {
    HeroIcon(Icons.Rounded.VolumeOff)
    StepTitle(
        "Step 2 · Mute Instagram",
        "One sound, yours",
        "Keep Instagram's DM notifications on, but mute their sound, so you only hear your custom sounds.",
    )
    GlassCard {
        Checklist("Keep it on “Alert”, so pop-ups still show")
        Checklist("Tap Sound → choose Silent")
        Checklist("Turn Vibrate off if you like")
        SoftButton("Open Instagram › Messages", { openInstagramNotificationSettings(context) }, icon = Icons.Rounded.VolumeOff, tint = Brand.Amber)
    }
    Muted("Don't turn Instagram's notifications off: the app needs them to know a DM arrived.", color = Brand.TextFaint)
}

@Composable
private fun StepPick() {
    HeroIcon(Icons.Rounded.Search)
    StepTitle(
        "Step 3 · Pick a chat",
        "Choose a DM or group",
        "Search the conversations that have messaged you, give one a sound, and choose whether to save its messages.",
    )
    GlassCard {
        Checklist("Chats appear as soon as they send you a DM")
        Checklist("Groups are supported too")
        Checklist("Or add someone by their name")
    }
}

@Composable
private fun Checklist(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, null, tint = Brand.Green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PrivacyNote() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Rounded.Lock, null, tint = Brand.TextFaint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Muted("Encrypted on this phone · no internet access", color = Brand.TextFaint)
    }
}

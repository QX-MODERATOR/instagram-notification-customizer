package com.qx.dmsounds.ui

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import com.qx.dmsounds.notifications.InstagramChatReader
import com.qx.dmsounds.notifications.InstagramListener
import com.qx.dmsounds.ui.theme.DmSoundsTheme

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            DmSoundsTheme { AppRoot(resumeTick) }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++ // re-check notification access after returning from Settings
        if (hasNotificationAccess(this)) {
            // Ask Android to (re)bind the listener in case it was killed.
            NotificationListenerService.requestRebind(ComponentName(this, InstagramListener::class.java))
        }
    }
}

fun hasNotificationAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

private sealed interface Screen {
    data object Home : Screen
    data object Onboarding : Screen
    data object Picker : Screen
    data object Inspector : Screen
    data class Edit(val draft: Conversation, val isNew: Boolean) : Screen
    data class Messages(val conversationId: String) : Screen
}

@Composable
private fun AppRoot(resumeTick: Int) {
    val context = LocalContext.current
    val repo = AppGraph.repository
    val data by repo.state.collectAsStateWithLifecycle()
    val archive by repo.messages.collectAsStateWithLifecycle()
    val connected by InstagramListener.connected.collectAsStateWithLifecycle()
    val accessGranted = remember(resumeTick) { hasNotificationAccess(context) }
    val chatReaderEnabled = remember(resumeTick) { InstagramChatReader.isEnabled(context) }

    // A small back stack. The first launch opens on the setup flow.
    val stack = remember {
        mutableStateListOf<Screen>(Screen.Home).apply {
            if (!AppGraph.repository.state.value.settings.onboardingDone) add(Screen.Onboarding)
        }
    }
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { stack.removeRange(1, stack.size) }
    fun finishOnboarding() = repo.updateSettings { it.copy(onboardingDone = true) }
    val savedCounts = archive.byConversation.mapValues { it.value.size }
    // Lives outside the screen switch, so Home keeps its scroll position when you come back to it.
    val homeListState = rememberLazyListState()

    BackHandler(enabled = stack.size > 1) {
        if (stack.last() == Screen.Onboarding) finishOnboarding()
        pop()
    }

    // Slide forward/back between screens. Each stack entry gets its own fresh state.
    AnimatedContent(
        targetState = stack.size to stack.last(),
        transitionSpec = {
            val forward = targetState.first >= initialState.first
            (slideInHorizontally { w -> if (forward) w / 3 else -w / 3 } + fadeIn()) togetherWith
                (slideOutHorizontally { w -> if (forward) -w / 3 else w / 3 } + fadeOut())
        },
        label = "nav",
    ) { (_, current) ->
    when (val s = current) {
        Screen.Home -> HomeScreen(
            data = data,
            accessGranted = accessGranted,
            listenerConnected = connected,
            onOpenRule = { push(Screen.Edit(it, isNew = false)) },
            onAssignDetected = { det -> push(Screen.Edit(det.toDraft(), isNew = true)) },
            onForgetDetected = repo::forgetDetected,
            onAddManual = { push(Screen.Edit(Conversation(displayName = ""), isNew = true)) },
            onOpenPicker = { push(Screen.Picker) },
            onRunSetup = { push(Screen.Onboarding) },
            savedCounts = savedCounts,
            onToggleRule = { repo.upsert(it.copy(enabled = !it.enabled)) },
            onOpenInspector = { push(Screen.Inspector) },
            onUpdateSettings = repo::updateSettings,
            listState = homeListState,
        )

        Screen.Onboarding -> OnboardingScreen(
            accessGranted = accessGranted,
            listenerConnected = connected,
            onPickConversation = {
                finishOnboarding()
                home()
                push(Screen.Picker)
            },
            onSkip = {
                finishOnboarding()
                home()
            },
        )

        Screen.Picker -> ConversationPickerScreen(
            detected = data.detected,
            rules = data.conversations,
            onPick = { det -> push(Screen.Edit(det.toDraft(), isNew = true)) },
            onOpenRule = { push(Screen.Edit(it, isNew = false)) },
            onAddByName = { name -> push(Screen.Edit(Conversation(displayName = name), isNew = true)) },
            onBack = ::pop,
        )

        is Screen.Edit -> ConversationScreen(
            initial = s.draft,
            isNew = s.isNew,
            savedCount = savedCounts[s.draft.id] ?: 0,
            chatReaderEnabled = chatReaderEnabled,
            onOpenMessages = { draft ->
                repo.upsert(draft)
                stack[stack.lastIndex] = Screen.Edit(draft, isNew = false)
                push(Screen.Messages(draft.id))
            },
            onSave = {
                repo.upsert(it)
                home()
            },
            onDelete = {
                repo.delete(s.draft.id)
                home()
            },
            onBack = ::pop,
        )

        is Screen.Messages -> {
            val rule = data.conversations.firstOrNull { it.id == s.conversationId }
            MessagesScreen(
                title = rule?.displayName ?: "Saved messages",
                isGroup = rule?.isGroup == true,
                messages = archive.byConversation[s.conversationId].orEmpty(),
                onDeleteAll = { repo.deleteMessages(s.conversationId) },
                onBack = ::pop,
            )
        }

        Screen.Inspector -> InspectorScreen(
            entries = data.inspector,
            enabled = data.settings.inspectorEnabled,
            onSetEnabled = { on -> repo.updateSettings { it.copy(inspectorEnabled = on) } },
            onClear = repo::clearInspector,
            onBack = ::pop,
        )
    }
    }
}

private fun DetectedConversation.toDraft() =
    Conversation(displayName = label, matchKeys = identifiers, isGroup = isGroup, saveMessages = false)

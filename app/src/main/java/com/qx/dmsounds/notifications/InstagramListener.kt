package com.qx.dmsounds.notifications

import android.app.NotificationManager
import android.media.AudioManager
import android.net.Uri
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.conversations.ConversationMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Receives Instagram's notifications (Android delivers them once the user grants "Notification access"),
 * matches them against the saved rules and plays the chosen sound. Instagram's own notification is left
 * untouched; the user silences its DM channel in Instagram's notification settings.
 */
class InstagramListener : NotificationListenerService() {
    private val dedupe = Deduplicator()

    override fun onListenerConnected() {
        _connected.value = true
    }

    override fun onListenerDisconnected() {
        _connected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!NotificationParser.isInstagram(sbn.packageName)) return
        try {
            handle(sbn)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to handle Instagram notification", e)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (NotificationParser.isInstagram(sbn.packageName)) dedupe.forget(sbn.key)
    }

    private fun handle(sbn: StatusBarNotification) {
        val repo = AppGraph.repository
        val settings = repo.state.value.settings
        val parsed = NotificationParser.parse(sbn)

        if (settings.inspectorEnabled) repo.addInspectorEntry(NotificationParser.inspect(sbn, parsed))
        if (parsed.isGroupSummary) return
        if (settings.onlyDms && !parsed.isDirectMessage) return

        repo.recordDetected(parsed)

        val rule = ConversationMatcher.match(repo.state.value.conversations, parsed) ?: return

        // Saved for this conversation only, encrypted on disk. Done before the sound checks so
        // messages are kept even when the phone is silent.
        if (rule.saveMessages) repo.saveMessages(rule.id, NotificationParser.extractMessages(sbn))

        val sound = rule.soundUri ?: return
        if (!dedupe.shouldFire(rule.id, parsed.sbnKey, parsed.contentFingerprint, System.currentTimeMillis())) return
        if (settings.respectSilentMode && !soundAllowed(sbn)) return

        AppGraph.soundPlayer.play(Uri.parse(sound))
        if (settings.showCompanionNotification) {
            AppGraph.notifications.show(rule, sbn.notification.contentIntent)
        }
    }

    /** No sound on silent/vibrate, nor when Do Not Disturb would hold back Instagram's notification. */
    private fun soundAllowed(sbn: StatusBarNotification): Boolean {
        val audio = getSystemService(AudioManager::class.java)
        if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        val filter = currentInterruptionFilter
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        ) return true
        val ranking = Ranking()
        return currentRanking?.getRanking(sbn.key, ranking) == true && ranking.matchesInterruptionFilter()
    }

    companion object {
        private const val TAG = "InstagramListener"
        private val _connected = MutableStateFlow(false)

        /** True while Android has the listener bound (access granted and service running). */
        val connected: StateFlow<Boolean> = _connected.asStateFlow()
    }
}

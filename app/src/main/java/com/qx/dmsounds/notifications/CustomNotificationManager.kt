package com.qx.dmsounds.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qx.dmsounds.R
import com.qx.dmsounds.conversations.Conversation

/**
 * Optional companion notification ("Alex · played Sound A"). It is silent on purpose: the sound itself is
 * played by [com.qx.dmsounds.audio.SoundPlayer], because a notification channel's sound can't be changed
 * after it's created, while a rule's sound can. Tapping it opens the same Instagram thread as the original.
 */
class CustomNotificationManager(private val context: Context) {

    fun ensureChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Custom DM alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Shows which custom sound was played for a DM"
            setSound(null, null)
            enableVibration(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canPost(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            android.os.Build.VERSION.SDK_INT < 33

    fun show(rule: Conversation, openThread: PendingIntent?) {
        if (!canPost()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dm_sound)
            .setContentTitle(rule.displayName)
            .setContentText("New Instagram message · ${rule.soundName ?: "custom sound"}")
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openThread)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(rule.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    companion object {
        const val CHANNEL_ID = "custom_dm_companion"
    }
}

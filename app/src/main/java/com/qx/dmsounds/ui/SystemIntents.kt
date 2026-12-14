package com.qx.dmsounds.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.qx.dmsounds.notifications.InstagramListener
import com.qx.dmsounds.notifications.NotificationParser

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

/**
 * Opens Instagram's "Messages" notification category (channel `ig_direct`) so the user can mute
 * just its sound. Falls back to Instagram's notification page, then to its App info.
 */
fun openInstagramNotificationSettings(context: Context) {
    val pkg = NotificationParser.INSTAGRAM_PACKAGES.firstOrNull { p ->
        runCatching { context.packageManager.getPackageInfo(p, 0) }.isSuccess
    } ?: "com.instagram.android"
    val attempts = listOf(
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            .putExtra(Settings.EXTRA_CHANNEL_ID, INSTAGRAM_DM_CHANNEL),
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)),
    )
    for (intent in attempts) {
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
}

/** Instagram's notification channel for direct messages (seen on Instagram for Android, 2026). */
const val INSTAGRAM_DM_CHANNEL = "ig_direct"

/** Opens this app's "save my messages" accessibility page (falls back to the Accessibility list). */
fun openChatReaderSettings(context: Context) {
    val component = ComponentName(context, com.qx.dmsounds.notifications.InstagramChatReader::class.java)
    val detail = if (Build.VERSION.SDK_INT >= 31) {
        Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS").putExtra(Intent.EXTRA_COMPONENT_NAME, component.flattenToString())
    } else null
    val started = detail != null && runCatching { context.startActivity(detail) }.isSuccess
    if (!started) runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
}

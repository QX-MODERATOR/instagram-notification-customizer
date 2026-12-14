package com.qx.dmsounds.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.ui.components.EqualizerBars
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.SoftButton
import com.qx.dmsounds.ui.theme.Brand

/**
 * Pick a sound for a conversation: any audio file (MP3, WAV, OGG, M4A… whatever Android can play)
 * or one of the phone's built-in notification sounds.
 */
@Composable
fun SoundPicker(
    soundUri: String?,
    soundName: String?,
    onPicked: (uri: String, name: String) -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    val playing by AppGraph.soundPlayer.playing.collectAsStateWithLifecycle()
    val isPlaying = soundUri != null && playing == soundUri

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Keep read access after reboot; without this the sound would stop working later.
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onPicked(uri.toString(), displayName(context, uri) ?: "Audio file")
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let {
                IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            }
            if (uri != null) {
                val title = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
                onPicked(uri.toString(), title ?: "System sound")
            }
        }
    }

    GlassCard(highlighted = soundUri != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Play / stop disc
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (soundUri != null) Brand.Gradient else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.SurfaceHigher, Brand.SurfaceHigher)))
                    .clickable(enabled = soundUri != null) {
                        if (isPlaying) AppGraph.soundPlayer.stop() else soundUri?.let { AppGraph.soundPlayer.play(Uri.parse(it)) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when {
                        soundUri == null -> Icons.Rounded.MusicOff
                        isPlaying -> Icons.Rounded.Stop
                        else -> Icons.Rounded.PlayArrow
                    },
                    if (isPlaying) "Stop" else "Preview",
                    tint = if (soundUri != null) Color.White else Brand.TextFaint,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("SOUND", style = MaterialTheme.typography.labelSmall, color = Brand.TextMuted)
                Text(
                    soundName ?: "None chosen",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (soundUri == null) Brand.Red else Brand.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isPlaying) EqualizerBars()
            if (soundUri != null && !isPlaying) {
                Icon(
                    Icons.Rounded.Close, "Remove sound", tint = Brand.TextFaint,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClear).padding(6.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Audio file", { fileLauncher.launch(arrayOf("audio/*")) }, Modifier.weight(1f), icon = Icons.Rounded.AudioFile, tint = Brand.Pink)
            SoftButton(
                "Phone sounds",
                {
                    ringtoneLauncher.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, soundUri?.let(Uri::parse)),
                    )
                },
                Modifier.weight(1f),
                icon = Icons.Rounded.LibraryMusic,
                tint = Brand.VioletLight,
            )
        }
        Muted("MP3, WAV, OGG, M4A… · notification volume · max 10 s", color = Brand.TextFaint)
    }
}

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

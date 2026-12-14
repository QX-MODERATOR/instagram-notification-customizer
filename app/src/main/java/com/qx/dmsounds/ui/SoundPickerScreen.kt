package com.qx.dmsounds.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.qx.dmsounds.AppGraph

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

    SectionCard("Sound") {
        Text(
            "♪ " + (soundName ?: "None chosen"),
            style = MaterialTheme.typography.bodyLarge,
            color = if (soundUri == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { fileLauncher.launch(arrayOf("audio/*")) }) { Text("Audio file…") }
            OutlinedButton(onClick = {
                ringtoneLauncher.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, soundUri?.let(Uri::parse)),
                )
            }) { Text("Phone sounds…") }
        }
        if (soundUri != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { AppGraph.soundPlayer.play(Uri.parse(soundUri)) }) { Text("▶ Preview") }
                TextButton(onClick = { AppGraph.soundPlayer.stop() }) { Text("■ Stop") }
                TextButton(onClick = onClear) { Text("Remove") }
            }
        }
        Hint("Plays at your notification volume, for at most 10 seconds.")
    }
}

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

package com.qx.dmsounds.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qx.dmsounds.storage.InspectorEntry
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.SettingRow
import com.qx.dmsounds.ui.components.SoftButton
import com.qx.dmsounds.ui.components.TopBar
import com.qx.dmsounds.ui.theme.Brand
import java.util.Date

/**
 * Shows what Instagram exposes to Android for each notification, so we can tell whether conversations
 * can be identified by a stable ID or only by name. Message text is never shown or stored.
 */
@Composable
fun InspectorScreen(
    entries: List<InspectorEntry>,
    enabled: Boolean,
    onSetEnabled: (Boolean) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    AppBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar("Inspector", onBack) {
                if (entries.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.DeleteSweep, "Clear", tint = Brand.TextMuted,
                        modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClear).padding(10.dp),
                    )
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(highlighted = true) {
                        Text("What does Instagram expose?", style = MaterialTheme.typography.titleLarge)
                        Muted(
                            "Each Instagram notification is listed below. A green fingerprint means a stable conversation ID was found; " +
                                "otherwise the chat is recognised by name. Message text is hidden: only its length is shown.",
                        )
                        SettingRow(Icons.Rounded.FiberManualRecord, "Record notifications", "Last 40, encrypted, on this phone only", enabled, tint = Brand.Red, onChange = onSetEnabled)
                        if (entries.isNotEmpty()) {
                            SoftButton("Copy all", { copy(context, entries.joinToString("\n\n") { it.asText() }) }, icon = Icons.Rounded.ContentCopy)
                        }
                    }
                }
                if (entries.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.ManageSearch, null, tint = Brand.TextFaint, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.size(8.dp))
                            Muted("No Instagram notifications recorded yet.")
                        }
                    }
                }
                items(entries, key = { it.time.toString() + it.fields.hashCode() }) { entry ->
                    val stable = "ID found" in entry.summary
                    GlassCard(contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Fingerprint, null,
                                tint = if (stable) Brand.Green else Brand.Amber,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.summary, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    relativeTime(entry.time) + " · " + entry.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Brand.TextFaint,
                                )
                            }
                            Icon(
                                Icons.Rounded.ContentCopy, "Copy", tint = Brand.TextMuted,
                                modifier = Modifier.size(36.dp).clip(CircleShape).clickable { copy(context, entry.asText()) }.padding(8.dp),
                            )
                        }
                        SelectionContainer {
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0E0C16)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                entry.fields.forEach { f ->
                                    Text(
                                        f.name,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = if (f.name.startsWith("→")) Brand.Pink else Brand.Violet,
                                    )
                                    Text(f.value, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Brand.Text)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun InspectorEntry.asText(): String = buildString {
    appendLine("# $summary @ ${Date(time)} ($packageName)")
    fields.forEach { appendLine("${it.name} = ${it.value}") }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("Instagram notification metadata", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

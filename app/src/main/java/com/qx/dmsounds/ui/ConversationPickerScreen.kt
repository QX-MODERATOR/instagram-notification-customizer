package com.qx.dmsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.Avatar
import com.qx.dmsounds.ui.components.FilterPill
import com.qx.dmsounds.ui.components.GlassCard
import com.qx.dmsounds.ui.components.GradientButton
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.PillField
import com.qx.dmsounds.ui.components.SoundChip
import com.qx.dmsounds.ui.components.SoundWaves
import com.qx.dmsounds.ui.components.TopBar
import com.qx.dmsounds.ui.theme.Brand

private enum class Filter(val label: String) { ALL("All"), DMS("DMs"), GROUPS("Groups") }

/**
 * Search and pick a DM or group. The list is built from Instagram notifications received on this
 * phone (Instagram offers personal accounts no way to list or search conversations).
 */
@Composable
fun ConversationPickerScreen(
    detected: List<DetectedConversation>,
    rules: List<Conversation>,
    onPick: (DetectedConversation) -> Unit,
    onOpenRule: (Conversation) -> Unit,
    onAddByName: (String) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }

    val q = query.trim().lowercase()
    val results = detected.filter { det ->
        (filter == Filter.ALL || (filter == Filter.GROUPS) == det.isGroup) &&
            (q.isEmpty() || det.label.lowercase().contains(q) || det.identifiers.any { MatchKeys.valueOf(it).contains(q) })
    }
    fun ruleFor(det: DetectedConversation) = rules.firstOrNull { r -> r.matchKeys.any { it in det.identifiers } }

    AppBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar("Choose a conversation", onBack)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PillField(query, { query = it }, "Search name or username", leading = Icons.Rounded.Search)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.forEach { f -> FilterPill(f.label, filter == f) { filter = f } }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (results.isEmpty()) {
                    item { EmptyResults(waiting = detected.isEmpty(), query = query.trim(), onAddByName = onAddByName) }
                }
                items(results, key = { it.identifiers.first() }) { det ->
                    val rule = ruleFor(det)
                    GlassCard(
                        onClick = { if (rule != null) onOpenRule(rule) else onPick(det) },
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(det.label, det.isGroup, 50.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(det.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    (if (det.isGroup) "Group" else "Direct message") + " · " + relativeTime(det.lastSeen) +
                                        if (det.identifiers.none(MatchKeys::isStable)) " · by name" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Brand.TextMuted,
                                )
                            }
                            if (rule != null) {
                                SoundChip(rule.soundName)
                            } else {
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape).background(Brand.Gradient),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.MusicNote, "Set sound", tint = Color.White, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
                if (results.isNotEmpty() && query.isNotBlank()) {
                    item {
                        Muted(
                            "Not here? Add “${query.trim()}” by name",
                            Modifier.fillMaxWidth().clip(CircleShape).clickable { onAddByName(query.trim()) }.padding(8.dp),
                            Brand.Pink,
                            TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyResults(waiting: Boolean, query: String, onAddByName: (String) -> Unit) {
    GlassCard(contentPadding = PaddingValues(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (waiting) {
                Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                    SoundWaves(Modifier.fillMaxSize())
                    Icon(Icons.Rounded.Search, null, tint = Brand.Pink, modifier = Modifier.size(36.dp))
                }
            }
            Text(if (waiting) "Waiting for a DM…" else "No match", style = MaterialTheme.typography.titleLarge)
            Muted(
                if (waiting) "Chats appear here the moment one of their notifications arrives. Ask someone to message you."
                else "Only chats that sent you a notification since setup are listed.",
                textAlign = TextAlign.Center,
            )
            if (query.isNotBlank()) {
                GradientButton("Add “$query” by name", { onAddByName(query) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.PersonAdd)
            }
        }
    }
}

fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val d = (now - millis).coerceAtLeast(0) / 1000
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60}m ago"
        d < 86_400 -> "${d / 3600}h ago"
        d < 7 * 86_400 -> "${d / 86_400}d ago"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(millis))
    }
}

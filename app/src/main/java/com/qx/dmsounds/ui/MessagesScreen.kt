package com.qx.dmsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qx.dmsounds.storage.MessageKind
import com.qx.dmsounds.storage.StoredMessage
import androidx.compose.ui.graphics.asImageBitmap
import com.qx.dmsounds.ui.components.AppBackground
import com.qx.dmsounds.ui.components.Avatar
import com.qx.dmsounds.ui.components.Muted
import com.qx.dmsounds.ui.components.PillField
import com.qx.dmsounds.ui.components.TopBar
import com.qx.dmsounds.ui.theme.Brand
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** Messages saved (encrypted) from this conversation's notifications, shown as a chat. */
@Composable
fun MessagesScreen(
    title: String,
    isGroup: Boolean,
    messages: List<StoredMessage>,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val shown = if (query.isBlank()) messages else messages.filter { it.text.contains(query.trim(), ignoreCase = true) }
    val listState = rememberLazyListState()
    LaunchedEffect(shown.size) { if (shown.isNotEmpty()) listState.scrollToItem(shown.size) }

    AppBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar(title, onBack) {
                if (messages.isNotEmpty()) {
                    Row(
                        Modifier.clip(CircleShape).background(Brand.Red.copy(alpha = .14f))
                            .clickable { if (confirmDelete) onDeleteAll() else confirmDelete = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = Brand.Red, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (confirmDelete) "Sure?" else "Delete", color = Brand.Red, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (messages.isNotEmpty()) {
                PillField(query, { query = it }, "Search messages", Modifier.padding(horizontal = 20.dp), leading = Icons.Rounded.Search)
            }
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(title, isGroup, 72.dp)
                        Spacer(Modifier.size(10.dp))
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = Brand.TextFaint, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Muted("${messages.size} messages · encrypted on this phone", color = Brand.TextFaint)
                        }
                        if (messages.isEmpty()) {
                            Spacer(Modifier.size(16.dp))
                            Muted(
                                "Nothing saved yet. Turn on “Save messages” and new DMs from this chat will be kept here.",
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                itemsIndexed(shown) { i, m ->
                    val previous = shown.getOrNull(i - 1)
                    if (previous == null || !sameDay(previous.timestamp, m.timestamp)) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(m.timestamp)),
                                Modifier.clip(CircleShape).background(Brand.SurfaceHigh).padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = Brand.TextMuted,
                            )
                        }
                    }
                    val sameSenderAsPrevious = previous != null && previous.sender == m.sender && previous.fromMe == m.fromMe &&
                        sameDay(previous.timestamp, m.timestamp)
                    Bubble(m, showSender = isGroup && !m.fromMe && !sameSenderAsPrevious, tight = sameSenderAsPrevious)
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: StoredMessage, showSender: Boolean, tight: Boolean) {
    val mine = m.fromMe
    val shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = if (mine) 20.dp else 6.dp,
        bottomEnd = if (mine) 6.dp else 20.dp,
    )
    Box(
        Modifier.fillMaxWidth().padding(top = if (tight) 0.dp else 6.dp),
        contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .then(if (mine) Modifier.background(Brand.Gradient) else Modifier.background(Brand.SurfaceHigh))
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            if (showSender && m.sender != null) {
                Text(m.sender, style = MaterialTheme.typography.labelMedium, color = Brand.Pink)
            }
            if (m.media != null) {
                MediaPicture(m.media)
                Spacer(Modifier.size(6.dp))
            }
            if (m.kind == MessageKind.TEXT || m.media == null) {
                SelectionContainer {
                    Text(m.text, style = MaterialTheme.typography.bodyLarge, color = if (mine) Color.White else Brand.Text)
                }
            } else {
                Text(m.text, style = MaterialTheme.typography.labelMedium, color = if (mine) Color.White.copy(alpha = .85f) else Brand.TextMuted)
            }
            Text(
                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.timestamp)),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelMedium.letterSpacing),
                color = if (mine) Color.White.copy(alpha = .75f) else Brand.TextFaint,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/** Decrypts and shows a captured picture; decoding happens off the main thread. */
@Composable
private fun MediaPicture(name: String) {
    val bitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, name) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.qx.dmsounds.AppGraph.media.load(name) }
    }
    val b = bitmap
    if (b == null) {
        Box(Modifier.size(200.dp, 140.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .25f)))
    } else {
        androidx.compose.foundation.Image(
            bitmap = b.asImageBitmap(),
            contentDescription = "Saved picture",
            modifier = Modifier
                .widthIn(max = 262.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
        )
    }
}

private fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

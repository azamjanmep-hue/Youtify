package com.azam.bgplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.azam.bgplayer.data.Track
import com.azam.bgplayer.data.formatDuration
import com.azam.bgplayer.data.formatMs
import com.azam.bgplayer.playback.PlayerConnection
import com.azam.bgplayer.playback.PlayerUiState

@Composable
fun Artwork(url: String, modifier: Modifier = Modifier, corner: Dp = 4.dp) {
    AsyncImage(
        model = url.ifEmpty { null },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Card2)
    )
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    liked: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(track.thumb, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    track.title,
                    color = if (isCurrent) Accent else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                listOf(track.artist, formatDuration(track.durationSec)).filter { it.isNotBlank() }
                    .joinToString(" • "),
                color = Dim,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (liked) Icon(Icons.Rounded.Favorite, null, tint = Accent, modifier = Modifier.size(18.dp))
        DownloadButton(track)
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, "More", tint = Dim)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Play next") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null) },
                    onClick = { menu = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to queue") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                    onClick = { menu = false; onAddToQueue() }
                )
                DropdownMenuItem(
                    text = { Text(if (liked) "Remove from Liked Songs" else "Add to Liked Songs") },
                    leadingIcon = {
                        Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null)
                    },
                    onClick = { menu = false; onToggleLike() }
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(
    s: PlayerUiState,
    liked: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onLike: () -> Unit
) {
    val t = s.current ?: return
    Column(
        Modifier
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2E2E2E))
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(t.thumb, Modifier.size(42.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, fontSize = 12.sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onLike) {
                Icon(
                    if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                    tint = if (liked) Accent else Color.White
                )
            }
            IconButton(onClick = onToggle) {
                if (s.buffering && !s.isPlaying) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(if (s.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White)
                }
            }
            IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White) }
        }
        val frac = if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = Color.White,
            trackColor = Color(0x33FFFFFF)
        )
    }
}

@Composable
fun FullPlayer(
    s: PlayerUiState,
    liked: Boolean,
    conn: PlayerConnection,
    onLike: () -> Unit,
    onClose: () -> Unit
) {
    val t = s.current ?: return
    var showQueue by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF5A0F2A), Color(0xFF2A0F3A), Bg)))
            .pointerInput(Unit) { detectTapGestures { } } // swallow taps so they don't reach the screen below
            .systemBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Text(
                "NOW PLAYING", Modifier.weight(1f), textAlign = TextAlign.Center,
                fontSize = 12.sp, letterSpacing = 1.5.sp, color = Dim, fontWeight = FontWeight.Bold
            )
            SleepTimerButton()
            IconButton(onClick = { showQueue = !showQueue }) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = if (showQueue) Accent else Color.White)
            }
        }

        if (showQueue) {
            Text("Up next", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(s.queue) { i, q ->
                    QueueRow(q, i == s.index, onClick = { conn.skipTo(i) }, onRemove = { conn.removeAt(i) })
                }
            }
        } else {
            Spacer(Modifier.weight(0.2f))
            Artwork(t.thumb, Modifier.fillMaxWidth().aspectRatio(1f), 8.dp)
            Spacer(Modifier.weight(0.2f))
        }

        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(t.artist, fontSize = 15.sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DownloadButton(t)
            IconButton(onClick = onLike) {
                Icon(
                    if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                    tint = if (liked) Accent else Color.White, modifier = Modifier.size(28.dp)
                )
            }
        }

        val dur = s.durationMs.coerceAtLeast(1)
        val frac = dragging ?: (s.positionMs.toFloat() / dur).coerceIn(0f, 1f)
        Slider(
            value = frac,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { conn.seekTo((it * dur).toLong()) }
                dragging = null
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color(0x4DFFFFFF)
            )
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatMs((frac * dur).toLong()), fontSize = 12.sp, color = Dim)
            Spacer(Modifier.weight(1f))
            Text(formatMs(s.durationMs), fontSize = 12.sp, color = Dim)
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { conn.toggleShuffle() }) {
                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (s.shuffle) Accent else Color.White)
            }
            IconButton(onClick = { conn.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Box(
                Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { conn.toggle() },
                contentAlignment = Alignment.Center
            ) {
                if (s.buffering && !s.isPlaying) {
                    CircularProgressIndicator(Modifier.size(30.dp), color = Color.Black, strokeWidth = 3.dp)
                } else {
                    Icon(
                        if (s.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause",
                        tint = Color.Black, modifier = Modifier.size(40.dp)
                    )
                }
            }
            IconButton(onClick = { conn.next() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = { conn.cycleRepeat() }) {
                Icon(
                    if (s.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repeat",
                    tint = if (s.repeatMode == Player.REPEAT_MODE_OFF) Color.White else Accent
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun QueueRow(track: Track, isCurrent: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(track.thumb, Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, color = if (isCurrent) Accent else Color.White, fontSize = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(track.artist, color = Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!isCurrent) {
            IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove", tint = Dim) }
        }
    }
}

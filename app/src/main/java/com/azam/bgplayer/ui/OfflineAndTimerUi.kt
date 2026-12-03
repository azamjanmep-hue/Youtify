package com.azam.bgplayer.ui

import android.text.format.Formatter
import android.widget.Toast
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azam.bgplayer.data.DownloadStore
import com.azam.bgplayer.data.Track
import com.azam.bgplayer.data.formatDuration
import com.azam.bgplayer.data.formatMs
import com.azam.bgplayer.playback.SleepTimer

/* ============================================================
 *  DOWNLOADS
 * ============================================================ */

/** Download icon for one song: Download -> progress ring (tap to cancel) -> tick (tap to remove). */
@Composable
fun DownloadButton(track: Track, modifier: Modifier = Modifier) {
    val downloads by DownloadStore.downloads.collectAsState()
    val progress by DownloadStore.progress.collectAsState()
    val key = remember(track.url) { DownloadStore.keyOf(track.url) }
    val done = downloads.any { DownloadStore.keyOf(it.url) == key }
    val p = progress[key]
    var confirmDelete by remember { mutableStateOf(false) }

    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        when {
            p != null -> {
                CircularProgressIndicator(
                    progress = { p },
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = Accent,
                    trackColor = Dim.copy(alpha = 0.25f),
                )
                IconButton(onClick = { DownloadStore.cancel(track) }) {
                    Icon(Icons.Rounded.Close, "Cancel download", Modifier.size(12.dp), tint = Dim)
                }
            }
            done -> IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.DownloadDone, "Downloaded", tint = Accent)
            }
            else -> IconButton(onClick = { DownloadStore.download(track) }) {
                Icon(Icons.Rounded.Download, "Download", tint = Dim)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Card,
            title = { Text("Remove download?", color = Color.White) },
            text = { Text("\"${track.title}\" will need internet to play again.", color = Dim) },
            confirmButton = {
                TextButton(onClick = { DownloadStore.delete(track); confirmDelete = false }) {
                    Text("Remove", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Dim) }
            },
        )
    }
}

/** "Download all" button for the Liked songs list. */
@Composable
fun DownloadAllButton(tracks: List<Track>, modifier: Modifier = Modifier) {
    val downloads by DownloadStore.downloads.collectAsState()
    val progress by DownloadStore.progress.collectAsState()
    val done = remember(downloads) { downloads.map { DownloadStore.keyOf(it.url) }.toSet() }
    val missing = tracks.count { DownloadStore.keyOf(it.url) !in done }
    val busy = tracks.count { progress.containsKey(DownloadStore.keyOf(it.url)) }

    OutlinedButton(
        onClick = { DownloadStore.downloadAll(tracks) },
        enabled = missing > 0 && busy == 0,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Icon(
            if (missing == 0) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
            null, Modifier.size(18.dp), tint = Accent,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            when {
                tracks.isEmpty() -> "Nothing to download"
                busy > 0 -> "Downloading $busy…"
                missing == 0 -> "All downloaded"
                else -> "Download all ($missing)"
            },
            color = Color.White, fontSize = 13.sp,
        )
    }
}

/** Shows Toasts for download finished / failed. Put it once inside YoutifyApp. */
@Composable
fun DownloadMessages() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        DownloadStore.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
}

/**
 * Downloads list as items of an existing LazyColumn (use this inside LibraryScreen's
 * LazyColumn for a "Downloads" tab). Collect the two states in the composable:
 *   val downloads by DownloadStore.downloads.collectAsState()
 *   val autoLiked by DownloadStore.autoDownloadLiked.collectAsState()
 */
fun LazyListScope.downloadsSection(vm: MainViewModel, downloads: List<Track>, autoLiked: Boolean) {
    item(key = "dl_header") { DownloadsHeader(vm, downloads, autoLiked) }
    if (downloads.isEmpty()) {
        item(key = "dl_empty") {
            Text(
                "No downloads yet.\nTap the download icon on any song, or turn on auto-download for liked songs.",
                color = Dim, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(24.dp),
            )
        }
    } else {
        itemsIndexed(downloads, key = { _, t -> "dl_" + t.url }) { index, track ->
            DownloadedRow(
                track = track,
                onClick = { vm.player.playList(downloads, index) },
            )
        }
    }
}

/** Full-screen version, if you prefer a separate screen/tab with its own list. */
@Composable
fun DownloadsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val downloads by DownloadStore.downloads.collectAsState()
    val autoLiked by DownloadStore.autoDownloadLiked.collectAsState()
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        downloadsSection(vm, downloads, autoLiked)
    }
}

@Composable
private fun DownloadsHeader(vm: MainViewModel, downloads: List<Track>, autoLiked: Boolean) {
    val context = LocalContext.current
    val size = remember(downloads) { Formatter.formatShortFileSize(context, DownloadStore.usedBytes()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            "${downloads.size} songs · $size · plays without internet",
            color = Dim, fontSize = 13.sp,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.player.playList(downloads, 0) },
                enabled = downloads.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                Spacer(Modifier.width(4.dp))
                Text("Play all", color = Color.White)
            }
            OutlinedButton(
                onClick = { vm.player.playList(downloads.shuffled(), 0) },
                enabled = downloads.isNotEmpty(),
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.Rounded.Shuffle, null, tint = Accent)
                Spacer(Modifier.width(4.dp))
                Text("Shuffle", color = Color.White)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Card)
                .clickable { DownloadStore.setAutoDownloadLiked(!autoLiked) }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-download liked songs", color = Color.White, fontSize = 14.sp)
                Text("Every song you like is saved for offline", color = Dim, fontSize = 12.sp)
            }
            Switch(
                checked = autoLiked,
                onCheckedChange = { DownloadStore.setAutoDownloadLiked(it) },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
            )
        }
    }
}

@Composable
private fun DownloadedRow(track: Track, onClick: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track.thumb, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DownloadDone, null, Modifier.size(14.dp), tint = Accent)
                Spacer(Modifier.width(4.dp))
                Text(
                    listOf(track.artist, formatDuration(track.durationSec))
                        .filter { it.isNotBlank() }.joinToString(" • "),
                    color = Dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = { confirmDelete = true }) {
            Icon(Icons.Rounded.Delete, "Remove download", tint = Dim)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Card,
            title = { Text("Remove download?", color = Color.White) },
            text = { Text("\"${track.title}\" will be deleted from this phone.", color = Dim) },
            confirmButton = {
                TextButton(onClick = { DownloadStore.delete(track); confirmDelete = false }) {
                    Text("Remove", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Dim) }
            },
        )
    }
}

/* ============================================================
 *  SLEEP TIMER
 * ============================================================ */

/** Moon icon; shows the countdown when a timer is running. Tap to set / change / cancel. */
@Composable
fun SleepTimerButton(modifier: Modifier = Modifier) {
    val remaining by SleepTimer.remainingMs.collectAsState()
    val endOfTrack by SleepTimer.endOfTrack.collectAsState()
    var open by remember { mutableStateOf(false) }
    val active = remaining != null || endOfTrack

    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Accent.copy(alpha = 0.15f) else Color.Transparent)
            .clickable { open = true }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Bedtime, "Sleep timer", tint = if (active) Accent else Dim)
        val label = when {
            remaining != null -> formatMs(remaining ?: 0L)
            endOfTrack -> "End of song"
            else -> null
        }
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(label, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    if (open) SleepTimerDialog(onDismiss = { open = false })
}

@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    val remaining by SleepTimer.remainingMs.collectAsState()
    val endOfTrack by SleepTimer.endOfTrack.collectAsState()
    val active = remaining != null || endOfTrack
    val options = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        icon = { Icon(Icons.Rounded.Bedtime, null, tint = Accent) },
        title = { Text("Sleep timer", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        remaining != null -> "Music stops and the app closes in ${formatMs(remaining ?: 0L)}"
                        endOfTrack -> "Music stops and the app closes after this song"
                        else -> "Stop the music and close the app after:"
                    },
                    color = Dim, fontSize = 14.sp,
                )
                options.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { min ->
                            TimerChip(
                                label = if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} hr" else "${min / 60}h ${min % 60}m",
                                modifier = Modifier.weight(1f),
                            ) { SleepTimer.start(min); onDismiss() }
                        }
                    }
                }
                TimerChip("End of current song", Modifier.fillMaxWidth()) {
                    SleepTimer.startEndOfTrack(); onDismiss()
                }
                if (remaining != null) {
                    TimerChip("+10 min", Modifier.fillMaxWidth()) { SleepTimer.extend(10) }
                }
            }
        },
        confirmButton = {
            if (active) {
                TextButton(onClick = { SleepTimer.cancel(); onDismiss() }) {
                    Text("Turn off timer", color = Accent)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Dim) }
        },
    )
}

@Composable
private fun TimerChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Card2)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1)
    }
}

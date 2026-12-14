package com.azam.bgplayer.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azam.bgplayer.R
import com.azam.bgplayer.data.DownloadStore
import com.azam.bgplayer.data.LibraryStore
import com.azam.bgplayer.data.Track
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun YoutifyApp(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showCreator by rememberSaveable { mutableStateOf(false) }
    val ps by vm.player.state.collectAsState()
    val liked by LibraryStore.liked.collectAsState()
    val likedUrls = remember(liked) { liked.map { it.url }.toSet() }

    LaunchedEffect(Unit) {
        while (true) {
            vm.player.tick()
            delay(500)
        }
    }
    BackHandler(enabled = showPlayer) { showPlayer = false }
    DownloadMessages()

    Box(Modifier.fillMaxSize().background(Bg)) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                Column(Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))) {
                    MiniPlayer(
                        s = ps,
                        liked = ps.current?.let { it.url in likedUrls } == true,
                        onOpen = { showPlayer = true },
                        onToggle = { vm.player.toggle() },
                        onNext = { vm.player.next() },
                        onLike = { ps.current?.let(LibraryStore::toggleLike) }
                    )
                    NavigationBar(containerColor = Color.Black.copy(alpha = 0.9f)) {
                        NavItem(tab == 0, Icons.Rounded.Home, "Home") { tab = 0 }
                        NavItem(tab == 1, Icons.Rounded.Search, "Search") { tab = 1 }
                        NavItem(tab == 2, Icons.Rounded.LibraryMusic, "Your Library") { tab = 2 }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when (tab) {
                    0 -> HomeScreen(vm, likedUrls, onSearch = { tab = 1 }, onAbout = { showCreator = true })
                    1 -> SearchScreen(vm, likedUrls)
                    else -> LibraryScreen(vm, likedUrls)
                }
            }
        }

        AnimatedVisibility(
            visible = showPlayer && ps.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            FullPlayer(
                s = ps,
                liked = ps.current?.let { it.url in likedUrls } == true,
                conn = vm.player,
                onLike = { ps.current?.let(LibraryStore::toggleLike) },
                onClose = { showPlayer = false }
            )
        }

        AnimatedVisibility(
            visible = showCreator,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            CreatorScreen(onClose = { showCreator = false })
        }

        if (showSplash) CollabSplash(onDone = { showSplash = false })
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    selected: Boolean, icon: ImageVector, label: String, onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, label) },
        label = { Text(label, fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = Color.White,
            unselectedIconColor = Dim,
            unselectedTextColor = Dim,
            indicatorColor = Color.Transparent
        )
    )
}

/** Track row wired to the player + library. */
@Composable
private fun TrackItem(vm: MainViewModel, list: List<Track>, index: Int, likedUrls: Set<String>, playAll: Boolean = true) {
    val ps by vm.player.state.collectAsState()
    val t = list[index]
    TrackRow(
        track = t,
        isCurrent = ps.current?.url == t.url,
        liked = t.url in likedUrls,
        onClick = { if (playAll) vm.player.playList(list, index) else vm.player.playList(listOf(t)) },
        onPlayNext = { vm.player.playNext(t); vm.toast("Playing next") },
        onAddToQueue = { vm.player.addToQueue(t); vm.toast("Added to queue") },
        onToggleLike = { LibraryStore.toggleLike(t) }
    )
}

@Composable
private fun Header(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = modifier.padding(16.dp, 20.dp, 16.dp, 12.dp))
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 20.dp, 16.dp, 10.dp))
}

@Composable
private fun Hint(text: String) {
    Text(
        text, color = Dim, fontSize = 15.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(32.dp)
    )
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

// ───────────────────────────── Home ─────────────────────────────

@Composable
fun HomeScreen(vm: MainViewModel, likedUrls: Set<String>, onSearch: () -> Unit, onAbout: () -> Unit = {}) {
    val recent by LibraryStore.recent.collectAsState()
    val liked by LibraryStore.liked.collectAsState()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo_mark), "Youtify", Modifier.size(36.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Youtify", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("× MEP Solutions", fontSize = 11.sp, color = Color(0xFF8CC63F), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onAbout) { Icon(Icons.Rounded.Info, "About the creator", tint = Dim) }
                SleepTimerButton()
            }
        }
        item { Header(greeting()) }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile(
                    "Liked Songs", Icons.Rounded.Favorite,
                    Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFE0569B))),
                    Modifier.weight(1f)
                ) {
                    if (liked.isEmpty()) vm.toast("No liked songs yet") else vm.player.playList(liked)
                }
                QuickTile(
                    "Shuffle history", Icons.Rounded.Shuffle,
                    Brush.linearGradient(listOf(Accent, Accent2)),
                    Modifier.weight(1f)
                ) {
                    if (recent.isEmpty()) vm.toast("Play something first") else vm.player.playList(recent.shuffled())
                }
            }
        }
        if (recent.isEmpty()) {
            item {
                Hint("Search for any song, or share a video from the YouTube app to Youtify.\n\nMusic keeps playing with the screen off.")
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = onSearch,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                    ) { Text("Search music", fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            item { SectionTitle("Recently played") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(recent.take(20)) { i, t ->
                        AlbumCard(t) { vm.player.playList(recent, i) }
                    }
                }
            }
            item { SectionTitle("Jump back in") }
            items(minOf(recent.size, 15)) { i -> TrackItem(vm, recent, i, likedUrls) }
        }
    }
}

@Composable
private fun QuickTile(title: String, icon: ImageVector, brush: Brush, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Card2)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).background(brush), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
        Text(
            title, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }
}

@Composable
private fun AlbumCard(t: Track, onClick: () -> Unit) {
    Column(Modifier.width(140.dp).clickable(onClick = onClick)) {
        Artwork(t.thumb, Modifier.size(140.dp), 6.dp)
        Spacer(Modifier.height(8.dp))
        Text(t.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(t.artist, fontSize = 12.sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ───────────────────────────── Search ─────────────────────────────

@Composable
fun SearchScreen(vm: MainViewModel, likedUrls: Set<String>) {
    val q by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val loading by vm.loading.collectAsState()
    val songs by vm.songsOnly.collectAsState()
    val error by vm.error.collectAsState()
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize()) {
        Header("Search")
        TextField(
            value = q,
            onValueChange = { vm.query.value = it },
            placeholder = { Text("What do you want to listen to?") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (q.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Rounded.Close, "Clear") }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search(); focus.clearFocus() }),
            shape = RoundedCornerShape(8.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black,
                cursorColor = Color.Black,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedLeadingIconColor = Color.Black,
                unfocusedLeadingIconColor = Color.Black,
                focusedTrailingIconColor = Color.Black,
                unfocusedTrailingIconColor = Color.Black,
                focusedPlaceholderColor = Color.DarkGray,
                unfocusedPlaceholderColor = Color.DarkGray
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Songs", songs) { vm.setSongsOnly(true) }
            Chip("Videos", !songs) { vm.setSongsOnly(false) }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
            error != null -> Hint(error ?: "")
            results.isEmpty() -> Hint("Find songs, artists and podcasts.\nTip: paste a YouTube link here to play it.")
            else -> LazyColumn(Modifier.fillMaxSize()) {
                // Tapping a result starts a radio: that song, then similar songs automatically.
                items(results.size) { i -> TrackItem(vm, results, i, likedUrls, playAll = false) }
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Card2,
            labelColor = Color.White,
            selectedContainerColor = Accent,
            selectedLabelColor = Color.White
        ),
        border = null
    )
}

// ───────────────────────────── Library ─────────────────────────────

@Composable
fun LibraryScreen(vm: MainViewModel, likedUrls: Set<String>) {
    val liked by LibraryStore.liked.collectAsState()
    val recent by LibraryStore.recent.collectAsState()
    val downloads by DownloadStore.downloads.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val list = if (tab == 0) liked else recent
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Header("Your Library", Modifier.weight(1f))
            // Phones like Xiaomi/Infinix/Tecno kill background apps; this opens the setting to allow it.
            IconButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
                vm.toast("Set Youtify to \"Don't optimize\" / \"No restrictions\"")
            }) {
                Icon(Icons.Rounded.BatteryChargingFull, "Battery settings", tint = Dim)
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Chip("Liked Songs (${liked.size})", tab == 0) { tab = 0 }
            Chip("History", tab == 1) { tab = 1 }
            Chip("Downloads (${downloads.size})", tab == 2) { tab = 2 }
        }
        if (tab == 2) {
            DownloadsScreen(vm)
        } else {
            if (list.isNotEmpty()) {
                Row(
                    Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { vm.player.playList(list) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Text("Play", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { vm.player.playList(list.shuffled()) }) {
                        Icon(Icons.Rounded.Shuffle, null, tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle", color = Color.White)
                    }
                    if (tab == 1) {
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { LibraryStore.clearRecent() }) {
                            Icon(Icons.Rounded.History, null, tint = Dim)
                            Text(" Clear", color = Dim)
                        }
                    }
                }
                if (tab == 0) {
                    DownloadAllButton(liked, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }
            if (list.isEmpty()) {
                Hint(if (tab == 0) "Songs you like will appear here.\nTap ♥ on any song." else "Songs you play will appear here.")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list.size) { i -> TrackItem(vm, list, i, likedUrls) }
                }
            }
        }
    }
}

package com.metalstream.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.metalstream.app.data.MetalStreamDatabase
import com.metalstream.app.data.PlaylistEntity
import com.metalstream.app.data.PlaylistTrackCrossRef
import com.metalstream.app.data.toTrackEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class NavTab(val route: String, val label: String, val icon: ImageVector) {
    LIBRARY("library", "Biblioteca", Icons.Default.LibraryMusic),
    PLAYLISTS("playlists", "Playlists", Icons.Default.QueueMusic),
    SEARCH("search", "Pesquisa", Icons.Default.Search)
}

@Composable
fun MetalStreamApp() {
    // Estado elevado (State Hoisting) - sobrevive a todas as trocas de ecrã!
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var playbackQueue by remember { mutableStateOf<List<Song>>(emptyList()) }
    var songToAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableFloatStateOf(0.0f) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isUserSeeking by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val database = remember { MetalStreamDatabase.getInstance(context) }
    val playlistDao = remember { database.playlistDao() }
    val playlists by playlistDao.getAllPlaylistsWithTracks().collectAsState(initial = emptyList())
    val coroutineScope = rememberCoroutineScope()

    val metalPlayer = remember {
        MetalPlayer(
            context = context,
            onIsPlayingChanged = { playing -> isPlaying = playing },
            onSongEnded = {
                if (playbackQueue.isNotEmpty()) {
                    currentIndex = (currentIndex + 1) % playbackQueue.size
                }
            },
            onError = { msg -> errorMessage = msg }
        )
    }

    DisposableEffect(Unit) {
        onDispose { metalPlayer.release() }
    }

    LaunchedEffect(Unit) {
        try {
            isLoading = true
            errorMessage = null
            val fetched = NetworkClient.api.getSongs()
            songs = fetched
            if (playbackQueue.isEmpty()) playbackQueue = fetched
            playlistDao.upsertTracks(fetched.map { it.toTrackEntity() })
            isLoading = false
        } catch (e: Exception) {
            errorMessage = "Erro ao contactar API: ${e.localizedMessage}"
            isLoading = false
        }
    }

    val currentSong = playbackQueue.getOrNull(currentIndex)

    LaunchedEffect(currentSong?.id) {
        currentSong?.let { metalPlayer.playSong(it) }
    }

    LaunchedEffect(isPlaying, currentSong?.id) {
        while (true) {
            val total = metalPlayer.getDurationMs()
            if (total > 0L) {
                durationMs = total
            } else if (currentSong != null) {
                durationMs = (currentSong.durationSeconds * 1000).toLong()
            }

            if (!isUserSeeking) {
                val pos = metalPlayer.getCurrentPositionMs()
                currentPositionMs = pos
                sliderPosition = if (durationMs > 0L) {
                    (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }

            if (!isPlaying) break
            delay(500L)
        }
    }

    val metalDarkColors = darkColorScheme(
        primary = Color(0xFFE50914),
        background = Color(0xFF121212),
        surface = Color(0xFF1E1E1E),
        onBackground = Color.White,
        onSurface = Color.White
    )

    val goToNext = {
        if (playbackQueue.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % playbackQueue.size
        }
    }

    val goToPrevious = {
        if (playbackQueue.isNotEmpty()) {
            currentIndex = if (currentIndex - 1 < 0) playbackQueue.size - 1 else currentIndex - 1
        }
    }

    MaterialTheme(colorScheme = metalDarkColors) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                // O Mini-Player e a Barra Inferior só escondem o Mini-Player quando o Player está em ecrã inteiro
                Column {
                    if (currentSong != null && currentRoute != "player") {
                        MiniPlayerBar(
                            song = currentSong,
                            isPlaying = isPlaying,
                            progress = sliderPosition,
                            onTogglePlayPause = { metalPlayer.togglePlayPause() },
                            onNext = goToNext,
                            onExpand = { navController.navigate("player") }
                        )
                    }
                    if (currentRoute != "player") {
                        NavigationBar(containerColor = Color(0xFF181818)) {
                            NavTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray,
                                        indicatorColor = Color(0xFF2A1416)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = NavTab.LIBRARY.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(NavTab.LIBRARY.route) {
                    LibraryScreen(
                        songs = songs,
                        currentSong = currentSong,
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onSongClick = { index ->
                            playbackQueue = songs
                            currentIndex = index
                        },
                        onAddToPlaylistClick = { song ->
                            songToAddToPlaylist = song
                        }
                    )
                }
                composable(NavTab.PLAYLISTS.route) {
                    PlaylistsScreen(
                        playlists = playlists,
                        librarySongs = songs,
                        currentSong = currentSong,
                        onCreatePlaylist = { name ->
                            coroutineScope.launch {
                                playlistDao.insertPlaylist(PlaylistEntity(name = name))
                            }
                        },
                        onDeletePlaylist = { playlist ->
                            coroutineScope.launch {
                                playlistDao.deletePlaylist(playlist)
                            }
                        },
                        onAddTrackToPlaylist = { playlistId, song ->
                            coroutineScope.launch {
                                playlistDao.upsertTrack(song.toTrackEntity())
                                playlistDao.addTrackToPlaylist(
                                    PlaylistTrackCrossRef(playlistId = playlistId, trackId = song.id)
                                )
                            }
                        },
                        onRemoveTrackFromPlaylist = { playlistId, trackId ->
                            coroutineScope.launch {
                                playlistDao.removeTrackFromPlaylist(
                                    PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId)
                                )
                            }
                        },
                        onPlayPlaylist = { queue, startIndex ->
                            if (queue.isNotEmpty()) {
                                playbackQueue = queue
                                currentIndex = startIndex
                            }
                        }
                    )
                }
                composable(NavTab.SEARCH.route) {
                    SearchScreen()
                }
                composable("player") {
                    PlayerScreen(
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        sliderPosition = sliderPosition,
                        currentTimeMs = if (isUserSeeking) (sliderPosition * durationMs).toLong() else currentPositionMs,
                        durationMs = durationMs,
                        hasSongs = playbackQueue.isNotEmpty(),
                        onSliderChange = { newVal ->
                            isUserSeeking = true
                            sliderPosition = newVal
                        },
                        onSliderChangeFinished = {
                            val targetMs = (sliderPosition * durationMs).toLong()
                            metalPlayer.seekTo(targetMs)
                            currentPositionMs = targetMs
                            isUserSeeking = false
                        },
                        onTogglePlayPause = {
                            if (currentSong != null) metalPlayer.togglePlayPause()
                        },
                        onPrevious = goToPrevious,
                        onNext = goToNext,
                        onCollapse = { navController.popBackStack() }
                    )
                }
            }
        }

        if (songToAddToPlaylist != null) {
            val targetSong = songToAddToPlaylist!!
            AlertDialog(
                onDismissRequest = { songToAddToPlaylist = null },
                title = { Text("Adicionar \"${targetSong.title}\"") },
                text = {
                    if (playlists.isEmpty()) {
                        Text("Cria primeiro uma playlist no separador Playlists.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                            items(playlists) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            coroutineScope.launch {
                                                playlistDao.upsertTrack(targetSong.toTrackEntity())
                                                playlistDao.addTrackToPlaylist(
                                                    PlaylistTrackCrossRef(
                                                        playlistId = item.playlist.playlistId,
                                                        trackId = targetSong.id
                                                    )
                                                )
                                            }
                                            songToAddToPlaylist = null
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(item.playlist.name, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { songToAddToPlaylist = null }) {
                        Text("Fechar")
                    }
                }
            )
        }
    }
}

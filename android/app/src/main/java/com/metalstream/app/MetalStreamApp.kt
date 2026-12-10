package com.metalstream.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay

private enum class NavTab(val route: String, val label: String, val icon: ImageVector) {
    LIBRARY("library", "Biblioteca", Icons.Default.LibraryMusic),
    PLAYLISTS("playlists", "Playlists", Icons.Default.QueueMusic),
    SEARCH("search", "Pesquisa", Icons.Default.Search)
}

@Composable
fun MetalStreamApp() {
    // Estado elevado (State Hoisting) - sobrevive a todas as trocas de ecrã!
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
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

    val metalPlayer = remember {
        MetalPlayer(
            context = context,
            onIsPlayingChanged = { playing -> isPlaying = playing },
            onSongEnded = {
                if (songs.isNotEmpty()) {
                    currentIndex = (currentIndex + 1) % songs.size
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
            songs = NetworkClient.api.getSongs()
            isLoading = false
        } catch (e: Exception) {
            errorMessage = "Erro ao contactar API: ${e.localizedMessage}"
            isLoading = false
        }
    }

    val currentSong = songs.getOrNull(currentIndex)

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
        if (songs.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % songs.size
        }
    }

    val goToPrevious = {
        if (songs.isNotEmpty()) {
            currentIndex = if (currentIndex - 1 < 0) songs.size - 1 else currentIndex - 1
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
                            currentIndex = index
                        }
                    )
                }
                composable(NavTab.PLAYLISTS.route) {
                    PlaylistsScreen()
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
                        hasSongs = songs.isNotEmpty(),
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
    }
}
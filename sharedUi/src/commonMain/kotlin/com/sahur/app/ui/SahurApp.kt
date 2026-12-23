package com.sahur.app.ui

import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import com.sahur.app.platform.IO
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sahur.app.bridge.BrowseSection
import com.sahur.app.bridge.BrowseSectionItem
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.components.SpotifyLikeButton
import com.sahur.app.ui.screens.AlbumScreen
import com.sahur.app.ui.screens.ArtistAllSongsScreen
import com.sahur.app.ui.screens.ArtistScreen
import com.sahur.app.ui.screens.HomeScreen
import com.sahur.app.ui.screens.LibraryScreen
import com.sahur.app.ui.screens.MetricsScreen
import com.sahur.app.ui.screens.NewReleasesScreen
import com.sahur.app.ui.screens.PlaylistScreen
import com.sahur.app.ui.screens.RadioScreen
import com.sahur.app.ui.screens.SearchScreen
import com.sahur.app.ui.screens.TrackScreen
import com.sahur.app.ui.screens.YtMusicAlbumScreen
import com.sahur.app.ui.screens.YtMusicArtistScreen
import com.sahur.app.ui.screens.YtMusicLocalPlaylistScreen
import com.sahur.app.ui.screens.YtMusicPlaylistScreen
import com.sahur.app.ui.screens.YtMusicSearchScreen
import com.sahur.app.ui.theme.SahurTheme
import com.sahur.app.util.LinkTarget
import com.sahur.app.util.canonicalUrl
import com.sahur.app.util.deepLinkToken
import com.sahur.app.util.bouncingMarquee
import kotlinx.coroutines.launch
import com.sahur.app.Screen
import com.sahur.app.bridge.toFullTrack
import com.sahur.app.homeError
import com.sahur.app.navigateDeepLink
import com.sahur.app.resumeListening
import com.sahur.app.ui.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SahurApp(
    spotifyRepo: SpotifyRepository,
    shell: AppShell,
    modifier: Modifier = Modifier,
    initialDeepLink: String? = null,
    intentFlow: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    onLanguageChanged: (String) -> Unit = {}
) {
    val platform = LocalAppPlatform.current
    val services = LocalAppServices.current
    // Single shared YTM repository so favorites/playlists stay consistent across the library tab
    // and all first-class YTM screens.
    val ytmRepo = remember { YtMusicRepository(platform.filesDir) }
    val saveableStateHolder = rememberSaveableStateHolder()

    val audioPlayerService = com.sahur.app.player.LocalPlayer.current
    // Don't tear down the player on every Activity dispose (rotation/recomposition would kill
    // playback mid-song). Persist state synchronously; the foreground service + onTaskRemoved
    // handle actual teardown when the user leaves for real.
    DisposableEffect(audioPlayerService) {
        onDispose {
            audioPlayerService.saveNow()
        }
    }


    var isRunning by remember { mutableStateOf(false) }
    // Optimistic login: if a saved session already exists (sp_dc cookie), enter the app directly
    // (with cached Home/library and local music accessible) and refresh the token IN THE BACKGROUND,
    // instead of blocking the whole app behind a network validation that, if Spotify fails, would
    // leave the user stuck on the login screen unable to even open local music.
    var isLoggedIn by remember { mutableStateOf(spotifyRepo.hasSavedSession()) }
    // «Keep Spotify up to date»: the day's batch, if it is on and due (docs `31` §13.3).
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.sahur.app.metrics.SpotifyKeepUp.runIfDue(platform.prefs(), spotifyRepo)
        }
    }
    // The saved session was revoked: Home says so in place of its sections, once, instead of the
    // whole app turning into a login screen as it did up to 3.7.
    var sessionExpired by remember { mutableStateOf(false) }
    var showWebView by remember { mutableStateOf(false) }
    var browseSections by remember { mutableStateOf<List<BrowseSection>?>(null) }
    // What you were in the middle of. Refreshed whenever Home becomes visible, because it changes
    // while you are elsewhere in the app — playing something is what updates it.
    var continueListening by remember {
        mutableStateOf<List<com.sahur.app.bridge.ListeningSession>>(emptyList())
    }
    var listenAgain by remember { mutableStateOf(com.sahur.app.bridge.ListenAgain()) }
    LaunchedEffect(Unit) { com.sahur.app.bridge.SmartDownloads.start(platform, ytmRepo) }
    LaunchedEffect(Unit) { com.sahur.app.bridge.YtmAccountSession.start(platform) }
    com.sahur.app.ui.screens.MyDevicesPresence(spotifyRepo, ytmRepo)
    /** The row being resumed, if any — it refetches the context, which is not instant. */
    var resumingSessionId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val coroutineScope = rememberCoroutineScope()
    val navigationStack = remember { mutableStateListOf<Screen>(Screen.Home) }

    // Settings category is hoisted here so it survives pushing a sub-screen (View Logs, Metrics,
    // Match editor…) and popping back — otherwise Settings recomposes fresh at the root menu instead of
    // returning to the category you came from.
    var settingsCategory by rememberSaveable { mutableStateOf<String?>(null) }

    // Hoisted state for LibraryScreen to survive rotation and navigation pops
    // Without an account the Spotify tabs only offer to connect one, so start on the music that is here.
    var librarySelectedTab by rememberSaveable {
        mutableStateOf(
            com.sahur.app.ui.screens.LibraryTab.ALL
        )
    }
    var librarySelectedGroup by rememberSaveable { mutableStateOf("Tracks") }

    LaunchedEffect(Unit) {
        if (initialDeepLink != null) {
            navigateDeepLink(initialDeepLink, navigationStack, audioPlayerService, shell::resolveMapsLink)
        }
    }

    LaunchedEffect(intentFlow) {
        intentFlow.collect { deepLink ->
            navigateDeepLink(deepLink, navigationStack, audioPlayerService, shell::resolveMapsLink)
        }
    }

    // What a platform screen reaches in the root.
    val host = ShellHost(
        spotifyRepo = spotifyRepo,
        ytmRepo = ytmRepo,
        player = audioPlayerService,
        navigate = { navigationStack.add(it) },
        back = { if (navigationStack.size > 1) navigationStack.removeAt(navigationStack.lastIndex) },
        isSignedInNow = { isLoggedIn },
        signIn = { showWebView = true },
        isSigningInNow = { showWebView },
        signedOut = {
            shell.onSignedOut()
            isLoggedIn = false
            browseSections = null
            errorMessage = null
        },
        settingsCategoryNow = { settingsCategory },
        onSettingsCategory = { settingsCategory = it },
        onLanguageChanged = { newCode ->
            onLanguageChanged(newCode)
            coroutineScope.launch {
                try {
                    browseSections = spotifyRepo.getBrowseSections(10)
                } catch (e: Exception) {
                    com.sahur.app.platform.Log.w("SahurApp", "Failed to refresh", e)
                }
            }
        },
    )
    // Updates, Drive sync, the web player mode (Android's).
    shell.StartupEffects(host)

    // Physical / Gesture Back Button handling
    PlatformBackHandler(enabled = navigationStack.size > 1) {
        navigationStack.removeAt(navigationStack.lastIndex)
    }

    // Background session refresh (we're already INSIDE if a session existed, see isLoggedIn).
    // Non-blocking: Home shows its own spinner/cache and the other tabs (Search/Library/local) remain
    // navigable meanwhile. A TRANSIENT network failure keeps the user inside with cached data
    // (restoreSession does not clear credentials in that case); only a REALLY dead session
    // (credentials cleared) sends the user to the login screen.
    LaunchedEffect(Unit) {
        // Whatever Home showed last time, before anything touches the network. Without it a start
        // with no connection was a spinner and then an error, with nothing else on the screen.
        // How long each step of Home takes, one line each (tag HomeTiming). Home was reported slow
        // on an iPhone 15 (docs serie-4.x/31 §4) with nothing to say which step: the cache, the
        // session or the sections. These lines are what the next test reads.
        val t0 = com.sahur.app.platform.currentTimeMillis()
        fun since() = com.sahur.app.platform.currentTimeMillis() - t0
        if (spotifyRepo.hasSavedSession()) {
            browseSections = spotifyRepo.cachedBrowseSections()
            com.sahur.app.platform.Log.i("HomeTiming", "cached sections (${browseSections?.size ?: 0}) at ${since()} ms")
        }
        if (spotifyRepo.hasSavedSession()) {
            isRunning = true
            val result = spotifyRepo.restoreSession()
            com.sahur.app.platform.Log.i("HomeTiming", "session restored (${result?.success}) at ${since()} ms")
            if (result?.success == true) {
                try {
                    browseSections = spotifyRepo.getBrowseSections(10)
                    com.sahur.app.platform.Log.i("HomeTiming", "sections fetched (${browseSections?.size ?: 0}) at ${since()} ms")
                } catch (e: Exception) {
                    errorMessage = homeError(platform, e.message)
                }
            } else if (!spotifyRepo.hasSavedSession()) {
                // Dead session (really revoked/expired → restoreSession cleared the credentials).
                // The app stays usable; Home asks to sign in again where the sections were.
                isLoggedIn = false
                browseSections = null
                sessionExpired = true
            } else {
                // A saved session still exists = transient failure: stay with the cached Home.
                errorMessage = homeError(platform, result?.error)
            }
            isRunning = false
        }
    }

    if (showWebView) {
        shell.SignIn(
            onLogin = { codeOrCookie ->
                showWebView = false
                isRunning = true

                coroutineScope.launch {
                    val result = spotifyRepo.login(codeOrCookie)
                    if (result.success) {
                        isLoggedIn = true
                        sessionExpired = false
                        // Whatever sent us to the login screen is over. Without this, the "Saved
                        // session expired" that the start-up restore left here outlived the login
                        // that answered it, and Home showed it with a retry button over a session
                        // that was working — only the retry cleared it.
                        errorMessage = null
                        try {
                            browseSections = spotifyRepo.getBrowseSections(10)
                        } catch (e: Exception) {
                            errorMessage = homeError(platform, e.message)
                        }
                    } else {
                        errorMessage = "Authentication failed: ${result.error}"
                        // A stale `sp_dc` that persists in the WebView (from closing the app mid-login)
                        // can auto-trigger this login and fail repeatedly. On failure, clear the cookies
                        // so the next attempt shows a clean form.
                        shell.onLoginFailed()
                    }
                    isRunning = false
                }
            },
            onCancel = { showWebView = false }
        )
        return
    }

    // No login wall since 4.0. Up to 3.7 this was a full-screen "Login to Spotify" that stood in front
    // of everything — local music, YouTube Music, settings — none of which needs Spotify. Signing in
    // is now offered where Spotify is what is missing: Home, the Spotify tabs of the library, and
    // Settings.

    // Render screen based on current navigation stack state
    val currentScreen = navigationStack.lastOrNull() ?: Screen.Home
    val bottomNavScreens = listOf(Screen.Home, Screen.Search, Screen.Library)
    val isBottomNavScreen = bottomNavScreens.contains(currentScreen)
    val isTravelScreen = currentScreen is Screen.Travel

    val playerStateHolder = audioPlayerService.state.collectAsState()
    val playerState by playerStateHolder
    // IMPORTANT: currentTrack must be a LIVE read (derivedStateOf), not a flat snapshot. The screen
    // content is wrapped in `remember(currentScreen){ movableContentOf { … } }` (below), which
    // captures variables once per screen. A `val currentTrack = playerState.currentTrack` would
    // freeze there until the screen changes → the miniplayer and the green "now playing" highlight
    // would stay on the previous song. With derivedStateOf, reading `currentTrack` inside the
    // movableContent recomposes when the track changes.
    val currentTrack by remember { derivedStateOf { playerStateHolder.value.currentTrack } }
    val likedLabel = stringResource(Res.string.library_tab_liked_tracks)
    val likedContext = remember(likedLabel) {
        com.sahur.app.player.PlaybackContext(
            id = com.sahur.app.player.PlaybackContext.LIKED_SONGS_ID,
            label = likedLabel
        )
    }

    LaunchedEffect(currentTrack?.id) {
        val current = currentTrack?.id
        if (current != null && currentScreen is Screen.TrackDetail) {
            if (currentScreen.id != current) {
                navigationStack[navigationStack.lastIndex] = Screen.TrackDetail(current)
            }
        }
    }

    val isLandscape = isLandscape()
	val IsWide = IsWideWindow()
	val CoverUrl by remember { derivedStateOf { playerStateHolder.value.currentTrack?.effectiveCoverUrl() } }
	com.sahur.app.ui.theme.FollowCoverColor(CoverUrl)

	fun PlayFrom(Tracks: List<com.sahur.app.bridge.FullTrack>, Index: Int, Context: com.sahur.app.player.PlaybackContext? = null) {

		val Chosen = Tracks.getOrNull(Index) ?: return
		val Tap = platform.prefs().getString("playback_tap") ?: "list"

		if (Tap == "queue" && playerStateHolder.value.queue.isNotEmpty()) {
			audioPlayerService.enqueue(Chosen)
			platform.toast(Res.string.added_to_queue)
			return
		}
		if (Tap == "single") {
			audioPlayerService.loadPlaylist(listOf(Chosen), 0)
			return
		}
		audioPlayerService.loadPlaylist(Tracks, Index, context = Context)

	}

    shell.SystemBars(isLandscape)


    Scaffold(
        bottomBar = {
            if (IsWide || isTravelScreen) return@Scaffold // Travel draws its own miniplayer over the map.
            Column(modifier = Modifier.fillMaxWidth()) {
                OfflineBanner(platform)
                com.sahur.app.ui.screens.PlayingElsewhereNotice()
                ResumedNotice(audioPlayerService)
                if (currentTrack != null && currentScreen !is Screen.TrackDetail) {
                    val queueIndex = playerState.queue.indexOfFirst { it.id == currentTrack!!.id }
// "Previous" is never disabled: on the first track it rewinds, which is what the notification has
// always done and what the core answers with (`Effect::SeekTo(0)`). Greying it out here was the UI
// disagreeing with the engine about what the button does -- and the notification button proved which
// of the two was right.
                    val hasPrevious = queueIndex >= 0
                    val hasNext = queueIndex != -1 && queueIndex < playerState.queue.lastIndex

                    MiniPlayer(
                        track = currentTrack!!,
                        isPlaying = playerState.isPlaying,
                        isBuffering = playerState.isBuffering,
                        positionMs = playerState.positionMs,
                        durationMs = playerState.durationMs,
                        hasPrevious = hasPrevious,
                        hasNext = hasNext,
                        onTogglePlayPause = { audioPlayerService.togglePlayPause() },
                        onSkipPrevious = { audioPlayerService.skipToPrevious() },
                        onSkipNext = { audioPlayerService.skipToNext() },
                        onClick = {
                            currentTrack!!.id?.let { id ->
                                navigationStack.add(Screen.TrackDetail(id))
                            }
                        }
                    )
                }
                if (isBottomNavScreen && !isLandscape) {
                    NavigationBar(
                        containerColor = DarkBackground,
                        contentColor = Accent
                    ) {
                        NavigationBarItem(
                            selected = currentScreen == Screen.Home,
                            onClick = {
                                if (currentScreen != Screen.Home) {
                                    navigationStack.removeAll { bottomNavScreens.contains(it) }
                                    navigationStack.add(Screen.Home)
                                }
                            },
                            icon = { 
                                val activeDownloads by services.activeDownloadCount.collectAsState()
                                if (activeDownloads > 0 && currentScreen != Screen.Home) {
                                    androidx.compose.material3.BadgedBox(
                                        badge = {
                                            androidx.compose.material3.Badge(containerColor = Color.Red) {
                                                Text(activeDownloads.toString(), color = Color.White)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Home, contentDescription = stringResource(Res.string.nav_home))
                                    }
                                } else {
                                    Icon(Icons.Default.Home, contentDescription = stringResource(Res.string.nav_home))
                                }
                            },
                            label = { Text(stringResource(Res.string.nav_home)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray,
                                indicatorColor = DarkSurfaceHigh
                            )
                        )
                        NavigationBarItem(
                            selected = currentScreen == Screen.Search,
                            onClick = {
                                if (currentScreen != Screen.Search) {
                                    navigationStack.removeAll { bottomNavScreens.contains(it) }
                                    navigationStack.add(Screen.Search)
                                }
                            },
                            icon = { Icon(Icons.Default.Search, contentDescription = stringResource(Res.string.nav_search)) },
                            label = { Text(stringResource(Res.string.nav_search)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray,
                                indicatorColor = DarkSurfaceHigh
                            )
                        )
                        NavigationBarItem(
                            selected = currentScreen == Screen.Library,
                            onClick = {
                                if (currentScreen != Screen.Library) {
                                    navigationStack.removeAll { bottomNavScreens.contains(it) }
                                    navigationStack.add(Screen.Library)
                                }
                            },
                            icon = { Icon(Icons.Default.LibraryMusic, contentDescription = stringResource(Res.string.nav_library)) },
                            label = { Text(stringResource(Res.string.nav_library)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray,
                                indicatorColor = DarkSurfaceHigh
                            )
                        )
                    }
                }
            }
        },
        containerColor = DarkBackground,
        contentWindowInsets = if (isLandscape || isTravelScreen) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets
    ) { paddingValues ->
        val contentModifier = if (isLandscape) {
            modifier.fillMaxSize()
        } else {
            modifier.fillMaxSize().padding(paddingValues)
        }
        val screenKey = when (currentScreen) {
            is Screen.Home -> "Home"
            is Screen.Search -> "Search"
            is Screen.Library -> "Library"
            is Screen.PlaylistDetail -> "PlaylistDetail_${currentScreen.id}"
            is Screen.AlbumDetail -> "AlbumDetail_${currentScreen.id}"
            is Screen.ArtistDetail -> "ArtistDetail_${currentScreen.id}"
            is Screen.ArtistAllSongs -> "ArtistAllSongs_${currentScreen.id}"
            is Screen.TrackDetail -> "TrackDetail_${currentScreen.id}"
            is Screen.RadioDetail -> "RadioDetail_${currentScreen.trackId}"
            is Screen.YtmSearch -> "YtmSearch"
            is Screen.YtmAlbumDetail -> "YtmAlbumDetail_${currentScreen.browseId}"
            is Screen.YtmArtistDetail -> "YtmArtistDetail_${currentScreen.channelId}"
            is Screen.YtmPlaylistDetail -> "YtmPlaylistDetail_${currentScreen.playlistId}"
            is Screen.YtmLocalPlaylistDetail -> "YtmLocalPlaylistDetail_${currentScreen.localId}"
            is Screen.Settings -> "Settings"
            is Screen.WebPlayer -> "WebPlayer"
            is Screen.MatchEditor -> "MatchEditor"
            is Screen.Downloads -> "Downloads"
            is Screen.CustomDownload -> "CustomDownload"
            is Screen.LogViewer -> "LogViewer"
            is Screen.NanoChat -> "NanoChat"
            is Screen.AudioLab -> "AudioLab"
            is Screen.Metrics -> "Metrics"
            is Screen.NewReleases -> "NewReleases"
            is Screen.Dj -> "Dj"
            is Screen.Travel -> "Travel"
            is Screen.TravelWithDestination -> "TravelDest_${currentScreen.lat}_${currentScreen.lon}"
        }

        val screenContent = remember(currentScreen) {
            movableContentOf {
                saveableStateHolder.SaveableStateProvider(screenKey) {
                    when (currentScreen) {
                    is Screen.Home -> {
                        // Refreshed whenever Home is shown: what you were in the middle of changes
                        // while you are somewhere else in the app, because playing is what changes it.
                        LaunchedEffect(currentScreen) {
                            continueListening = com.sahur.app.bridge.ContinueListening.list()
                        }
                        LaunchedEffect(currentScreen) {
                            runCatching {
                                com.sahur.app.metrics.ListeningTracker.migrateLegacyFile(platform)
                                com.sahur.app.bridge.CoreRequests.listenAgain(com.sahur.app.util.deviceZoneOffsetsJson(), songs = 20, shortcuts = 8)
                            }.onSuccess { listenAgain = it }
                                .onFailure { com.sahur.app.platform.Log.w("SahurApp", "nothing to listen to again", it) }
                        }
                        val openLibrary = { tab: com.sahur.app.ui.screens.LibraryTab ->
                            librarySelectedTab = tab
                            navigationStack.removeAll { it in bottomNavScreens }
                            navigationStack.add(Screen.Library)
                        }
                        // Without an account Home is built from the public catalogue and your history.
                        var publicSections by remember { mutableStateOf<List<BrowseSection>>(emptyList()) }
                        LaunchedEffect(isLoggedIn) {
                            if (!isLoggedIn) publicSections = com.sahur.app.bridge.PublicHome.sections(platform, spotifyRepo)
                        }
                        HomeScreen(
                            browseSections = browseSections,
                            publicSections = publicSections,
                            isRunning = isRunning,
                            errorMessage = errorMessage,
                            isSignedIn = isLoggedIn,
                            sessionExpired = sessionExpired,
                            onSignIn = { showWebView = true },
                            onRetry = {
                                if (!isLoggedIn) {
                                    coroutineScope.launch { publicSections = com.sahur.app.bridge.PublicHome.sections(platform, spotifyRepo, refresh = true) }
                                    return@HomeScreen
                                }

                                coroutineScope.launch {
                                    isRunning = true
                                    errorMessage = null
                                    try {
                                        browseSections = spotifyRepo.getBrowseSections(10)
                                    } catch (e: Exception) {
                                        errorMessage = homeError(platform, e.message)
                                    }
                                    isRunning = false
                                }
                            },
                            onItemClick = { item ->
                                when (item) {
                                    is BrowseSectionItem.PlaylistItem -> {
                                        navigationStack.add(Screen.PlaylistDetail(item.playlist.id, item.playlist.name, item.playlist.images))
                                    }
                                    is BrowseSectionItem.AlbumItem -> {
                                        navigationStack.add(Screen.AlbumDetail(item.album.id, item.album.name, item.album.images))
                                    }
                                }
                            },
                            onSettingsClick = {
                                navigationStack.add(Screen.Settings)
                            },
                            onDownloadsClick = {
                                navigationStack.add(Screen.Downloads)
                            },
                            onNewReleasesClick = {
                                navigationStack.add(Screen.NewReleases)
                            },
                            onMetricsClick = {
                                navigationStack.add(Screen.Metrics)
                            },
                            onDjClick = {
                                navigationStack.add(Screen.Dj)
                            },
                            onTravelClick = {
                                navigationStack.add(Screen.Travel)
                            },
                            onWebPlayerClick = {
                                navigationStack.add(Screen.WebPlayer)
                            },
                            again = listenAgain,
                            LocalCount = spotifyRepo.localTracks.size,
                            LocalAlbums = remember(spotifyRepo.localTracks.size) {
                                spotifyRepo.localTracks.sortedByDescending { it.addedAt }.distinctBy { it.album?.id }
                                    .mapNotNull { Song -> Song.album?.copy(artists = Song.artists) }.take(20).map { BrowseSectionItem.AlbumItem(it) }
                            },
                            LikedCount = spotifyRepo.likedTracks.size,
                            OnShuffleAll = { audioPlayerService.shufflePlay(spotifyRepo.localTracks + spotifyRepo.likedTracks) },
                            OnOpenAll = { openLibrary(com.sahur.app.ui.screens.LibraryTab.ALL) },
                            againActions = com.sahur.app.ui.screens.HomeAgainActions(
                                onPlay = { songs, index -> audioPlayerService.loadPlaylist(songs.map { it.toFullTrack() }, index) },
                                onOpen = { s ->
                                    navigationStack.add(
                                        when {
                                            s.kind == "album" && s.youtubeMusic -> Screen.YtmAlbumDetail(s.id, s.name)
                                            s.kind == "album" -> Screen.AlbumDetail(
                                                s.id, s.name, listOfNotNull(s.imageUrl.ifBlank { null }?.let { com.sahur.app.bridge.SpotifyImage(it, 640, 640) })
                                            )
                                            s.youtubeMusic -> Screen.YtmArtistDetail(s.id, s.name)
                                            else -> Screen.ArtistDetail(s.id)
                                        }
                                    )
                                },
                                onLiked = if (isLoggedIn) ({ openLibrary(com.sahur.app.ui.screens.LibraryTab.TRACKS) }) else null,
                                onLocalMusic = if (spotifyRepo.localTracks.isNotEmpty()) ({ openLibrary(com.sahur.app.ui.screens.LibraryTab.LOCAL) }) else null,
                            ),
                            continueListening = continueListening,
                            resumingId = resumingSessionId,
                            onResumeListening = { session ->
                                // Resuming refetches the whole context, which on a long playlist is
                                // several round trips — long enough that without a spinner the row
                                // looks like it did nothing, and long enough to be tapped again
                                // while the first one is still in flight. Guarding on the id rather
                                // than on a plain boolean so a *different* row can still be tapped.
                                if (resumingSessionId == null) {
                                    resumingSessionId = session.id
                                    coroutineScope.launch {
                                        try {
                                            resumeListening(
                                                session,
                                                spotifyRepo,
                                                audioPlayerService,
                                                // The spinner ends when the music starts, not when
                                                // the rest of the playlist finishes arriving —
                                                // which now happens afterwards, in the background.
                                                onPlaying = { resumingSessionId = null }
                                            )
                                            continueListening =
                                                com.sahur.app.bridge.ContinueListening.list()
                                        } finally {
                                            // Also here, because a resume that failed before playing
                                            // anything would otherwise leave the row permanently
                                            // dead. Setting it twice costs nothing.
                                            resumingSessionId = null
                                        }
                                    }
                                }
                            },
                            onForgetListening = { session ->
                                coroutineScope.launch {
                                    com.sahur.app.bridge.ContinueListening.forget(session.id)
                                    continueListening =
                                        com.sahur.app.bridge.ContinueListening.list()
                                }
                            }
                        )
                    }
                    is Screen.Search -> {
                        SearchScreen(
                            spotifyRepo = spotifyRepo,
                            onTrackClick = { track -> audioPlayerService.loadPlaylist(listOf(track), 0) },
                            // Pasting a track link opens its detail (doesn't fabricate an
                            // empty stub and try to play it).
                            onOpenTrack = { id -> navigationStack.add(Screen.TrackDetail(id)) },
                            onAddToQueue = { track -> audioPlayerService.enqueue(track) },
                            onGoToQueue = {
                                currentTrack?.id?.let { id ->
                                    navigationStack.add(Screen.TrackDetail(id, openQueue = true))
                                }
                            },
                            onAlbumClick = { id, name, images ->
                                navigationStack.add(Screen.AlbumDetail(id, name, images))
                            },
                            onPlaylistClick = { id, name, images ->
                                navigationStack.add(Screen.PlaylistDetail(id, name, images))
                            },
                            onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                            onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                            currentTrackId = currentTrack?.id
                        )
                    }
                    is Screen.Library -> {
                        LibraryScreen(
                            spotifyRepo = spotifyRepo,
                            isSignedIn = isLoggedIn,
                            onSignIn = { showWebView = true },
                            selectedTab = librarySelectedTab,
                            onTabSelected = { librarySelectedTab = it },
                            selectedGroup = librarySelectedGroup,
                            onGroupSelected = { librarySelectedGroup = it },
                            onPlaylistClick = { id, name, images ->
                                navigationStack.add(Screen.PlaylistDetail(id, name, images))
                            },
                            onAlbumClick = { id, name, images ->
                                navigationStack.add(Screen.AlbumDetail(id, name, images))
                            },
                            onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                            onShufflePlay = { audioPlayerService.shufflePlay(it) },
                            onLikedTrackClick = { tracks, index ->
                                PlayFrom(tracks, index, likedContext)
                            },
                            onLikedShufflePlay = { audioPlayerService.shufflePlay(it, likedContext) },
                            onAddToQueue = { track -> audioPlayerService.enqueue(track) },
                            onGoToQueue = {
                                currentTrack?.id?.let { id ->
                                    navigationStack.add(Screen.TrackDetail(id, openQueue = true))
                                }
                            },
                            onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                            onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                            onOpenSettings = { navigationStack.add(Screen.Settings) },
                            ytmRepo = ytmRepo,
                            onYtmOpenSearch = { navigationStack.add(Screen.YtmSearch) },
                            onYtmOpenAlbum = { id, title -> navigationStack.add(Screen.YtmAlbumDetail(id, title)) },
                            onYtmOpenArtist = { id, name -> navigationStack.add(Screen.YtmArtistDetail(id, name)) },
                            onYtmOpenLocalPlaylist = { id -> navigationStack.add(Screen.YtmLocalPlaylistDetail(id)) },
                            onYtmOpenPlaylist = { id, title -> navigationStack.add(Screen.YtmPlaylistDetail(id, title)) },
                            onYtmPasteLink = {
                                val pasted = platform.readClipboard()
                                if (pasted.isNullOrBlank()) {
                                    platform.toast(Res.string.paste_clipboard_empty)
                                } else when (val link = LinkTarget.parse(pasted)) {
                                    is LinkTarget.YtmTrack ->
                                        navigateDeepLink("ytmtrack:${link.id}", navigationStack, audioPlayerService)
                                    is LinkTarget.YtmAlbum -> navigationStack.add(Screen.YtmAlbumDetail(link.id, ""))
                                    is LinkTarget.YtmArtist -> navigationStack.add(Screen.YtmArtistDetail(link.id, ""))
                                    is LinkTarget.YtmPlaylist -> navigationStack.add(Screen.YtmPlaylistDetail(link.id, ""))
                                    // A Spotify link pasted into the YouTube Music screen is a link,
                                    // just not one this screen can open.
                                    else -> platform.toast(Res.string.paste_no_ytm_link)
                                }
                            },
                            currentTrackId = currentTrack?.id
                        )
                    }
                is Screen.PlaylistDetail -> {
                    PlaylistScreen(
                        playlistId = currentScreen.id,
                        playlistName = currentScreen.name,
                        playlistImages = currentScreen.images,
                        spotifyRepo = spotifyRepo,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index ->
                            PlayFrom(
                                tracks, index,
                                com.sahur.app.player.PlaybackContext(
                                    id = com.sahur.app.player.ContextRef.Playlist(currentScreen.id).wire,
                                    label = currentScreen.name,
                                    imageUrl = currentScreen.images.firstOrNull()?.url.orEmpty()
                                )
                            )
                        },
                        onAddToQueue = { track -> audioPlayerService.enqueue(track) },
                        onGoToQueue = {
                            currentTrack?.id?.let { id ->
                                navigationStack.add(Screen.TrackDetail(id, openQueue = true))
                            }
                        },
                        onAlbumClick = { id, name, images ->
                            navigationStack.add(Screen.AlbumDetail(id, name, images))
                        },
                        onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                        onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                        onShufflePlay = { audioPlayerService.shufflePlay(it) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.AlbumDetail -> {
                    AlbumScreen(
                        albumId = currentScreen.id,
                        albumName = currentScreen.name,
                        albumImages = currentScreen.images,
                        spotifyRepo = spotifyRepo,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index ->
                            PlayFrom(
                                tracks, index,
                                com.sahur.app.player.PlaybackContext(
                                    id = com.sahur.app.player.ContextRef.Album(currentScreen.id).wire,
                                    label = currentScreen.name,
                                    imageUrl = currentScreen.images.firstOrNull()?.url.orEmpty()
                                )
                            )
                        },
                        onAddToQueue = { track -> audioPlayerService.enqueue(track) },
                        onGoToQueue = {
                            currentTrack?.id?.let { id ->
                                navigationStack.add(Screen.TrackDetail(id, openQueue = true))
                            }
                        },
                        onAlbumClick = { id, name, images ->
                            navigationStack.add(Screen.AlbumDetail(id, name, images))
                        },
                        onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                        onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                        onShufflePlay = { audioPlayerService.shufflePlay(it) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.ArtistDetail -> {
                    ArtistScreen(
                        artistId = currentScreen.id,
                        spotifyRepo = spotifyRepo,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        onAddToQueue = { track -> audioPlayerService.enqueue(track) },
                        onGoToQueue = {
                            currentTrack?.id?.let { id ->
                                navigationStack.add(Screen.TrackDetail(id, openQueue = true))
                            }
                        },
                        onAlbumClick = { id, name, images -> navigationStack.add(Screen.AlbumDetail(id, name, images)) },
                        onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                        onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                        onShufflePlay = { audioPlayerService.shufflePlay(it) },
                        onViewAllSongs = { name -> navigationStack.add(Screen.ArtistAllSongs(currentScreen.id, name)) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.ArtistAllSongs -> {
                    ArtistAllSongsScreen(
                        artistId = currentScreen.id,
                        artistName = currentScreen.name,
                        spotifyRepo = spotifyRepo,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        onShufflePlay = { audioPlayerService.shufflePlay(it) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.TrackDetail -> {
                    TrackScreen(
                        trackId = currentScreen.id,
                        spotifyRepo = spotifyRepo,
                        audioPlayerService = audioPlayerService,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onAlbumClick = { id, name, images -> navigationStack.add(Screen.AlbumDetail(id, name, images)) },
                        onArtistClick = { id -> navigationStack.add(Screen.ArtistDetail(id)) },
                        onGoToRadio = { id, name -> navigationStack.add(Screen.RadioDetail(id, name)) },
                        ytmRepo = ytmRepo,
                        openQueueOnOpen = currentScreen.openQueue
                    )
                }
                is Screen.RadioDetail -> {
                    RadioScreen(
                        trackId = currentScreen.trackId,
                        trackName = currentScreen.trackName,
                        spotifyRepo = spotifyRepo,
                        audioPlayerService = audioPlayerService,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onOpenTrack = { id -> navigationStack.add(Screen.TrackDetail(id)) }
                    )
                }
                is Screen.NewReleases -> {
                    NewReleasesScreen(
                        spotifyRepo = spotifyRepo,
                        onBackClick = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onAlbumClick = { id, name, images -> navigationStack.add(Screen.AlbumDetail(id, name, images)) }
                    )
                }
                is Screen.YtmSearch -> {
                    YtMusicSearchScreen(
                        repo = ytmRepo,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        onAlbum = { id, title -> navigationStack.add(Screen.YtmAlbumDetail(id, title)) },
                        onArtist = { id, name -> navigationStack.add(Screen.YtmArtistDetail(id, name)) },
                        onPlaylist = { id, title -> navigationStack.add(Screen.YtmPlaylistDetail(id, title)) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.YtmAlbumDetail -> {
                    YtMusicAlbumScreen(
                        repo = ytmRepo,
                        browseId = currentScreen.browseId,
                        title = currentScreen.title,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.YtmArtistDetail -> {
                    YtMusicArtistScreen(
                        repo = ytmRepo,
                        channelId = currentScreen.channelId,
                        name = currentScreen.name,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        onAlbum = { id, title -> navigationStack.add(Screen.YtmAlbumDetail(id, title)) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.YtmPlaylistDetail -> {
                    YtMusicPlaylistScreen(
                        repo = ytmRepo,
                        playlistId = currentScreen.playlistId,
                        title = currentScreen.title,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.YtmLocalPlaylistDetail -> {
                    YtMusicLocalPlaylistScreen(
                        repo = ytmRepo,
                        localId = currentScreen.localId,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onTrackClick = { tracks, index -> PlayFrom(tracks, index) },
                        currentTrackId = currentTrack?.id
                    )
                }
                is Screen.Downloads -> {
                    com.sahur.app.ui.screens.DownloadsScreen(
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) },
                        onOpenCustom = { navigationStack.add(Screen.CustomDownload) }
                    )
                }
                is Screen.Travel, is Screen.TravelWithDestination -> {
                    val destination = currentScreen as? Screen.TravelWithDestination
                    val index = playerState.queue.indexOfFirst { it.id == currentTrack?.id }
                    com.sahur.app.ui.screens.TravelScreen(
                        spotifyRepo = spotifyRepo,
                        onPlayTracks = { tracks -> if (tracks.isNotEmpty()) audioPlayerService.loadPlaylist(tracks, 0) },
                        onBack = { host.back() },
                        currentTrack = currentTrack,
                        isPlaying = playerState.isPlaying,
                        isBuffering = playerState.isBuffering,
                        positionMs = playerState.positionMs,
                        durationMs = playerState.durationMs,
                        hasPrev = index > 0,
                        hasNext = index != -1 && index < playerState.queue.lastIndex,
                        onTogglePlayPause = { audioPlayerService.togglePlayPause() },
                        onSkipPrev = { audioPlayerService.skipToPrevious() },
                        onSkipNext = { audioPlayerService.skipToNext() },
                        onMiniPlayerClick = {
                            currentTrack?.id?.let { id -> navigationStack.add(Screen.TrackDetail(id)) }
                        },
                        initialDestination = destination?.let {
                            com.sahur.app.travel.TravelRouting.Geo(lat = it.lat, lon = it.lon, label = it.label ?: "")
                        }
                    )
                }
                // Not moved yet (docs serie-4.x/27): the platform draws them.
                is Screen.WebPlayer, is Screen.CustomDownload,
                is Screen.AudioLab -> shell.PlatformScreen(currentScreen, host)
                is Screen.NanoChat -> {
                    // The platform's model (Gemini Nano on Android); without one, the shell's screen.
                    val chat = services.chatModel()
                    if (chat == null) shell.PlatformScreen(currentScreen, host)
                    else com.sahur.app.ui.screens.NanoChatScreen(
                        chat = chat,
                        onBack = { host.back() },
                        spotifyRepo = spotifyRepo,
                        nowPlaying = currentTrack,
                        queue = playerState.queue,
                        onPlayTracks = { tracks -> if (tracks.isNotEmpty()) audioPlayerService.loadPlaylist(tracks, 0) },
                        onEnqueueTracks = { tracks -> if (tracks.isNotEmpty()) audioPlayerService.enqueueAll(tracks) },
                        onControl = { action ->
                            when (action) {
                                com.sahur.app.dj.ChatAction.Pause -> audioPlayerService.pause()
                                com.sahur.app.dj.ChatAction.Resume -> audioPlayerService.play()
                                com.sahur.app.dj.ChatAction.Next -> audioPlayerService.skipToNext()
                                com.sahur.app.dj.ChatAction.Previous -> audioPlayerService.skipToPrevious()
                                else -> {}
                            }
                        }
                    )
                }
                is Screen.Dj -> {
                    // currentTrack and playerState are read through their State, so the DJ sees the
                    // song and queue of the moment it is asked, not of when the screen opened.
                    com.sahur.app.ui.screens.DjScreen(
                        spotifyRepo = spotifyRepo,
                        nowPlaying = currentTrack,
                        queue = playerState.queue,
                        onPlayTracks = { tracks -> if (tracks.isNotEmpty()) audioPlayerService.loadPlaylist(tracks, 0) },
                        onEnqueueTracks = { tracks -> if (tracks.isNotEmpty()) audioPlayerService.enqueueAll(tracks) },
                        onBack = { host.back() },
                        onOpenSettings = { navigationStack.add(Screen.Settings) }
                    )
                }
                is Screen.Settings -> com.sahur.app.ui.screens.SettingsScreen(shell, host)
                is Screen.MatchEditor -> {
                    com.sahur.app.ui.screens.MatchEditorScreen(
                        spotifyRepo = spotifyRepo,
                        audioPlayerService = audioPlayerService,
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) }
                    )
                }
                is Screen.LogViewer -> {
                    com.sahur.app.ui.screens.LogViewerScreen(
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) }
                    )
                }
                is Screen.Metrics -> {
                    MetricsScreen(
                        onBack = { navigationStack.removeAt(navigationStack.lastIndex) }
                    )
                }
            }
                }
            }
        }

		if (IsWide && !isTravelScreen) {
			com.sahur.app.ui.shell.WideShell(
				Host = host,
				CurrentScreen = currentScreen,
				CurrentTab = librarySelectedTab,
				OnRoot = { Target ->
					navigationStack.removeAll { it != Screen.Home }
					if (navigationStack.isEmpty()) navigationStack.add(Screen.Home)
					if (Target != Screen.Home) navigationStack.add(Target)
				},
				OnLibrary = { Tab ->
					librarySelectedTab = Tab
					navigationStack.removeAll { it != Screen.Home }
					if (navigationStack.isEmpty()) navigationStack.add(Screen.Home)
					navigationStack.add(Screen.Library)
				},
				Notices = {
					OfflineBanner(platform)
					com.sahur.app.ui.screens.PlayingElsewhereNotice()
					ResumedNotice(audioPlayerService)
				},
			) { screenContent() }
		} else if (isLandscape && isBottomNavScreen) {
            Row(modifier = contentModifier) {
                NavigationRail(
                    containerColor = DarkBackground,
                    contentColor = Accent,
                    modifier = Modifier.fillMaxHeight(),
                    windowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    NavigationRailItem(
                        selected = currentScreen == Screen.Home,
                        onClick = {
                            if (currentScreen != Screen.Home) {
                                navigationStack.removeAll { bottomNavScreens.contains(it) }
                                navigationStack.add(Screen.Home)
                            }
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = stringResource(Res.string.nav_home)) },
                        label = { Text(stringResource(Res.string.nav_home)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            unselectedIconColor = Color.LightGray,
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = DarkSurfaceHigh
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NavigationRailItem(
                        selected = currentScreen == Screen.Search,
                        onClick = {
                            if (currentScreen != Screen.Search) {
                                navigationStack.removeAll { bottomNavScreens.contains(it) }
                                navigationStack.add(Screen.Search)
                            }
                        },
                        icon = { Icon(Icons.Default.Search, contentDescription = stringResource(Res.string.nav_search)) },
                        label = { Text(stringResource(Res.string.nav_search)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            unselectedIconColor = Color.LightGray,
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = DarkSurfaceHigh
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NavigationRailItem(
                        selected = currentScreen == Screen.Library,
                        onClick = {
                            if (currentScreen != Screen.Library) {
                                navigationStack.removeAll { bottomNavScreens.contains(it) }
                                navigationStack.add(Screen.Library)
                            }
                        },
                        icon = { Icon(Icons.Default.LibraryMusic, contentDescription = stringResource(Res.string.nav_library)) },
                        label = { Text(stringResource(Res.string.nav_library)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            unselectedIconColor = Color.LightGray,
                            unselectedTextColor = Color.LightGray,
                            indicatorColor = DarkSurfaceHigh
                        )
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    screenContent()
                }
            }
        } else {
            Box(modifier = contentModifier) {
                screenContent()
            }
        }
    }
}

/**
 * Said while there is no network, over whatever screen it is. The platforms answer whether there is
 * one but do not all tell when that changes, so it is asked; twice in a row, or changing from wifi to
 * mobile data would flash it.
 */
@Composable
private fun OfflineBanner(platform: AppPlatform) {
    val offline by androidx.compose.runtime.produceState(false, platform) {
        var missed = 0
        while (true) {
            val online = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { platform.isOnline() }
            missed = if (online) 0 else missed + 1
            value = missed >= 2
            kotlinx.coroutines.delay(if (missed == 1) 1_000 else 10_000)
        }
    }
    if (!offline) return
    Text(
        stringResource(Res.string.offline_banner),
        color = Color.White,
        fontSize = 12.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth().background(Color(0xFF424242)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/**
 * "Resumed at 34:12 · Start over" (4.9), while a long track has just picked up where it was left.
 * It goes away by itself after a few seconds; the place is kept unless "start over" is pressed.
 */
@Composable
private fun ResumedNotice(audioPlayerService: com.sahur.app.player.PlayerController) {
    val resumed by audioPlayerService.resumedAt.collectAsState()
    val at = resumed ?: return
    LaunchedEffect(at) {
        kotlinx.coroutines.delay(8_000)
        audioPlayerService.dismissResumed()
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .background(DarkSurfaceHigh, AppShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 2.dp)
    ) {
        Text(
            stringResource(Res.string.resumed_at, formatPlace(at.second)),
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        androidx.compose.material3.TextButton(onClick = { audioPlayerService.startOver() }) {
            Text(stringResource(Res.string.start_over), color = Accent)
        }
    }
}

/** 34:12, or 1:34:12 past the hour. */
private fun formatPlace(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) formatHourMinSec(h, m, sec) else formatMinSec(m, sec)
}

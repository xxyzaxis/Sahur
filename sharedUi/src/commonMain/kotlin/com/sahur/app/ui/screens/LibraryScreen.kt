@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sahur.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.AlertDialog
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.sahur.app.ui.design.DropdownMenu
import com.sahur.app.ui.design.DropdownMenuItem
import com.sahur.app.ui.design.HorizontalDivider
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import androidx.compose.material3.MaterialTheme
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import com.sahur.app.ui.design.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.design.AsyncImage
import com.sahur.app.ui.resources.*
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.LocalFolders
import com.sahur.app.bridge.LocalPlaylist
import com.sahur.app.bridge.M3u
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.bridge.YtmTrack
import com.sahur.app.ui.components.TrackOptionsMenuBottomSheet
import com.sahur.app.ui.components.TrackRowItem
import kotlinx.coroutines.launch

enum class LibraryTab {
    ALL,
    PLAYLISTS,
    ALBUMS,
    ARTISTS,
    TRACKS,
    LOCAL,
    YTMUSIC
}


@Composable
fun LibraryLocalMusic(
    spotifyRepo: SpotifyRepository,
    onTrackClick: (List<FullTrack>, Int) -> Unit,
    onAddToQueue: (FullTrack) -> Unit,
    onGoToQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onAlbumClick: (String, String, List<SpotifyImage>) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String, String, List<SpotifyImage>) -> Unit,
    currentTrackId: String?,
    searchQuery: String = "",
    selectedGroup: String,
    onGroupSelected: (String) -> Unit
) {
    val platform = com.sahur.app.ui.LocalAppPlatform.current
    val tracks = spotifyRepo.localTracks
    val isLoading = spotifyRepo.isScanningLocalTracks
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedTrackForMenu by remember { mutableStateOf<FullTrack?>(null) }

    val prefs = platform.prefs("sahur_settings")
    val localMusicDirs = platform.MusicFolders()
    
    LaunchedEffect(localMusicDirs) {
        spotifyRepo.scanLocalMusic()
    }

    val sortedTracks: List<FullTrack> = tracks.sortedBy { it.name.lowercase().trim() }

    // The sixth and last of the `contains` predicates this screen used to carry. Local files are
    // where accent-folding earns its keep most: the tags come from whatever ripped or tagged them,
    // so `Bjork` and `Björk` are both in there and neither used to find the other.
    remember(sortedTracks) {
        com.sahur.app.util.LocalSearch.index(
            com.sahur.app.util.LocalSearch.LOCAL,
            sortedTracks,
            { it.id },
            { listOf(it.name) + it.artists.map { a -> a.name } + listOf(it.album?.name.orEmpty()) }
        )
        sortedTracks
    }
    val filteredTracks: List<FullTrack> = remember(sortedTracks, searchQuery) {
        com.sahur.app.util.LocalSearch.filter(
            com.sahur.app.util.LocalSearch.LOCAL, sortedTracks, searchQuery
        ) { it.id }
    }

    val albumGroups: List<Pair<String, List<FullTrack>>> = filteredTracks.groupBy { it.album?.name ?: "Unknown Album" }
        .toList().sortedBy { it.first.lowercase().trim() }
    // Every artist of a track, not just the first: "A; B" is filed under both (ArtistSeparators).
    val artistGroups: List<Pair<String, List<FullTrack>>> = filteredTracks
        .flatMap { t -> t.artists.map { it.name }.ifEmpty { listOf("Unknown Artist") }.distinct().map { it to t } }
        .groupBy({ it.first }, { it.second })
        .toList().sortedBy { it.first.lowercase().trim() }

    val isLandscape = com.sahur.app.ui.isLandscape()
    val bottomPadding = if (isLandscape) 16.dp else 100.dp
    val groupOptions = listOf(
        stringResource(Res.string.local_group_tracks) to "Tracks",
        stringResource(Res.string.local_group_albums) to "Albums",
        stringResource(Res.string.local_group_artists) to "Artists",
        stringResource(Res.string.local_group_folders) to "Folders",
        stringResource(Res.string.local_group_playlists) to "Playlists",
        stringResource(Res.string.local_group_favorites) to "Favorites"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = com.sahur.app.ui.design.Space.Page - 8.dp, vertical = 4.dp)) {
            com.sahur.app.ui.design.Segments(groupOptions.map { it.second to it.first }, selectedGroup, OnChoose = onGroupSelected)
        }

        // Content
        if (localMusicDirs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.library_local_not_configured), color = SecondaryText)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Text(stringResource(Res.string.library_local_configure_btn), color = LightText)
                    }
                }
            }
        } else if (isLoading && tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else if (errorMessage != null && tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
            }
        } else if (filteredTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.library_local_no_tracks), color = SecondaryText)
            }
        } else when (selectedGroup) {
            "Tracks" -> {
                val tracksLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = tracksLazyListState,
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(filteredTracks, key = { index, t -> t.id ?: "local_${index}_${t.name.hashCode()}" }) { index, track ->
                            val cover = track.externalUri.takeIf { it.isNotBlank() }
                            TrackRowItem(
                                index = index + 1,
                                track = track,
                                fallbackCoverUrl = cover,
                                onClick = { onTrackClick(filteredTracks, index) },
                                isLiked = track.id?.let { spotifyRepo.isLocalFavorite(it) } ?: false,
                                isCurrentTrack = track.id == currentTrackId,
                                onLikeToggle = { track.id?.let { spotifyRepo.toggleLocalFavorite(it) } },
                                onMoreClick = { selectedTrackForMenu = track }
                            )
                        }
                    }
                    VerticalScrollbarWithTooltip(
                        lazyListState = tracksLazyListState,
                        itemsCount = filteredTracks.size,
                        getDateForItem = { "" },
                        onDragStateChanged = { },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomPadding)
                    )
                }
            }
            "Albums" -> {
                val albumsLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = albumsLazyListState,
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        albumGroups.forEach { (albumName, albumTracks) ->
                            item(key = "album_$albumName") {
                                val sortedTracks = albumTracks.sortedBy { it.name.lowercase() }
                                SearchResultRow(
                                    title = albumName,
                                    subtitle = pluralStringResource(Res.plurals.track_count, albumTracks.size, albumTracks.size),
                                    imageUrl = albumTracks.firstOrNull()?.externalUri,
                                    onClick = {
                                        val localId = "local_album:$albumName"
                                        SpotifyRepository.localAlbumTracks[localId] = sortedTracks
                                        onAlbumClick(localId, albumName, emptyList())
                                    }
                                )
                            }
                        }
                    }
                    VerticalScrollbarWithTooltip(
                        lazyListState = albumsLazyListState,
                        itemsCount = albumGroups.size,
                        getDateForItem = { "" },
                        onDragStateChanged = { },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomPadding)
                    )
                }
            }
            "Artists" -> {
                val artistsLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = artistsLazyListState,
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        artistGroups.forEach { (artistName, artistTracks) ->
                            item(key = "artist_$artistName") {
                                val sortedTracks = artistTracks.sortedBy { it.name.lowercase() }
                                SearchResultRow(
                                    title = artistName,
                                    subtitle = pluralStringResource(Res.plurals.track_count, artistTracks.size, artistTracks.size),
                                    imageUrl = artistTracks.firstOrNull()?.externalUri,
                                    isCircle = true,
                                    onClick = {
                                        val localId = "local_artist:$artistName"
                                        SpotifyRepository.localArtistTracks[localId] = sortedTracks
                                        onArtistClick(localId)
                                    }
                                )
                            }
                        }
                    }
                    VerticalScrollbarWithTooltip(
                        lazyListState = artistsLazyListState,
                        itemsCount = artistGroups.size,
                        getDateForItem = { "" },
                        onDragStateChanged = { },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomPadding)
                    )
                }
            }

            // Local playlists: create, list, and navigate to the detail view.
            "Playlists" -> {
                val playlistsLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                // No remember: reading the SnapshotStateList during composition recomposes on add/remove.
                val playlists = spotifyRepo.localPlaylists.filter {
                    searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
                }
                var showCreateDialog by remember { mutableStateOf(false) }
                var newPlaylistName by remember { mutableStateOf("") }
                var pendingDelete by remember { mutableStateOf<LocalPlaylist?>(null) }
                val deletedMsg = stringResource(Res.string.local_playlist_deleted)
                val m3uPlatform = com.sahur.app.ui.LocalAppPlatform.current
                val importM3u = com.sahur.app.ui.rememberOpenTextFile(
                    listOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "*/*")
                ) { picked ->
                    val read = picked ?: return@rememberOpenTextFile
                    read.fold(
                        onSuccess = { file ->
                            val (pl, missing) = spotifyRepo.importM3u(file.name, file.text)
                            m3uPlatform.toast(Res.string.m3u_imported, pl.trackIds.size, missing, long = true)
                        },
                        onFailure = { m3uPlatform.toast(Res.string.m3u_import_failed, long = true) },
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = playlistsLazyListState,
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "create_local_playlist") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCreateDialog = true }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Glyphs.Add, contentDescription = null, tint = Accent)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    stringResource(Res.string.local_playlist_create),
                                    color = LightText, style = com.sahur.app.ui.design.Type.Body, fontWeight = FontWeight.Medium
)
                            }
                        }
                        item(key = "import_m3u") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { importM3u() }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Glyphs.FileOpen, contentDescription = null, tint = Accent)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    stringResource(Res.string.m3u_import),
                                    color = LightText, style = com.sahur.app.ui.design.Type.Body, fontWeight = FontWeight.Medium
)
                            }
                        }
                        items(playlists.size, key = { playlists[it].id }) { i ->
                            val pl = playlists[i]
                            LocalPlaylistRow(
                                playlist = pl,
                                resolvedTracks = remember(pl.id, pl.trackIds.size) {
                                    spotifyRepo.localPlaylistTracks(pl.id)
                                },
                                onClick = {
                                    val resolved = spotifyRepo.localPlaylistTracks(pl.id)
                                    SpotifyRepository.localPlaylistTracksCache[pl.id] = resolved
                                    onPlaylistClick(pl.id, pl.name, emptyList())
                                },
                                onDelete = { pendingDelete = pl }
                            )
                        }
                    }
                    VerticalScrollbarWithTooltip(
                        lazyListState = playlistsLazyListState,
                        itemsCount = playlists.size + 1,
                        getDateForItem = { "" },
                        onDragStateChanged = { },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomPadding)
                    )
                }

                if (showCreateDialog) {
                    AlertDialog(
                        onDismissRequest = { showCreateDialog = false; newPlaylistName = "" },
                        title = { Text(stringResource(Res.string.local_playlist_create)) },
                        text = {
                            OutlinedTextField(
                                value = newPlaylistName,
                                onValueChange = { newPlaylistName = it },
                                singleLine = true,
                                placeholder = { Text(stringResource(Res.string.local_playlist_name_hint)) }
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                if (newPlaylistName.isNotBlank()) {
                                    spotifyRepo.createLocalPlaylist(newPlaylistName.trim())
                                }
                                showCreateDialog = false
                                newPlaylistName = ""
                            }) { Text(stringResource(Res.string.local_playlist_create_confirm)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCreateDialog = false; newPlaylistName = "" }) {
                                Text(stringResource(Res.string.cancel))
                            }
                        }
                    )
                }

                pendingDelete?.let { pl ->
                    AlertDialog(
                        onDismissRequest = { pendingDelete = null },
                        title = { Text(stringResource(Res.string.local_playlist_delete)) },
                        text = { Text(stringResource(Res.string.local_playlist_delete_msg)) },
                        confirmButton = {
                            TextButton(onClick = {
                                spotifyRepo.deleteLocalPlaylist(pl.id)
                                platform.toast(deletedMsg)
                                pendingDelete = null
                            }) { Text(stringResource(Res.string.local_playlist_delete_confirm), color = com.sahur.app.ui.theme.Danger) }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDelete = null }) {
                                Text(stringResource(Res.string.cancel))
                            }
                        }
                    )
                }
            }

            // Local favorites: "local:" tracks marked as favorites.
            "Folders" -> {
                val pathById = remember(filteredTracks) {
                    filteredTracks.associate { (it.id ?: "") to it.id?.let { id -> M3u.pathOf(id) } }
                }
                val root = remember(pathById) { LocalFolders.root(pathById.values.filterNotNull()) }
                var folderAt by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
                val at = folderAt?.takeIf { LocalFolders.isUnder(it, root) } ?: root
                val level = remember(pathById, at) { LocalFolders.level(filteredTracks, { pathById[it.id ?: ""] }, at) }
                var pendingExclude by remember { mutableStateOf<LocalFolders.Folder?>(null) }
                com.sahur.app.ui.PlatformBackHandler(enabled = at != root) {
                    folderAt = at.substringBeforeLast('/')
                }
                val foldersLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(
                    state = foldersLazyListState,
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "folder_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = at != root) { folderAt = at.substringBeforeLast('/') }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (at != root) {
                                Icon(Glyphs.ArrowBack, contentDescription = stringResource(Res.string.settings_back), tint = SecondaryText)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                at.removePrefix("/storage/emulated/0").ifEmpty { "/" },
                                color = SecondaryText, fontSize = 13.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                    items(level.folders, key = { "folder_${it.path}" }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { folderAt = folder.path }
                                .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Glyphs.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(folder.name, color = LightText, fontSize = 16.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(pluralStringResource(Res.plurals.track_count, folder.trackCount, folder.trackCount), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                            }
                            IconButton(onClick = { pendingExclude = folder }) {
                                Icon(Glyphs.VisibilityOff, contentDescription = stringResource(Res.string.local_folder_exclude), tint = SecondaryText)
                            }
                        }
                    }
                    itemsIndexed(level.tracks, key = { index, t -> t.id ?: "folder_track_$index" }) { index, track ->
                        TrackRowItem(
                            index = index + 1,
                            track = track,
                            fallbackCoverUrl = track.externalUri.takeIf { it.isNotBlank() },
                            onClick = { onTrackClick(level.tracks, index) },
                            isLiked = track.id?.let { spotifyRepo.isLocalFavorite(it) } ?: false,
                            isCurrentTrack = track.id == currentTrackId,
                            onLikeToggle = { track.id?.let { spotifyRepo.toggleLocalFavorite(it) } },
                            onMoreClick = { selectedTrackForMenu = track }
                        )
                    }
                }
                pendingExclude?.let { folder ->
                    AlertDialog(
                        onDismissRequest = { pendingExclude = null },
                        title = { Text(stringResource(Res.string.local_folder_exclude)) },
                        text = { Text(stringResource(Res.string.local_folder_exclude_msg, folder.name)) },
                        confirmButton = {
                            TextButton(onClick = {
                                spotifyRepo.excludeLocalFolder(folder.path)
                                pendingExclude = null
                            }) { Text(stringResource(Res.string.local_folder_exclude_confirm)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingExclude = null }) { Text(stringResource(Res.string.cancel)) }
                        }
                    )
                }
            }
            "Favorites" -> {
                val favsLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
                // No remember: localFavoriteTracks() reads the observable localTracks and localFavoriteIds.
                val favs = spotifyRepo.localFavoriteTracks().filter {
                    searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = favsLazyListState,
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(favs, key = { index, t -> t.id ?: "fav_${index}_${t.name.hashCode()}" }) { index, track ->
                            val cover = track.externalUri.takeIf { it.isNotBlank() }
                            TrackRowItem(
                                index = index + 1,
                                track = track,
                                fallbackCoverUrl = cover,
                                onClick = { onTrackClick(favs, index) },
                                isLiked = true,
                                isCurrentTrack = track.id == currentTrackId,
                                onLikeToggle = { track.id?.let { spotifyRepo.toggleLocalFavorite(it) } },
                                onMoreClick = { selectedTrackForMenu = track }
                            )
                        }
                    }
                    if (favs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(Res.string.local_favorites_empty), color = SecondaryText)
                        }
                    }
                    VerticalScrollbarWithTooltip(
                        lazyListState = favsLazyListState,
                        itemsCount = favs.size,
                        getDateForItem = { "" },
                        onDragStateChanged = { },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomPadding)
                    )
                }
            }
        }
    }


    // Bottom sheet accessible from both drill-down and main views
    if (selectedTrackForMenu != null) {
        TrackOptionsMenuBottomSheet(
            track = selectedTrackForMenu!!,
            spotifyRepo = spotifyRepo,
            onDismiss = { selectedTrackForMenu = null },
            onAddToQueue = {
                onAddToQueue(selectedTrackForMenu!!)
                selectedTrackForMenu = null
            },
            onGoToQueue = {
                onGoToQueue()
                selectedTrackForMenu = null
            },
            onGoToAlbum = { id, name, images ->
                onAlbumClick(id, name, images)
                selectedTrackForMenu = null
            },
            onGoToArtist = { id ->
                onArtistClick(id)
                selectedTrackForMenu = null
            },
            onRemoveFromPlaylist = null
        )
    }
}

/**
 * How a list is searched, when it is searched in the core — point J.
 *
 * Supplying one of these replaces the old per-tab `contains` predicate: the list is folded once when
 * it changes, and each keystroke asks the core for ids in ranked order. [fields] are in importance
 * order, `fields[0]` being what the thing is called.
 */
data class LibrarySearch<T>(
    /** Which index to keep it under — one of the constants on [com.sahur.app.util.LocalSearch]. */
    val name: String,
    val id: (T) -> String?,
    val fields: (T) -> List<String>
)

@Composable
fun <T> LibraryContentList(
    isLoading: Boolean,
    errorMessage: String?,
    items: List<T>?,
    onRetry: () -> Unit,
    itemContent: @Composable (Int, T) -> Unit,
    emptyMessage: String,
    filterPredicate: ((T, String) -> Boolean)? = null,
    search: LibrarySearch<T>? = null,
    searchQuery: String = ""
) {
    // Folding happens when the list changes, not when the query does. That split is the whole point
    // of the index: the expensive half is paid once per load rather than once per keystroke.
    remember(items, search?.name) {
        if (items != null && search != null) {
            com.sahur.app.util.LocalSearch.index(search.name, items, search.id, search.fields)
        }
        items
    }
    val filteredItems = remember(items, searchQuery, search?.name) {
        when {
            items == null -> null
            searchQuery.isBlank() -> items
            search != null ->
                com.sahur.app.util.LocalSearch.filter(search.name, items, searchQuery, search.id)
            filterPredicate != null -> items.filter { filterPredicate(it, searchQuery) }
            else -> items
        }
    }

    val isLandscape = com.sahur.app.ui.isLandscape()
    val bottomPadding = if (isLandscape) 16.dp else 100.dp
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Pull-to-refresh forces a real reload (onRetry runs the network sync) for cached sections,
        // so a section left with stale or empty cache after a network error can be retried without
        // clearing the image cache and reopening the app. The indicator is driven by isLoading (the
        // repo's sync flag). The empty state is still a scrollable LazyColumn, so it can be pulled to
        // refresh even with no results.
        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRetry,
            modifier = Modifier.fillMaxSize()
        ) {
            if (isLoading && items == null) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Accent
                )
            } else if (errorMessage != null && items == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorMessage, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Text(stringResource(Res.string.general_retry), color = LightText)
                    }
                }
            } else if (filteredItems != null) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding)
                ) {
                    
                    if (filteredItems.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                                Text(text = emptyMessage, color = SecondaryText)
                            }
                        }
                    } else {
                        itemsIndexed(filteredItems) { index, item ->
                            itemContent(index, item)
                        }
                    }
                }
            }
        }
}
}

fun formatAddedAt(addedAt: String?): String {
    if (addedAt.isNullOrEmpty()) return ""
    try {
        if (addedAt.length >= 7) {
            val year = addedAt.substring(0, 4)
            val monthNum = addedAt.substring(5, 7)
            val monthName = when (monthNum) {
                "01" -> "Jan"
                "02" -> "Feb"
                "03" -> "Mar"
                "04" -> "Apr"
                "05" -> "May"
                "06" -> "Jun"
                "07" -> "Jul"
                "08" -> "Aug"
                "09" -> "Sep"
                "10" -> "Oct"
                "11" -> "Nov"
                "12" -> "Dec"
                else -> ""
            }
            return if (monthName.isNotEmpty()) "$monthName $year" else year
        }
    } catch (_: Exception) {
        // ignore
    }
    return ""
}

/**
 * Local playlist row with a 2x2 grid of covers (deduplicated by album) and a delete button.
 */
@Composable
private fun LocalPlaylistRow(
    playlist: LocalPlaylist,
    resolvedTracks: List<FullTrack>,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LocalPlaylistCoverGrid(tracks = resolvedTracks)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = LightText,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = pluralStringResource(Res.plurals.track_count, playlist.trackIds.size, playlist.trackIds.size),
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
                maxLines = 1
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Glyphs.Delete,
                contentDescription = stringResource(Res.string.local_playlist_delete),
                tint = SecondaryText
            )
        }
    }
}

/** 2x2 grid (up to 4 covers) deduplicated by album to avoid identical artwork. */
@Composable
private fun LocalPlaylistCoverGrid(tracks: List<FullTrack>) {
    val covers = remember(tracks) {
        tracks.asSequence()
            .mapNotNull { t ->
                val imgUrl = t.album?.images?.firstOrNull()?.url?.takeIf { it.isNotBlank() }
                    ?: t.externalUri.takeIf { it.isNotBlank() }
                val key = t.album?.name?.takeIf { it.isNotBlank() } ?: imgUrl ?: t.id
                if (imgUrl != null) key to imgUrl else null
            }
            .distinctBy { it.first }
            .take(4)
            .map { it.second }
            .toList()
    }
    Surface(
        modifier = Modifier.size(56.dp).clip(AppShape(4.dp)),
        color = DarkSurfaceVariant
    ) {
        when (covers.size) {
            0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("♪", color = LightText, fontSize = 22.sp)
            }
            1 -> AsyncImage(
                model = covers[0],
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            else -> Column(Modifier.fillMaxSize()) {
                val rows = covers.chunked(2)
                rows.forEach { rowItems ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        rowItems.forEach { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}



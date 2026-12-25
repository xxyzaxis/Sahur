
package com.sahur.app.ui.components

import com.sahur.app.ui.resources.ignore_artist
import com.sahur.app.ui.resources.ignore_song
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.formatFixedUs
import com.sahur.app.ui.toast
import com.sahur.app.bridge.TrackRef
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import com.sahur.app.ui.design.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.sahur.app.ui.design.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.sahur.app.ui.design.ModalBottomSheet
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Surface
import com.sahur.app.ui.design.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.design.AsyncImage
import com.sahur.app.ui.resources.*
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SimplePlaylist
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.YtmAccountSession
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.bridge.largest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsMenuBottomSheet(
    track: FullTrack,
    spotifyRepo: SpotifyRepository,
    onDismiss: () -> Unit,
    onAddToQueue: () -> Unit,
    onGoToQueue: () -> Unit,
    onGoToAlbum: (String, String, List<SpotifyImage>) -> Unit,
    onGoToArtist: (String) -> Unit,
    onGoToRadio: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val platform = com.sahur.app.ui.LocalAppPlatform.current
    var showPlaylistSelector by remember { mutableStateOf(false) }
    var showLyricsOffsetDialog by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    // Local playlist selector + creation dialog.
    var showLocalPlaylistSelector by remember { mutableStateOf(false) }
    var IsMixedOpen by remember { mutableStateOf(false) }
    if (IsMixedOpen) MixedPlaylistDialog(track, spotifyRepo) { IsMixedOpen = false; onDismiss() }
    var showCreateLocalPlaylistDialog by remember { mutableStateOf(false) }
    var newLocalPlaylistName by remember { mutableStateOf("") }
    var playlists by remember { mutableStateOf<List<SimplePlaylist>>(emptyList()) }
    var isLoadingPlaylists by remember { mutableStateOf(false) }
    /** Playlist currently being written to, or null. Drives the row spinner and locks the list. */
    var addingToPlaylistId by remember { mutableStateOf<String?>(null) }

    val prefs = platform.prefs("sahur_settings")
    val downloadUriStr = prefs.getString("download_directory")
    
    val services = com.sahur.app.ui.LocalAppServices.current
    val requestNotificationPermission = com.sahur.app.ui.rememberNotificationPermissionRequest()

    if (showCredits) {
        TrackCreditsDialog(
            trackId = TrackRef.parse(track.id)?.spotifyId.orEmpty(),
            spotifyRepo = spotifyRepo,
            onArtistClick = { id -> showCredits = false; onGoToArtist(id); onDismiss() },
            onDismiss = { showCredits = false }
        )
    }

    // Per-track lyrics sync offset (±), persisted in LyricsOffsetStore.
    if (showLyricsOffsetDialog) {
        val tid = track.id ?: ""
        var offsetMs by remember(tid) { mutableLongStateOf(com.sahur.app.bridge.LyricsOffsetStore.get(platform.filesDir, tid)) }
        fun apply(newMs: Long) {
            offsetMs = newMs.coerceIn(-10_000L, 10_000L)
            com.sahur.app.bridge.LyricsOffsetStore.set(platform.filesDir, tid, offsetMs)
        }
        AlertDialog(
            onDismissRequest = { showLyricsOffsetDialog = false },
            containerColor = DarkSurface,
            title = { Text(stringResource(Res.string.lyrics_offset_title), color = LightText) },
            text = {
                Column {
                    Text(stringResource(Res.string.lyrics_offset_hint), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(onClick = { apply(offsetMs - 500) }) { Text("-0.5s", color = LightText) }
                        TextButton(onClick = { apply(offsetMs - 100) }) { Text("-0.1s", color = LightText) }
                        Text(
                            "${formatFixedUs((offsetMs / 1000f).toDouble(), 1, signed = true)} s",
                            color = Accent, style = com.sahur.app.ui.design.Type.Heading,
                            modifier = Modifier.padding(horizontal = 8.dp)
)
                        TextButton(onClick = { apply(offsetMs + 100) }) { Text("+0.1s", color = LightText) }
                        TextButton(onClick = { apply(offsetMs + 500) }) { Text("+0.5s", color = LightText) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLyricsOffsetDialog = false }) {
                    Text(stringResource(Res.string.lyrics_offset_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { apply(0L) }) {
                    Text(stringResource(Res.string.lyrics_offset_reset), color = SecondaryText)
                }
            }
        )
    }

    // Playlists kept on the device: a "local:" track goes to the local ones, a "ytm:" track to
    // YouTube Music's own (the local ones resolve against scanned files and would drop it).
    val localPlaylistAddedMsg = stringResource(Res.string.local_playlist_added)
    val localPlaylistAlreadyMsg = stringResource(Res.string.local_playlist_already_added)
    val localPlaylistFailedMsg = stringResource(Res.string.playlist_add_failed, track.name)
    val ytmTrack = remember(track.id) { com.sahur.app.bridge.ytmTrackOf(track) }
    val ytmRepo = remember(ytmTrack != null) {
        if (ytmTrack != null) com.sahur.app.bridge.YtMusicRepository(platform.filesDir) else null
    }
    val devicePlaylists: List<DevicePlaylist> = if (ytmRepo != null && ytmTrack != null) {
        ytmRepo.playlists.map { pl ->
            DevicePlaylist(pl.localId, pl.name, pl.items.size, pl.items.any { it.videoId == ytmTrack.videoId })
        } + YtmAccountSession.library.playlists.map { DevicePlaylist(it.playlistId, it.title, size = null, hasTrack = false) }
    } else {
        spotifyRepo.localPlaylists.map { pl ->
            DevicePlaylist(pl.id, pl.name, pl.trackIds.size, track.id != null && track.id in pl.trackIds)
        }
    }
    fun addToDevicePlaylist(id: String): Boolean =
        if (ytmRepo != null && ytmTrack != null) ytmRepo.addToPlaylist(id, ytmTrack)
        else track.id?.let { spotifyRepo.addToLocalPlaylist(id, it) } ?: false
    fun createDevicePlaylist(name: String): String =
        if (ytmRepo != null) ytmRepo.createPlaylist(name).localId
        else spotifyRepo.createLocalPlaylist(name).id
    fun toastAdded(added: Boolean, already: Boolean) = platform.toast(
        when {
            already -> localPlaylistAlreadyMsg
            added -> localPlaylistAddedMsg
            else -> localPlaylistFailedMsg
        }
    )
    if (showLocalPlaylistSelector) {
        AlertDialog(
            onDismissRequest = { showLocalPlaylistSelector = false },
            title = { Text(stringResource(Res.string.local_playlist_selector_title)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showLocalPlaylistSelector = false
                                showCreateLocalPlaylistDialog = true
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Glyphs.Add, contentDescription = null, tint = Accent)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(Res.string.local_playlist_create), color = LightText)
                    }
                    HorizontalDivider(color = DarkSurfaceVariant)
                    if (devicePlaylists.isEmpty()) {
                        Text(
                            stringResource(Res.string.playlist_not_found),
                            color = SecondaryText,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        devicePlaylists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (pl.size == null && ytmTrack != null) {
                                            YtmAccountSession.addLater(pl.id, ytmTrack) { toastAdded(it, already = false) }
                                        } else {
                                            val added = !pl.hasTrack && addToDevicePlaylist(pl.id)
                                            toastAdded(added, pl.hasTrack)
                                        }
                                        showLocalPlaylistSelector = false
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pl.name, color = LightText, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                Text(pl.size?.toString() ?: stringResource(Res.string.ytm_account), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLocalPlaylistSelector = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }
    if (showCreateLocalPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreateLocalPlaylistDialog = false; newLocalPlaylistName = "" },
            title = { Text(stringResource(Res.string.local_playlist_create)) },
            text = {
                OutlinedTextField(
                    value = newLocalPlaylistName,
                    onValueChange = { newLocalPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(Res.string.local_playlist_name_hint)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newLocalPlaylistName.isNotBlank()) {
                        val id = createDevicePlaylist(newLocalPlaylistName.trim())
                        toastAdded(addToDevicePlaylist(id), already = false)
                    }
                    showCreateLocalPlaylistDialog = false
                    newLocalPlaylistName = ""
                    onDismiss()
                }) { Text(stringResource(Res.string.local_playlist_create_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateLocalPlaylistDialog = false; newLocalPlaylistName = "" }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }

    if (showPlaylistSelector) {
        // Nested Playlist Selection Bottom Sheet
        ModalBottomSheet(
            onDismissRequest = { showPlaylistSelector = false },
            containerColor = DarkSurface,
            contentColor = LightText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(Res.string.track_menu_add_playlist),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                if (isLoadingPlaylists) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Accent)
                    }
                } else if (playlists.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(Res.string.playlist_none_owned),
                            color = SecondaryText,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxHeight(0.6f)) {
                        items(playlists) { playlist ->
                            val addedMessage = stringResource(Res.string.added_to_playlist, playlist.name)
                            val busy = addingToPlaylistId != null
                            val thisOne = addingToPlaylistId == playlist.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // Locked while a request is in flight. Without this the row still
                                    // looked idle for as long as the call took, so it read as "the
                                    // button does nothing" and invited a second tap — which is a
                                    // second write, on an endpoint that answers 429 when pushed.
                                    .clickable(enabled = !busy) {
                                        val trackId = track.id ?: return@clickable
                                        addingToPlaylistId = playlist.id
                                        coroutineScope.launch {
                                            val res = spotifyRepo.addTracksToPlaylist(playlist.id, listOf(trackId))
                                            addingToPlaylistId = null
                                            if (res.success) {
                                                platform.toast(addedMessage)
                                                showPlaylistSelector = false
                                                onDismiss()
                                            } else {
                                                // Stay open on failure: closing the sheet threw the
                                                // error away along with any chance of retrying.
                                                platform.toast(addFailureMessage(res.error), long = true)
                                            }
                                        }
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val imgUrl = playlist.images.minByOrNull { it.width ?: 999 }?.url
                                Surface(
                                    modifier = Modifier.size(40.dp).clip(AppShape(4.dp)),
                                    color = DarkSurfaceVariant
                                ) {
                                    if (!imgUrl.isNullOrEmpty()) {
                                        AsyncImage(
                                            model = imgUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = playlist.name,
                                    color = if (busy && !thisOne) SecondaryText else LightText,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (thisOne) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Accent
                                    )
                                }
                            }
                            HorizontalDivider(color = DarkSurfaceVariant)
                        }
                    }
                }
            }
        }
    } else {
        // Main Track Options Sheet, open all the way: half-open, its lower items were reached by
        // dragging the sheet up, and since Compose Multiplatform 1.13 an iOS sheet dragged that way
        // ignored every tap after it (CI for 5.8: "Download track" tapped four times, nothing).
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = DarkSurface,
            contentColor = LightText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp)
            ) {
                // Header: Track Artwork, Title, Artist
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val trackImageUrl = track.album?.images?.minByOrNull { it.width ?: 999 }?.url
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(AppShape(6.dp)),
                        color = DarkSurfaceVariant
                    ) {
                        if (!trackImageUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = trackImageUrl,
                                contentDescription = track.name,
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.name,
                            style = com.sahur.app.ui.design.Type.Strong,
                            color = LightText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artists.joinToString(", ") { it.name },
                            style = com.sahur.app.ui.design.Type.Meta,
                            color = SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                com.sahur.app.ui.design.MenuGap()

                // Menu items
                val queueAddedMsg = stringResource(Res.string.added_to_queue)
                MenuOptionItem(
                    icon = Glyphs.PlaylistAdd,
                    label = stringResource(Res.string.track_menu_add_queue),
                    onClick = {
                        onAddToQueue()
                        platform.toast(queueAddedMsg)
                    }
                )

                val isLocalTrack = TrackRef.isLocal(track.id)
                val isYtmTrack = TrackRef.isYtm(track.id)

                // Local favorite (only for "local:" tracks).
                if (isLocalTrack) {
                    val tid = track.id ?: ""
                    var isFav by remember { mutableStateOf(spotifyRepo.isLocalFavorite(tid)) }
                    MenuOptionItem(
                        icon = if (isFav) Glyphs.Favorite else Glyphs.FavoriteBorder,
                        label = stringResource(if (isFav) Res.string.track_menu_unfavorite else Res.string.track_menu_favorite),
                        iconColor = if (isFav) Accent else LightText,
                        onClick = {
                            spotifyRepo.toggleLocalFavorite(tid)
                            isFav = !isFav
                        }
                    )
                }

                MenuOptionItem(
                    icon = Glyphs.Add,
                    label = stringResource(Res.string.track_menu_add_playlist),
                    onClick = {
                        if (isLocalTrack || isYtmTrack) {
                            showLocalPlaylistSelector = true
                        } else {
                            showPlaylistSelector = true
                            isLoadingPlaylists = true
                            coroutineScope.launch {
                                try {
                                    // Saved playlists include everything you follow, and Spotify
                                    // refuses a write to a playlist that is not yours — after a long
                                    // wait and with an error that says nothing useful. Offering only
                                    // the ones you own turns an unexplained failure into a choice
                                    // that was never there. (Playlists someone else owns and shares
                                    // with you as a collaborator are excluded too: the flag that
                                    // would identify them is not in the list payload, and fetching
                                    // it per playlist is exactly the request storm that earns a 429.)
                                    val me = runCatching { spotifyRepo.getMe().id }.getOrNull()
                                    playlists = spotifyRepo.getSavedPlaylists(limit = 50).items
                                        .filter { me == null || it.owner?.id == me }
                                } catch (e: Exception) {
                                    // Say what actually went wrong. Swallowing it left the sheet
                                    // sitting empty on a rate limit or an expired session, which
                                    // reads as "the button does nothing".
                                    platform.toast(Res.string.playlists_load_failed, e.message ?: "", long = true)
                                } finally {
                                    isLoadingPlaylists = false
                                }
                            }
                        }
                    }
                )

                MenuOptionItem(
                    icon = Glyphs.QueueMusic,
                    label = stringResource(Res.string.mixed_title),
                    onClick = { IsMixedOpen = true }
                )

                if (onRemoveFromPlaylist != null) {
                    MenuOptionItem(
                        icon = Glyphs.RemoveCircleOutline,
                        label = stringResource(Res.string.track_menu_remove_playlist),
                        iconColor = com.sahur.app.ui.theme.Danger,
                        labelColor = com.sahur.app.ui.theme.Danger,
                        onClick = onRemoveFromPlaylist
                    )
                }

                com.sahur.app.ui.design.MenuGap()

                if (onGoToRadio != null && !isLocalTrack && !isYtmTrack) {
                    MenuOptionItem(
                        icon = Glyphs.Radio,
                        label = stringResource(Res.string.track_menu_go_radio),
                        onClick = {
                            onGoToRadio()
                            onDismiss()
                        }
                    )
                }

                val album = track.album
                if (album != null && !isYtmTrack) {
                    MenuOptionItem(
                        icon = Glyphs.Album,
                        label = stringResource(Res.string.track_menu_go_album),
                        onClick = {
                            onGoToAlbum(album.id, album.name, album.images)
                        }
                    )
                }

                if (track.artists.isNotEmpty() && !isYtmTrack) {
                    MenuOptionItem(
                        icon = Glyphs.Person,
                        label = stringResource(Res.string.track_options_view_artist),
                        onClick = {
                            onGoToArtist(track.artists.first().id)
                        }
                    )
                }

                if (!com.sahur.app.ui.IsWideWindow()) MenuOptionItem(
                    icon = Glyphs.PlaylistPlay,
                    label = stringResource(Res.string.track_menu_go_queue),
                    onClick = onGoToQueue
                )

                if (!isLocalTrack) com.sahur.app.ui.design.MenuGap()

                // YouTube Music tracks are downloadable too: their "ytm:" id already carries the video
                // id, so the yt-dlp chain resolves them without going through the Spotify resolver.
                if (!isLocalTrack && downloadUriStr != null) {
                    val downloadingStr = stringResource(Res.string.track_menu_getting_url)
                    
                    MenuOptionItem(
                        icon = Glyphs.Download,
                        label = stringResource(Res.string.track_menu_download),
                        enabled = services.can(com.sahur.app.ui.AppServices.Feature.DOWNLOADS),
                        onClick = {
                            requestNotificationPermission()
                            
                            val trackId = track.id ?: return@MenuOptionItem
                            val trackName = track.name
                            val trackArtist = track.artists.joinToString(", ") { it.name }
                            
                            services.enqueueDownload(
                                trackId = trackId,
                                trackName = trackName,
                                trackArtist = trackArtist,
                                downloadUriStr = downloadUriStr,
                                track = track
                            )
                            
                            platform.toast(downloadingStr)
                            onDismiss()
                        }
                    )
                }

                if (!isLocalTrack) {
                    if (isYtmTrack) {
                        // Share YTM link
                        MenuOptionItem(
                            icon = Glyphs.Share,
                            label = stringResource(Res.string.track_menu_share),
                            onClick = {
                                val videoId = TrackRef.youtubeVideoIdOf(track.id) ?: ""
                                com.sahur.app.util.ShareUtils.shareYtmLink(platform, "https://music.youtube.com/watch?v=$videoId")
                                onDismiss()
                            }
                        )
                        // Share as Sahur Link (only if toggle is on)
                        val prefs = platform.prefs("sahur_settings")
                        if (prefs.getBoolean("share_as_sahur_link", false)) {
                            MenuOptionItem(
                                icon = Glyphs.Share,
                                label = stringResource(Res.string.track_menu_share_sahur),
                                onClick = {
                                    val videoId = TrackRef.youtubeVideoIdOf(track.id) ?: ""
                                    com.sahur.app.util.ShareUtils.shareSahurUrl(
                                        platform,
                                        url = "https://music.youtube.com/watch?v=$videoId",
                                        title = track.name,
                                        subtitle = track.artists.joinToString(", ") { it.name },
                                        imageUrl = track.album?.images?.largest()?.url
                                    )
                                    onDismiss()
                                }
                            )
                        }
                    } else {
                    MenuOptionItem(
                        icon = Glyphs.Share,
                        label = stringResource(Res.string.track_menu_share),
                        onClick = {
                            val id = track.id
                            if (id.isNullOrBlank()) {
                                platform.toast(Res.string.share_no_link)
                                onDismiss()
                                return@MenuOptionItem
                            }
                            // Robust share: adds FLAG_ACTIVITY_NEW_TASK and catches any exception.
                            com.sahur.app.util.ShareUtils.shareSpotifyLink(platform, "track", id)
                            onDismiss()
                        }
                    )

                    // Extra "Share as Sahur" button shown only when the toggle is on.
                    val prefs = platform.prefs("sahur_settings")
                    if (prefs.getBoolean("share_as_sahur_link", false)) {
                        MenuOptionItem(
                            icon = Glyphs.Share,
                            label = stringResource(Res.string.track_menu_share_sahur),
                            onClick = {
                                val id = track.id
                                if (id.isNullOrBlank()) {
                                    platform.toast(Res.string.share_no_link)
                                    onDismiss()
                                    return@MenuOptionItem
                                }
                                com.sahur.app.util.ShareUtils.shareSahurLink(
                                    platform, "track", id,
                                    title = track.name,
                                    subtitle = track.artists.joinToString(", ") { it.name },
                                    imageUrl = track.album?.images?.largest()?.url
                                )
                                onDismiss()
                            }
                        )
                    }
                    }
                }

                com.sahur.app.ui.design.MenuGap()

                // Credits (4.6): Spotify's own, public — no account needed.
                val creditsTrackId = TrackRef.parse(track.id)?.spotifyId
                if (creditsTrackId != null) {
                    MenuOptionItem(
                        icon = Glyphs.Info,
                        label = stringResource(Res.string.track_menu_credits),
                        onClick = { showCredits = true }
                    )
                }

				if (!isLocalTrack) com.sahur.app.ui.design.MenuGap()
				val Copied = remember { com.sahur.app.ui.shell.ShellState.Copied }
				com.sahur.app.ui.design.CopyRows(
					com.sahur.app.ui.design.CopySpot(Copied?.Text ?: (track.artists.joinToString(", ") { it.name } + " - " + track.name), Copied?.Image ?: track.effectiveCoverUrl(), Copied?.Whole), onDismiss,
				)
				com.sahur.app.ui.design.MenuGap()

                // Manual lyrics sync adjustment (for slightly out-of-sync songs).
                MenuOptionItem(
                    icon = Glyphs.Schedule,
                    label = stringResource(Res.string.track_menu_lyrics_offset),
                    onClick = { showLyricsOffsetDialog = true }
                )

                if (isLocalTrack) {
                    val tid = track.id ?: ""
                    // Tempo (5.x): measured on demand, then remembered (BpmAnalyzer).
                    var bpm by remember(tid) { mutableStateOf(services.bpmCached(tid)) }
                    var analysing by remember(tid) { mutableStateOf(false) }
                    var showBpmFix by remember(tid) { mutableStateOf(false) }
                    // "120.5" whatever the language. Both places check bpm for null first, but a
                    // delegated var is not smart cast.
                    fun bpmText(): String = bpm?.let { formatFixedUs(it.toDouble(), 1) }.orEmpty()
                    if (showBpmFix && bpm != null) {
                        com.sahur.app.ui.design.AlertDialog(
                            onDismissRequest = { showBpmFix = false },
                            title = { Text(stringResource(Res.string.track_menu_bpm, bpmText())) },
                            text = { Text(stringResource(Res.string.track_menu_bpm_fix)) },
                            confirmButton = {
                                com.sahur.app.ui.design.TextButton(onClick = {
                                    bpm = services.bpmScale(tid, 2f); showBpmFix = false
                                }) { Text("×2") }
                            },
                            dismissButton = {
                                com.sahur.app.ui.design.TextButton(onClick = {
                                    bpm = services.bpmScale(tid, 0.5f); showBpmFix = false
                                }) { Text("÷2") }
                            }
                        )
                    }
                    val noBeat = stringResource(Res.string.track_menu_bpm_none)
                    // Measured by the platform (AppServices.bpmAnalyze); where it cannot, the item
                    // says so instead of answering "no beat" for every song.
                    val canBpm = services.can(com.sahur.app.ui.AppServices.Feature.BPM)
                    MenuOptionItem(
                        icon = Glyphs.GraphicEq,
                        label = when {
                            analysing -> stringResource(Res.string.track_menu_bpm_analysing)
                            bpm != null -> stringResource(Res.string.track_menu_bpm, bpmText())
                            else -> stringResource(Res.string.track_menu_bpm_analyse)
                        },
                        enabled = canBpm,
                        onClick = {
                            if (bpm != null) { showBpmFix = true; return@MenuOptionItem }
                            if (analysing) return@MenuOptionItem
                            analysing = true
                            coroutineScope.launch {
                                bpm = services.bpmAnalyze(tid, track.durationMs.toLong())
                                analysing = false
                                if (bpm == null) platform.toast(noBeat)
                            }
                        }
                    )
                }

                com.sahur.app.ui.design.MenuGap()

                // Blocklist (`23` §2): never from the radio, stepped over in the queue.
                if (!track.id.isNullOrBlank()) {
                    val blocked by com.sahur.app.player.Blocklist.lists.collectAsState()
                    androidx.compose.runtime.LaunchedEffect(Unit) { com.sahur.app.player.Blocklist.current(platform.prefs()) }
					IgnoreRow(stringResource(Res.string.ignore_song), blocked.tracks.find { it.id == track.id }, { com.sahur.app.player.Blocklist.toggleTrack(platform.prefs(), track) }) { com.sahur.app.player.Blocklist.Ignore(platform.prefs(), track, it) }
					track.artists.filter { it.id.isNotBlank() }.forEach { Artist ->
						IgnoreRow(stringResource(Res.string.ignore_artist, Artist.name), blocked.artists.find { it.id == Artist.id }, { com.sahur.app.player.Blocklist.toggleArtist(platform.prefs(), Artist.id, Artist.name) }) { com.sahur.app.player.Blocklist.IgnoreArtist(platform.prefs(), Artist.id, Artist.name, it) }
					}
				}

                if (!com.sahur.app.ui.IsWideWindow()) Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MenuOptionItem(
    icon: ImageVector,
    label: String,
    iconColor: Color = LightText,
    labelColor: Color = LightText,
    /** False where this platform cannot do it: shown dimmed, saying so, and not clickable. */
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    com.sahur.app.ui.design.SheetRow(
        icon, label, if (enabled) null else stringResource(Res.string.feature_not_on_platform), if (iconColor == LightText) SecondaryText else iconColor, labelColor, enabled, onClick,
    )
}

/**
 * Turns a failed write into something a toast can actually convey.
 *
 * The engine reports `API error 429:{"error":{"status":429,…}}` — a status code welded to a JSON
 * body. A short toast cut that off at the status, which is the one part that means nothing to
 * anyone reading it, so the whole message was "429". Each case that a person can act on gets its
 * own sentence; anything unrecognised keeps the raw text, trimmed to what will fit.
 *
 * "What will fit" is the limit, not the information. A GraphQL refusal arrives as a JSON envelope
 * whose useful part — which variable is missing, which member of the union came back — sits past
 * anything a toast can hold, so the untrimmed text goes to the log (Settings → Logs) every time.
 */
private suspend fun addFailureMessage(error: String?): String {
    val raw = error.orEmpty()
    com.sahur.app.platform.Log.e("TrackOptionsMenu", "add to playlist failed: $raw")
    return when {
        // A GraphQL error names the problem inside the envelope. Show the message field rather than
        // the wrapper, which is all a toast has room for otherwise.
        raw.contains("\"message\"") -> {
            val msg = Regex("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
                .find(raw)?.groupValues?.get(1)?.take(140)
            com.sahur.app.ui.appString(Res.string.playlist_add_failed, msg ?: raw.take(140))
        }
        // The mutation names its own refusal in the payload. Show it verbatim rather than folding it
        // into "not writable": the useful cases (not yours, gone, already there) differ only there.
        raw.contains("addToPlaylist") -> com.sahur.app.ui.appString(Res.string.playlist_add_failed, raw.take(140))
        raw.contains("429") -> com.sahur.app.ui.appString(Res.string.error_rate_limited)
        raw.contains("403") -> com.sahur.app.ui.appString(Res.string.error_playlist_not_writable)
        raw.contains("401") || raw.contains("expired", ignoreCase = true) ->
            com.sahur.app.ui.appString(Res.string.error_session_expired)
        else -> com.sahur.app.ui.appString(Res.string.playlist_add_failed, raw.take(140).ifBlank { "?" })
    }
}

/** A playlist kept on the device, local or YouTube Music's, as the add-to dialog lists it. */
private data class DevicePlaylist(val id: String, val name: String, val size: Int?, val hasTrack: Boolean)
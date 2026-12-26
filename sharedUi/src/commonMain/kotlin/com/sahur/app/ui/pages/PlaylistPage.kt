package com.sahur.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.FullPlaylist
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.PlaylistRef
import com.sahur.app.bridge.SimplePlaylist
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.bridge.rememberListened
import com.sahur.app.player.PlaybackContext
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.components.EntityOptionsMenuBottomSheet
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Field
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.Line
import com.sahur.app.ui.design.MenuButton
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.SectionHeader
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.rememberSaveTextFile
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.screens.formatAddedAt
import com.sahur.app.ui.shell.NameDialog
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.toast
import com.sahur.app.ui.windowWidthDp
import com.sahur.app.util.foldForSort
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
private fun Mosaic(Url: String?, Songs: List<FullTrack>, Side: Dp, modifier: Modifier = Modifier) {

	val Covers = Songs.mapNotNull { it.effectiveCoverUrl() }.distinct()
	if (Url != null || Covers.size < 4) return Art(Url ?: Covers.firstOrNull(), modifier.size(Side), Fallback = Glyphs.QueueMusic)

	Column(modifier.size(Side), Arrangement.spacedBy(2.dp)) {
		Covers.take(4).chunked(2).forEach { Pair ->
			Row(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) { Pair.forEach { Art(it, Modifier.weight(1f).fillMaxSize()) } }
		}
	}

}

@Composable
fun PlaylistPage(Actions: PageActions, Id: String, Name: String, Images: List<SpotifyImage>) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Scope = rememberCoroutineScope()
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page

	val IsLocal = PlaylistRef.isLocal(Id)
	val Local = if (IsLocal) Repo.localPlaylists.firstOrNull { it.id == Id } else null
	val Songs: List<FullTrack> = if (IsLocal) remember(Local, Repo.localTracks.size) { Repo.localPlaylistTracks(Id) } else Repo.playlistTracksLive(Id)

	var Details by remember(Id) { mutableStateOf<FullPlaylist?>(null) }
	var Me by remember { mutableStateOf<String?>(null) }
	var Problem by remember(Id) { mutableStateOf<String?>(null) }
	var Attempt by remember(Id) { mutableStateOf(0) }
	var Query by remember(Id) { mutableStateOf("") }
	var Order by remember(Id) { mutableStateOf("own") }
	var Suggested by remember(Id) { mutableStateOf<List<FullTrack>>(emptyList()) }
	val Offered = remember(Id) { mutableSetOf<String>() }

	var IsMenuOpen by remember { mutableStateOf(false) }
	var IsRenaming by remember { mutableStateOf(false) }
	var IsEditing by remember { mutableStateOf(false) }
	var IsDeleting by remember { mutableStateOf(false) }
	val Export = rememberSaveTextFile("audio/x-mpegurl") { Result -> if (Result != null) Platform.toast(if (Result.isSuccess) Res.string.m3u_exported else Res.string.m3u_export_failed) }

	LaunchedEffect(Id, Attempt) {

		if (IsLocal) return@LaunchedEffect
		Problem = null
		Repo.loadFullPlaylist(Id, force = Attempt > 0)
		launch { Me = runCatching { Repo.getMe().id }.getOrNull() }

		val StartedAt = Repo.pages.generation()
		Repo.pages.read("playlist", Id, FullPlaylist.serializer())?.let { Details = it }
		runCatching { Repo.getPlaylist(Id) }.onSuccess {
			Details = it
			Repo.pages.write("playlist", Id, FullPlaylist.serializer(), it, StartedAt)
		}.onFailure { Problem = it.message }

	}

	val IsLoading = !IsLocal && Repo.isPlaylistLoading(Id)
	val IsMine = !IsLocal && Me != null && Details?.owner?.id == Me

	fun Suggest() {
		Scope.launch {

			val Next = runCatching { Repo.extendPlaylist(Id, (Songs.mapNotNull { it.id } + Offered).distinct(), 8) }.getOrDefault(emptyList())
			if (Next.isEmpty()) return@launch
			Next.mapNotNullTo(Offered) { it.id }
			Suggested = Next

		}
	}
	LaunchedEffect(Id, IsLoading) { if (!IsLocal && !IsLoading && Songs.isNotEmpty() && Suggested.isEmpty()) Suggest() }

	val Title = Local?.name ?: Details?.name?.takeIf { it.isNotBlank() } ?: Name
	val Cover = (Images.ifEmpty { Details?.images.orEmpty() }).maxByOrNull { it.width ?: 0 }?.url
	val Context = PlaybackContext("playlist:$Id", Title, "", Cover.orEmpty())
	val IsActive = Host.player.queueContext?.id == Context.id && Now.Id != null
	val Heard = rememberListened(contextId = "playlist:$Id", trackIds = Songs.mapIndexed { Index, Song -> Song.id?.takeIf { it.isNotBlank() } ?: "#$Index" }, refreshKey = Now.Id)

	val Snapshot = Songs.toList()
	val Shown = remember(Snapshot, Query, Order) {

		val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
		val Kept = Snapshot.withIndex().filter { (_, Song) ->
			Words.isEmpty() || (Song.name + " " + Song.artists.joinToString(" ") { it.name } + " " + Song.album?.name.orEmpty()).foldForSort().let { Text -> Words.all { it in Text } }
		}
		when (Order) {
			"added" -> Kept.sortedByDescending { it.value.addedAt.orEmpty() }
			"name" -> Kept.sortedBy { it.value.name.foldForSort() }
			"creator" -> Kept.sortedBy { it.value.artists.firstOrNull()?.name.orEmpty().foldForSort() }
			"length" -> Kept.sortedBy { it.value.durationMs }
			else -> Kept
		}

	}
	val Queue = remember(Shown) { Shown.map { it.value } }
	LaunchedEffect(Queue.firstOrNull()?.id) { Queue.firstOrNull()?.let { ShellState.Player?.Prepare(it) } }

	if (IsMenuOpen) EntityOptionsMenuBottomSheet(
		entityType = "playlist", entityId = Id, entityName = Title, primaryArtistId = null, tracks = Snapshot, onDismiss = { IsMenuOpen = false }, onGoToArtist = Actions::OpenArtist,
		coverUrl = Cover, loadAllTracks = if (IsLocal) null else ({ Repo.getAllPlaylistTracks(Id) }),
	)
	if (IsRenaming) NameDialog(stringResource(Res.string.local_playlist_rename), Title, { IsRenaming = false }) { Repo.renameLocalPlaylist(Id, it) }
	if (IsDeleting) AlertDialog(
		onDismissRequest = { IsDeleting = false }, containerColor = DarkSurface, shape = Corner.Menu,
		title = { Text(stringResource(Res.string.local_playlist_delete), color = LightText, style = Type.Title) },
		text = { Text(stringResource(Res.string.local_playlist_delete_msg), color = SecondaryText, style = Type.Body) },
		confirmButton = {
			ActionButton(stringResource(Res.string.local_playlist_delete_confirm), IsPrimary = true) {

				IsDeleting = false
				Host.back()
				Repo.deleteLocalPlaylist(Id)
				Platform.toast(Res.string.local_playlist_deleted)

			}
		},
		dismissButton = { ActionButton(stringResource(Res.string.cancel)) { IsDeleting = false } },
	)
	if (IsEditing) {

		var NewName by remember { mutableStateOf(Details?.name.orEmpty()) }
		var NewAbout by remember { mutableStateOf(Details?.description.orEmpty()) }
		AlertDialog(
			onDismissRequest = { IsEditing = false }, containerColor = DarkSurface, shape = Corner.Menu,
			title = { Text(stringResource(Res.string.playlist_edit_title), color = LightText, style = Type.Title) },
			text = {
				Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

					Field(NewName, stringResource(Res.string.common_name), Modifier.fillMaxWidth(), Symbol = null) { NewName = it }
					Field(NewAbout, stringResource(Res.string.common_description), Modifier.fillMaxWidth(), Symbol = null) { NewAbout = it }

				}
			},
			confirmButton = {
				ActionButton(stringResource(Res.string.ytm_save), IsPrimary = true, IsEnabled = NewName.isNotBlank()) {

					IsEditing = false
					Scope.launch { if (Repo.updatePlaylist(Id, NewName, NewAbout).success) Details = Details?.copy(name = NewName, description = NewAbout) }

				}
			},
			dismissButton = { ActionButton(stringResource(Res.string.cancel)) { IsEditing = false } },
		)

	}

	fun Remove(Song: FullTrack): (() -> Unit)? {

		val SongId = Song.id ?: return null
		if (IsLocal) return { Repo.removeFromLocalPlaylist(Id, SongId) }
		if (!IsMine) return null
		return { Scope.launch { if (Repo.removeTracksFromPlaylist(Id, listOf(SongId)).success) Repo.loadFullPlaylist(Id, force = true) } }

	}

	LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {

		item(key = "back") {
			BackRow(Host.back, Modifier.padding(horizontal = Edge - 8.dp)) {

				if (IsLocal) {

					IconAction(Glyphs.Edit, stringResource(Res.string.local_playlist_rename), Glyph = 17.dp) { IsRenaming = true }
					IconAction(Glyphs.FileUpload, stringResource(Res.string.m3u_export), Glyph = 17.dp) { Repo.exportM3u(Id)?.let { Text -> Export("$Title.m3u8") { Text } } }
					IconAction(Glyphs.Delete, stringResource(Res.string.local_playlist_delete), Glyph = 17.dp) { IsDeleting = true }

				}
				if (IsMine) IconAction(Glyphs.Edit, stringResource(Res.string.playlist_edit_title), Glyph = 17.dp) { IsEditing = true }
				if (!IsLocal) IconAction(Glyphs.Refresh, stringResource(Res.string.page_refresh), Glyph = 17.dp) { Attempt++ }

			}
		}

		item(key = "header") {
			Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 4.dp), Arrangement.spacedBy(if (IsWide) 24.dp else 16.dp), Alignment.CenterVertically) {

				Mosaic(Cover, Snapshot, if (IsWide) 156.dp else 104.dp)
				Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {

					Text(Title, color = LightText, style = if (IsWide) Type.Hero else Type.Display, maxLines = 2, overflow = TextOverflow.Ellipsis)
					Details?.description?.takeIf { it.isNotBlank() }?.let { Text(it, color = SecondaryText, style = Type.Body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 640.dp)) }
					Text(
						listOfNotNull(if (IsLocal) stringResource(Res.string.library_mixed) else Details?.owner?.name, SongCount(maxOf(Details?.totalTracks ?: 0, Songs.size)), if (Songs.isNotEmpty()) TotalTime(Snapshot) else null).joinToString("  ·  "),
						color = FaintText, style = Type.Meta,
					)

				}

			}
		}

		item(key = "tools") {
			Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 16.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {

				PlayButton(IsActive && Now.IsPlaying, stringResource(Res.string.shell_play), 44.dp) { if (IsActive) Host.player.togglePlayPause() else if (Queue.isNotEmpty()) Actions.Play(Queue, 0, Context) }
				IconAction(Glyphs.Shuffle, stringResource(Res.string.shell_shuffle), Side = 40.dp, IsEnabled = Songs.isNotEmpty()) { Actions.Shuffle(Snapshot, Context) }
				Details?.takeIf { !IsMine }?.let { Loaded ->

					val IsSaved = Repo.isPlaylistFollowed(Id)
					IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 40.dp, IsActive = IsSaved) {
						Scope.launch { Repo.toggleFollowPlaylist(SimplePlaylist(Loaded.id, Loaded.name, Loaded.description, Loaded.images, Loaded.externalUri, Loaded.owner, Loaded.tracks)) }
					}

				}
				IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 40.dp) { IsMenuOpen = true }
				Box(Modifier.weight(1f))
				if (IsWide) Field(Query, stringResource(Res.string.page_find), Modifier.width(220.dp), Tall = 36.dp) { Query = it }
				MenuButton(Glyphs.Sort, stringResource(Res.string.page_order), listOf("own" to Res.string.order_own, "added" to Res.string.merged_order_added, "name" to Res.string.merged_order_title, "creator" to Res.string.merged_order_artist, "length" to Res.string.merged_order_length).map { (Key, Label) ->
					MenuEntry(stringResource(Label), null, Order == Key) { Order = Key }
				}, IsActive = Order != "own")

			}
		}
		if (!IsWide) item(key = "find") { Field(Query, stringResource(Res.string.page_find), Modifier.fillMaxWidth().padding(horizontal = Edge).padding(bottom = 8.dp)) { Query = it } }

		if (IsWide && Songs.isNotEmpty()) item(key = "columns") {
			Column(Modifier.padding(horizontal = Edge)) {

				Row(Modifier.fillMaxWidth().height(28.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					Text("#", color = FaintText, style = Type.Micro, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(24.dp))
					Text(stringResource(Res.string.merged_order_title), color = FaintText, style = Type.Micro, modifier = Modifier.weight(1f))

				}
				Line(Modifier.padding(bottom = 6.dp))

			}
		}

		if (Songs.isEmpty() && IsLoading) items(8) { Row(Modifier.padding(horizontal = Edge).height(54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Skeleton(Modifier.size(40.dp)); Skeleton(Modifier.size(260.dp, 14.dp)) } }
		if (Songs.isEmpty() && !IsLoading) item(key = "empty") {
			if (Problem != null) EmptyNote(stringResource(Res.string.page_problem), stringResource(Res.string.search_problem_detail), Symbol = Glyphs.Cloud) { ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh) { Attempt++ } }
			else EmptyNote(stringResource(Res.string.playlist_empty), stringResource(Res.string.playlist_empty_detail), Symbol = Glyphs.QueueMusic) { ActionButton(stringResource(Res.string.library_tab_all), IsPrimary = true) { Actions.OpenLibrary(LibraryTab.ALL) } }
		}

		itemsIndexed(Shown, key = { _, Item -> "${Item.index}|${Item.value.id}" }) { Position, (Index, Song) ->
			TrackRow(
				Song, Index + 1, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), Note = Song.addedAt?.takeIf { !IsLocal }?.let { formatAddedAt(it) }, IsHeard = Heard.getOrNull(Index) == true,
				OnArtist = Actions::OpenArtist, OnAlbum = { Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song, Remove(Song)) },
			) { Actions.Play(Queue, Position, Context) }
		}

		if (Suggested.isNotEmpty() && Query.isBlank()) {

			item(key = "suggested") {
				Row(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 32.dp)) {
					SectionHeader(stringResource(Res.string.page_suggested)) { IconAction(Glyphs.Refresh, stringResource(Res.string.page_refresh), Glyph = 17.dp, OnClick = ::Suggest) }
				}
			}
			itemsIndexed(Suggested, key = { _, Song -> "s" + Song.id }) { Index, Song ->
				TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), OnArtist = Actions::OpenArtist, OnMenu = { ShellState.OpenMenu(Song) }) { Actions.Play(Suggested, Index, null) }
			}

		}

	}

}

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.FullAlbum
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SimpleAlbum
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.player.PlaybackContext
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.components.EntityOptionsMenuBottomSheet
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Field
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.Line
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Shelf
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.toast
import com.sahur.app.ui.windowWidthDp
import com.sahur.app.util.foldForSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun BackRow(OnBack: () -> Unit, modifier: Modifier = Modifier, Actions: @Composable () -> Unit = {}) {

	Row(modifier.fillMaxWidth().height(48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

		IconAction(Glyphs.ArrowBack, stringResource(Res.string.settings_back), Tint = LightText, OnClick = OnBack)
		Box(Modifier.weight(1f))
		Actions()

	}

}

@Composable
fun SongCount(Count: Int): String = pluralStringResource(Res.plurals.track_count, Count, Count)

@Composable
fun TotalTime(Songs: List<FullTrack>): String {

	val Minutes = (Songs.sumOf { it.durationMs.toLong() } / 60_000).toInt()
	return if (Minutes >= 60) stringResource(Res.string.length_hours, Minutes / 60, Minutes % 60) else stringResource(Res.string.length_minutes, Minutes)

}

@Composable
fun AlbumPage(Actions: PageActions, Id: String, Name: String, Images: List<SpotifyImage>) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Scope = rememberCoroutineScope()
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page

	var Album by remember(Id) { mutableStateOf<FullAlbum?>(null) }
	var Songs by remember(Id) { mutableStateOf(SpotifyRepository.albumTracksCache[Id] ?: emptyList()) }
	var Related by remember(Id) { mutableStateOf<List<SimpleAlbum>>(emptyList()) }
	var IsLoading by remember(Id) { mutableStateOf(Songs.isEmpty()) }
	var Problem by remember(Id) { mutableStateOf<String?>(null) }
	var Attempt by remember(Id) { mutableStateOf(0) }
	var IsMenuOpen by remember { mutableStateOf(false) }
	var IsFinding by remember(Id) { mutableStateOf(false) }
	var Query by remember(Id) { mutableStateOf("") }

	val IsLocal = Id.startsWith("local_album:")

	LaunchedEffect(Id, Attempt) {

		Problem = null
		if (IsLocal) {

			Songs = Repo.localTracks.filter { it.album?.id == Id }
			val First = Songs.firstOrNull()
			Album = FullAlbum(Id, Name, "", First?.album?.releaseDate, null, First?.album?.images.orEmpty(), First?.artists.orEmpty(), "album", Songs.size)
			val Artist = First?.artists?.firstOrNull()?.name
			Related = Repo.localTracks.filter { Song -> Song.artists.any { it.name == Artist } && Song.album?.id != Id }.distinctBy { it.album?.id }.mapNotNull { Song -> Song.album?.copy(artists = Song.artists) }
			IsLoading = false
			return@LaunchedEffect

		}

		val StartedAt = Repo.pages.generation()
		val TrackList = ListSerializer(FullTrack.serializer())
		if (Album == null) Album = Repo.pages.read("album", Id, FullAlbum.serializer())
		if (Songs.isEmpty()) Songs = Repo.pages.read("album_tracks", Id, TrackList).orEmpty()
		if (Songs.isNotEmpty()) IsLoading = false

		try {

			coroutineScope {

				val Details = if (Album == null) async { Repo.getAlbum(Id) } else null
				if (Songs.isEmpty()) {
					Songs = Repo.AlbumStart(Id).await()
					IsLoading = false
				}
				Details?.await()?.let {
					Album = it
					Repo.pages.write("album", Id, FullAlbum.serializer(), it, StartedAt)
				}

			}
			if (Songs.size < (Album?.totalTracks ?: 0)) Repo.getAllAlbumTracks(Id).let { if (it.size > Songs.size) Songs = it }
			SpotifyRepository.albumTracksCache[Id] = Songs
			Repo.pages.write("album_tracks", Id, TrackList, Songs, StartedAt)

		} catch (Error: CancellationException) {
			throw Error
		} catch (Error: Exception) {
			Problem = Error.message ?: "?"
		}
		IsLoading = false

		val Artist = Album?.artists?.firstOrNull()?.id.orEmpty()
		if (Artist.isNotBlank()) Related = runCatching { Repo.getArtistAlbums(Artist, 20).items.filter { it.id != Id } }.getOrDefault(emptyList())

	}

	LaunchedEffect(Songs.firstOrNull()?.id) { Songs.firstOrNull()?.let { ShellState.Player?.Prepare(it) } }

	val Cover = (Images.ifEmpty { Album?.images.orEmpty() }).maxByOrNull { it.width ?: 0 }?.url
	val Title = Name.ifBlank { Album?.name.orEmpty() }
	val Context = PlaybackContext("album:$Id", Title, Album?.artists?.joinToString(", ") { it.name }.orEmpty(), Cover.orEmpty())
	val Artist = Album?.artists?.firstOrNull()
	val Shown = Songs.withIndex().filter { (_, Song) -> Query.isBlank() || Query.foldForSort() in Song.name.foldForSort() }
	val IsActive = Songs.any { it.id == Now.Id }

	if (IsMenuOpen) EntityOptionsMenuBottomSheet(
		entityType = "album", entityId = Id, entityName = Title, primaryArtistId = Artist?.id, tracks = Songs, onDismiss = { IsMenuOpen = false },
		onGoToArtist = Actions::OpenArtist, coverUrl = Cover, loadAllTracks = if (IsLocal) null else ({ Repo.getAllAlbumTracks(Id) }),
	)

	LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {

		item(key = "back") { BackRow(Host.back, Modifier.padding(horizontal = Edge - 8.dp)) }

		item(key = "header") {

			val Kind = stringResource(
				when (Album?.albumType?.lowercase()) {
					"single" -> Res.string.album_type_single
					"ep" -> Res.string.album_type_ep
					"compilation" -> Res.string.album_type_compilation
					else -> Res.string.album_type_album
				}
			)

			@Composable
			fun Facts() = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {

				Text(listOfNotNull(Kind, Album?.releaseDate?.take(4)).joinToString("  ·  "), color = SecondaryText, style = Type.Meta)
				Text(Title, color = LightText, style = if (IsWide) Type.Hero else Type.Display, maxLines = 3, overflow = TextOverflow.Ellipsis)
				Text(Album?.artists?.joinToString(", ") { it.name }.orEmpty(), color = LightText, style = Type.Heading, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.Fade { Artist?.let { Actions.OpenArtist(it.id) } })
				if (Songs.isNotEmpty()) Text(SongCount(Album?.totalTracks ?: Songs.size) + "  ·  " + TotalTime(Songs), color = FaintText, style = Type.Meta)

				Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {

					PlayButton(IsActive && Now.IsPlaying, stringResource(Res.string.shell_play)) { if (IsActive) Host.player.togglePlayPause() else if (Songs.isNotEmpty()) Actions.Play(Songs, 0, Context) }
					IconAction(Glyphs.Shuffle, stringResource(Res.string.shell_shuffle), Side = 44.dp, IsEnabled = Songs.isNotEmpty()) { Actions.Shuffle(Songs, Context) }
					Album?.takeIf { !IsLocal }?.let { Loaded ->

						val IsSaved = Repo.isAlbumSaved(Id)
						IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 44.dp, IsActive = IsSaved) { Scope.launch { Repo.toggleSaveAlbum(Loaded) } }

					}
					IconAction(Glyphs.PlaylistAdd, stringResource(Res.string.page_queue_all), Side = 44.dp, IsEnabled = Songs.isNotEmpty()) {

						Host.player.enqueueAll(Songs)
						Platform.toast(Res.string.added_to_queue)

					}
					if (Songs.size > 8) IconAction(Glyphs.Search, stringResource(Res.string.page_find), Side = 44.dp, IsActive = IsFinding) {

						IsFinding = !IsFinding
						Query = ""

					}
					IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 44.dp) { IsMenuOpen = true }

				}

			}

			if (IsWide) Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp), Arrangement.spacedBy(32.dp), Alignment.Bottom) {

				Art(Cover, Modifier.size(if (windowWidthDp() >= 1200) 264.dp else 208.dp), Fallback = Glyphs.Album)
				Facts()

			} else Column(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(20.dp)) {

				Art(Cover, Modifier.size(232.dp).align(Alignment.CenterHorizontally), Fallback = Glyphs.Album)
				Facts()

			}

		}

		if (IsFinding) item(key = "find") { Field(Query, stringResource(Res.string.page_find), Modifier.padding(horizontal = Edge, vertical = 8.dp).width(320.dp), Tall = 36.dp) { Query = it } }
		item(key = "gap") { Box(Modifier.height(20.dp)) }

		if (IsLoading) items(8) { Row(Modifier.padding(horizontal = Edge).height(48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Skeleton(Modifier.size(16.dp, 14.dp)); Skeleton(Modifier.size(260.dp, 14.dp)) } }
		if (Problem != null && Songs.isEmpty()) item { EmptyNote(stringResource(Res.string.page_problem), stringResource(Res.string.search_problem_detail), Symbol = Glyphs.Cloud) { ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh) { Attempt++ } } }

		val IsMixed = Songs.map { Song -> Song.artists.map { it.name } }.distinct().size > 1
		items(Shown, key = { (Index, Song) -> "$Index" + Song.id }) { (Index, Song) ->
			TrackRow(Song, Index + 1, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), HasCover = false, HasAlbum = false, HasArtist = IsMixed, OnArtist = Actions::OpenArtist, OnMenu = { ShellState.OpenMenu(Song) }) { Actions.Play(Songs, Index, Context) }
		}

		if (!IsLoading && Songs.isNotEmpty()) item(key = "colophon") {
			Column(Modifier.padding(horizontal = Edge, vertical = 20.dp), Arrangement.spacedBy(2.dp)) {

				Album?.releaseDate?.takeIf { it.isNotBlank() }?.let { Text(it, color = FaintText, style = Type.Meta) }
				Album?.recordLabel?.takeIf { it.isNotBlank() }?.let { Text(it, color = FaintText, style = Type.Meta) }

			}
		}
		if (Related.isNotEmpty()) item(key = "related") {
			Shelf(stringResource(Res.string.page_more_by, Artist?.name.orEmpty()), Modifier.padding(top = 16.dp), OnAll = { Artist?.let { Actions.OpenArtist(it.id) } }) {
				items(Related, key = { it.id }) { Item -> ArtTile(Item.name, Item.releaseDate?.take(4).orEmpty(), Item.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width((Appearance.CardSize * .9f).dp), OnPlay = { Actions.PlayAlbum(Item.id, Item.name, Item.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Item.id, OnPeek = { Actions.Peek("album", Item.id) }) { Actions.OpenAlbum(Item.id, Item.name, Item.images) } }
			}
		}

	}

}

package com.sahur.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.MergedLibrary
import com.sahur.app.bridge.NormalizedSearchResults
import com.sahur.app.bridge.TrackRef
import com.sahur.app.bridge.YtmSearchResults
import com.sahur.app.bridge.YtmTrack
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.navigateDeepLink
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Field
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.MusicSource
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.SectionHeader
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Shelf
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.SourceBadge
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.searchCategories
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.toast
import com.sahur.app.util.LinkTarget
import com.sahur.app.util.RecentSearches
import com.sahur.app.util.foldForSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private class FoundSong(val Song: FullTrack, val Source: MusicSource, val AlbumId: String?)

private class FoundTile(
	val Id: String,
	val Title: String,
	val Detail: String,
	val Url: String?,
	val Source: MusicSource,
	val OnPlay: () -> Unit,
	val OnPeek: (() -> Unit)?,
	val OnOpen: () -> Unit,
) {

	val Key: String get() = "${Source.name}:$Id"

}

private fun Alternate(First: List<FoundTile>, Second: List<FoundTile>): List<FoundTile> =
	(0 until maxOf(First.size, Second.size)).flatMap { listOfNotNull(First.getOrNull(it), Second.getOrNull(it)) }.distinctBy { it.Key }

@Composable
private fun SourceTile(Tile: FoundTile, modifier: Modifier = Modifier, IsRound: Boolean = false, OnKeep: () -> Unit) {
	ArtTile(
		Tile.Title, Tile.Detail, Tile.Url, modifier, IsRound = IsRound, OnPlay = Tile.OnPlay, PlayId = Tile.Id, OnPeek = Tile.OnPeek,
		Extras = { SourceBadge(Tile.Source, Modifier.align(if (IsRound) Alignment.BottomCenter else Alignment.TopStart).padding(6.dp)) },
	) {

		OnKeep()
		Tile.OnOpen()

	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchPage(Actions: PageActions) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Store = Platform.prefs()
	val HasYouTube = remember { Store.getBoolean("enable_ytm_music", true) }
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page
	val Focus = remember { FocusRequester() }

	var Query by rememberSaveable { mutableStateOf("") }
	var Kind by rememberSaveable { mutableStateOf("all") }
	var Found by remember { mutableStateOf<NormalizedSearchResults?>(null) }
	var Music by remember { mutableStateOf<YtmSearchResults?>(null) }
	var Videos by remember { mutableStateOf<List<YtmTrack>>(emptyList()) }
	var Source by rememberSaveable { mutableStateOf<MusicSource?>(null) }
	var IsLoading by remember { mutableStateOf(false) }
	var IsMusicLoading by remember { mutableStateOf(false) }
	var Problem by remember { mutableStateOf<String?>(null) }
	var Attempt by remember { mutableStateOf(0) }
	var Recent by remember { mutableStateOf(RecentSearches.list(Store)) }

	fun Keep() {

		if (Query.isNotBlank()) Recent = RecentSearches.add(Store, Query)

	}

	fun OpenArtistOf(Song: FullTrack, Id: String) {
		if (TrackRef.isYtm(Song.id)) Host.navigate(Screen.YtmArtistDetail(Id, Song.artists.firstOrNull { it.id == Id }?.name.orEmpty())) else Actions.OpenArtist(Id)
	}

	LaunchedEffect(ShellState.PendingQuery) {

		val Pending = ShellState.PendingQuery ?: return@LaunchedEffect
		ShellState.PendingQuery = null
		Query = Pending

	}
	LaunchedEffect(Unit) { if (IsWide) Focus.requestFocus() }
	LaunchedEffect(Query, Attempt) {

		Problem = null
		if (Query.isBlank()) {
			Found = null
			IsLoading = false
			return@LaunchedEffect
		}

		IsLoading = true
		delay(180)
		try {
			Found = Repo.searchAll(Query.trim(), 30)
		} catch (Error: CancellationException) {
			throw Error
		} catch (Error: Exception) {
			Found = null
			Problem = Error.message ?: Error.toString()
		}
		IsLoading = false

	}

	LaunchedEffect(Query, Attempt) {

		if (Query.isBlank() || !HasYouTube) {
			Music = null
			Videos = emptyList()
			IsMusicLoading = false
		} else {
			IsMusicLoading = true
			delay(400)
			coroutineScope {

				val Clips = async { Host.ytmRepo.SearchVideos(Query.trim()) }
				Music = Host.ytmRepo.search(Query.trim())
				Videos = Clips.await()

			}
			IsMusicLoading = false
		}

	}

	val Mine = remember(Query, Repo.localTracks.size, Repo.likedTracks.size) {

		val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
		if (Words.isEmpty()) emptyList() else (Repo.localTracks + Repo.likedTracks).asSequence()
			.filter { Song -> (Song.name + " " + Song.artists.joinToString(" ") { it.name } + " " + Song.album?.name.orEmpty()).foldForSort().let { Text -> Words.all { it in Text } } }
			.distinctBy { it.name + it.artists.firstOrNull()?.name }.take(8).toList()

	}
	val Results = Found
	val Only = if (HasYouTube) Source else null
	fun Shows(Of: MusicSource) = Only == null || Only == Of

	val Songs = remember(Found, Music, Videos, Only, Kind) {

		val FromMusic = Music?.tracks.orEmpty()
		val MusicIds = FromMusic.mapTo(HashSet()) { it.videoId }
		val Lists = listOf(
			Found?.tracks.orEmpty().map { FoundSong(it, MusicSource.Spotify, it.album?.id) } to 6,
			FromMusic.map { FoundSong(it.toFullTrack(), MusicSource.YouTubeMusic, it.albumId) } to 4,
			Videos.filter { it.videoId !in MusicIds }.map { Video ->

				val Song = Video.toFullTrack()
				FoundSong(Song.copy(album = Song.album?.copy(name = MusicSource.YouTube.Label)), MusicSource.YouTube, null)

			} to 4,
		)
		Lists.flatMap { (List, Limit) -> List.filter { Shows(it.Source) }.let { if (Kind == "all" && Only == null) it.take(Limit) else it } }

	}
	val Albums = remember(Found, Music, Only) {
		Alternate(Found?.albums.orEmpty().map { Album ->

			val Cover = Album.images.maxByOrNull { it.width ?: 0 }?.url
			FoundTile(
				Album.id, Album.name, listOfNotNull(Album.releaseDate?.take(4), Album.artists.joinToString(", ") { it.name }).joinToString("  ·  "), Cover, MusicSource.Spotify,
				{ Actions.PlayAlbum(Album.id, Album.name, Cover) }, { Actions.Peek("album", Album.id) },
			) { Actions.OpenAlbum(Album.id, Album.name, Album.images) }

		}, Music?.albums.orEmpty().map { Album ->
			FoundTile(Album.browseId, Album.title, Album.year?.toString().orEmpty(), Album.thumbnailUrl, MusicSource.YouTubeMusic, { Actions.PlayYtmAlbum(Album.browseId) }, null) { Host.navigate(Screen.YtmAlbumDetail(Album.browseId, Album.title)) }
		}).filter { Shows(it.Source) }
	}
	val Artists = remember(Found, Music, Only) {
		Alternate(Found?.artists.orEmpty().map { Artist ->

			val Cover = Artist.images.maxByOrNull { it.width ?: 0 }?.url
			FoundTile(Artist.id, Artist.name, "", Cover, MusicSource.Spotify, { Actions.PlayArtist(Artist.id, Artist.name, Cover) }, null) { Actions.OpenArtist(Artist.id) }

		}, Music?.artists.orEmpty().map { Artist ->
			FoundTile(Artist.id, Artist.name, "", null, MusicSource.YouTubeMusic, { Actions.PlayYtmArtist(Artist.id) }, null) { Host.navigate(Screen.YtmArtistDetail(Artist.id, Artist.name)) }
		}).filter { Shows(it.Source) }
	}
	val Playlists = remember(Found, Music, Only) {
		Alternate(Found?.playlists.orEmpty().map { Playlist ->

			val Cover = Playlist.images.maxByOrNull { it.width ?: 0 }?.url
			FoundTile(Playlist.id, Playlist.name, Playlist.owner?.name.orEmpty(), Cover, MusicSource.Spotify, { Actions.PlayPlaylist(Playlist.id, Playlist.name, Cover) }, { Actions.Peek("playlist", Playlist.id) }) {
				Host.navigate(Screen.PlaylistDetail(Playlist.id, Playlist.name, Playlist.images))
			}

		}, Music?.playlists.orEmpty().map { Playlist ->
			FoundTile(Playlist.playlistId, Playlist.title, Playlist.author.orEmpty(), Playlist.thumbnailUrl, MusicSource.YouTubeMusic, { Actions.PlayYtmPlaylist(Playlist.playlistId) }, null) { Host.navigate(Screen.YtmPlaylistDetail(Playlist.playlistId, Playlist.title)) }
		}).filter { Shows(it.Source) }
	}
	val IsBusy = when (Only) {
		null -> IsLoading || IsMusicLoading
		MusicSource.Spotify -> IsLoading
		else -> IsMusicLoading
	}

	Column(Modifier.fillMaxSize()) {

		Column(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = if (IsWide) 18.dp else 12.dp), Arrangement.spacedBy(12.dp)) {

			Field(Query, stringResource(Res.string.search_hint), Modifier.fillMaxWidth().widthIn(max = 720.dp), Focus = Focus, Tall = 46.dp, OnSubmit = ::Keep, Trailing = {
				IconAction(Glyphs.AddLink, stringResource(Res.string.search_paste), Glyph = 18.dp) {
					when (val Link = Platform.readClipboard()?.let { LinkTarget.parse(it) }) {
						null -> Platform.toast(Res.string.paste_no_spotify_link)
						is LinkTarget.SpotifyTrack -> Host.navigate(Screen.TrackDetail(Link.id))
						is LinkTarget.SpotifyAlbum -> Host.navigate(Screen.AlbumDetail(Link.id, "", emptyList()))
						is LinkTarget.SpotifyArtist -> Host.navigate(Screen.ArtistDetail(Link.id))
						is LinkTarget.SpotifyPlaylist -> Host.navigate(Screen.PlaylistDetail(Link.id, "", emptyList()))
						is LinkTarget.YtmAlbum -> Host.navigate(Screen.YtmAlbumDetail(Link.id, ""))
						is LinkTarget.YtmArtist -> Host.navigate(Screen.YtmArtistDetail(Link.id, ""))
						is LinkTarget.YtmPlaylist -> Host.navigate(Screen.YtmPlaylistDetail(Link.id, ""))
						else -> Platform.toast(Res.string.paste_no_spotify_link)
					}
				}
			}) { Query = it }

			if (Query.isNotBlank()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

				Segments(
					listOf(
						"all" to stringResource(Res.string.search_filter_all), "songs" to stringResource(Res.string.search_filter_tracks), "albums" to stringResource(Res.string.search_filter_albums),
						"artists" to stringResource(Res.string.search_filter_artists), "playlists" to stringResource(Res.string.search_filter_playlists),
					).let { if (IsWide) it else it.take(4) },
					Kind,
				) { Kind = it }

			}
			if (Query.isNotBlank() && HasYouTube) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
				Segments(listOf<Pair<MusicSource?, String>>(null to stringResource(Res.string.search_filter_all)) + MusicSource.entries.map { it to it.Label }, Source) { Source = it }
			}

		}

		if (Query.isBlank()) {
			LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {

				if (Recent.isNotEmpty()) item(key = "recent") {
					Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {

						SectionHeader(stringResource(Res.string.search_recent)) {
							Text(stringResource(Res.string.search_recent_clear), color = SecondaryText, style = Type.Strong, modifier = Modifier.Press { Recent = RecentSearches.clear(Store) }.padding(horizontal = 10.dp, vertical = 6.dp))
						}
						FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), maxItemsInEachRow = if (IsWide) 3 else 1) {
							Recent.forEach { Entry ->
								Row(Modifier.weight(1f).height(40.dp).Press { Query = Entry }.padding(start = 10.dp, end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

									Icon(Glyphs.History, null, tint = FaintText, modifier = Modifier.size(IconSize.Small))
									Text(Entry, color = LightText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
									IconAction(Glyphs.Close, stringResource(Res.string.shell_remove), Side = 28.dp, Glyph = 14.dp) { Recent = RecentSearches.remove(Store, Entry) }

								}
							}
							if (IsWide) repeat((3 - Recent.size % 3) % 3) { Box(Modifier.weight(1f)) }
						}

					}
				}

				item(key = "browse") {
					Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

						SectionHeader(stringResource(Res.string.search_browse))
						FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (IsWide) 4 else 2) {
							searchCategories.forEach { Category ->

								val Name = stringResource(Category.label)
								Row(
									Modifier.weight(1f).height(if (IsWide) 56.dp else 84.dp).Press(com.sahur.app.ui.design.Corner.Art, Rest = if (IsWide) com.sahur.app.ui.theme.DarkSurfaceHigh else androidx.compose.ui.graphics.lerp(Category.color, androidx.compose.ui.graphics.Color.Black, .28f)) {

										Kind = "playlists"
										Query = Category.query

									}.padding(horizontal = 14.dp, vertical = if (IsWide) 0.dp else 12.dp),
									Arrangement.spacedBy(12.dp), if (IsWide) Alignment.CenterVertically else Alignment.Top,
								) {

									if (IsWide) Box(Modifier.size(3.dp, 22.dp).background(Category.color))
									Text(Name, color = if (IsWide) LightText else androidx.compose.ui.graphics.Color.White, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)

								}

							}
						}

					}
				}

			}
			return@Column
		}

		if (Kind == "albums" || Kind == "artists" || Kind == "playlists") {

			LazyVerticalGrid(GridCells.Adaptive(if (IsWide) 160.dp else 140.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {

				val Tiles = when (Kind) {
					"albums" -> Albums
					"artists" -> Artists
					else -> Playlists
				}
				if (Tiles.isEmpty() && IsBusy) items(12) { Skeleton(Modifier.size(160.dp)) } else items(Tiles, key = { it.Key }) { Tile -> SourceTile(Tile, IsRound = Kind == "artists", OnKeep = ::Keep) }

			}
			return@Column

		}

		val Best = Results?.artists?.firstOrNull { Shows(MusicSource.Spotify) && it.name.foldForSort() == Query.foldForSort() }
		val IsEmpty = Songs.isEmpty() && Albums.isEmpty() && Artists.isEmpty() && Playlists.isEmpty()

		LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {

			if (Mine.isNotEmpty()) {

				item(key = "mine") { SectionHeader(stringResource(Res.string.search_yours), Modifier.padding(horizontal = Edge)) }
				itemsIndexed(Mine, key = { _, Song -> "mine" + Song.id }) { Index, Song ->
					TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), Source = MusicSource.OfTrack(Song.id), OnArtist = { OpenArtistOf(Song, it) }, OnAlbum = { Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song) }) { Keep(); Actions.Play(Mine, Index, null) }
				}
				item { Box(Modifier.height(24.dp)) }

			}

			if (Problem != null && IsEmpty && !IsBusy) item {
				EmptyNote(stringResource(Res.string.search_problem), stringResource(Res.string.search_problem_detail), Symbol = Glyphs.Cloud) { ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh) { Attempt++ } }
			}
			if (IsEmpty && IsBusy) items(6) {
				Row(Modifier.fillMaxWidth().padding(horizontal = Edge).height(54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					Skeleton(Modifier.size(40.dp))
					Skeleton(Modifier.size(220.dp, 14.dp))

				}
			}
			if (Problem == null && (Results != null || Music != null) && IsEmpty && !IsBusy && Mine.isEmpty()) item {
				EmptyNote(stringResource(Res.string.search_nothing, Query), stringResource(Res.string.search_nothing_detail), Symbol = Glyphs.Search)
			}

			if (Kind == "all" && Best != null) item(key = "best") {
				Row(Modifier.padding(horizontal = Edge - 8.dp, vertical = 4.dp).fillMaxWidth().Press { Keep(); Actions.OpenArtist(Best.id) }.padding(8.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {

					Art(Best.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.size(96.dp), true, Glyphs.Person)
					Column {

						Text(Best.name, color = LightText, style = Type.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
						Text(stringResource(Res.string.search_subtitle_artist), color = SecondaryText, style = Type.Body)

					}

				}
			}

			if (Songs.isNotEmpty()) {

				item(key = "songs") { SectionHeader(stringResource(Res.string.search_filter_tracks), Modifier.padding(horizontal = Edge).padding(top = 4.dp)) }
				itemsIndexed(Songs, key = { Index, Entry -> "${Entry.Source.name}$Index${Entry.Song.id}" }) { _, Entry ->

					val Song = Entry.Song
					TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), Source = Entry.Source, OnArtist = if (Entry.Source == MusicSource.YouTube) null else ({ OpenArtistOf(Song, it) }), OnAlbum = when {
						Entry.AlbumId.isNullOrBlank() -> null
						Entry.Source == MusicSource.Spotify -> ({ Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } })
						else -> ({ Host.navigate(Screen.YtmAlbumDetail(Entry.AlbumId, "")) })
					}, OnMenu = { ShellState.OpenMenu(Song) }) { Keep(); Actions.Play(listOf(Song), 0, null) }

				}

			}
			if (Kind == "all") {

				if (Artists.isNotEmpty()) item(key = "artists") {
					Shelf(stringResource(Res.string.search_filter_artists), Modifier.padding(top = 28.dp), OnAll = { Kind = "artists" }, Source = Artists) {
						items(Artists, key = { it.Key }) { SourceTile(it, Modifier.width(132.dp), IsRound = true, OnKeep = ::Keep) }
					}
				}
				if (Albums.isNotEmpty()) item(key = "albums") {
					Shelf(stringResource(Res.string.search_filter_albums), Modifier.padding(top = 28.dp), OnAll = { Kind = "albums" }, Source = Albums) {
						items(Albums, key = { it.Key }) { SourceTile(it, Modifier.width(160.dp), OnKeep = ::Keep) }
					}
				}
				if (Playlists.isNotEmpty()) item(key = "playlists") {
					Shelf(stringResource(Res.string.search_filter_playlists), Modifier.padding(top = 28.dp), OnAll = { Kind = "playlists" }, Source = Playlists) {
						items(Playlists, key = { it.Key }) { SourceTile(it, Modifier.width(160.dp), OnKeep = ::Keep) }
					}
				}

			}

		}

	}

}

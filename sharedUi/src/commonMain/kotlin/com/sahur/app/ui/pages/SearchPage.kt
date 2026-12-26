package com.sahur.app.ui.pages

import androidx.compose.foundation.background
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
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.SectionHeader
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Shelf
import com.sahur.app.ui.design.Skeleton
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
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchPage(Actions: PageActions) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Store = Platform.prefs()
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page
	val Focus = remember { FocusRequester() }

	var Query by rememberSaveable { mutableStateOf("") }
	var Kind by rememberSaveable { mutableStateOf("all") }
	var Found by remember { mutableStateOf<NormalizedSearchResults?>(null) }
	var IsLoading by remember { mutableStateOf(false) }
	var Problem by remember { mutableStateOf<String?>(null) }
	var Attempt by remember { mutableStateOf(0) }
	var Recent by remember { mutableStateOf(RecentSearches.list(Store)) }

	fun Keep() {

		if (Query.isNotBlank()) Recent = RecentSearches.add(Store, Query)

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
			Problem = Error.message
		}
		IsLoading = false

	}

	val Mine = remember(Query, Repo.localTracks.size, Repo.likedTracks.size) {

		val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
		if (Words.isEmpty()) emptyList() else (Repo.localTracks + Repo.likedTracks).asSequence()
			.filter { Song -> (Song.name + " " + Song.artists.joinToString(" ") { it.name } + " " + Song.album?.name.orEmpty()).foldForSort().let { Text -> Words.all { it in Text } } }
			.distinctBy { it.name + it.artists.firstOrNull()?.name }.take(8).toList()

	}
	val Results = Found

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
				if (Results == null) items(12) { Skeleton(Modifier.size(160.dp)) } else when (Kind) {
					"albums" -> items(Results.albums, key = { it.id }) { Album ->
						ArtTile(Album.name, listOfNotNull(Album.releaseDate?.take(4), Album.artists.joinToString(", ") { it.name }).joinToString("  ·  "), Album.images.maxByOrNull { it.width ?: 0 }?.url, OnPlay = { Actions.PlayAlbum(Album.id, Album.name, Album.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Album.id, OnPeek = { Actions.Peek("album", Album.id) }) { Keep(); Actions.OpenAlbum(Album.id, Album.name, Album.images) }
					}
					"artists" -> items(Results.artists, key = { it.id }) { Artist ->
						ArtTile(Artist.name, "", Artist.images.maxByOrNull { it.width ?: 0 }?.url, IsRound = true, OnPlay = { Actions.PlayArtist(Artist.id, Artist.name, Artist.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Artist.id) { Keep(); Actions.OpenArtist(Artist.id) }
					}
					else -> items(Results.playlists, key = { it.id }) { Playlist ->
						ArtTile(Playlist.name, Playlist.owner?.name.orEmpty(), Playlist.images.maxByOrNull { it.width ?: 0 }?.url, OnPlay = { Actions.PlayPlaylist(Playlist.id, Playlist.name, Playlist.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Playlist.id, OnPeek = { Actions.Peek("playlist", Playlist.id) }) { Keep(); Host.navigate(Screen.PlaylistDetail(Playlist.id, Playlist.name, Playlist.images)) }
					}
				}
			}
			return@Column

		}

		val Songs = Results?.tracks.orEmpty()
		val Best = Results?.artists?.firstOrNull { it.name.foldForSort() == Query.foldForSort() }

		LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {

			if (Mine.isNotEmpty()) {

				item(key = "mine") { SectionHeader(stringResource(Res.string.search_yours), Modifier.padding(horizontal = Edge)) }
				itemsIndexed(Mine, key = { _, Song -> "mine" + Song.id }) { Index, Song ->
					TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), OnArtist = Actions::OpenArtist, OnAlbum = { Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song) }) { Keep(); Actions.Play(Mine, Index, null) }
				}
				item { Box(Modifier.height(24.dp)) }

			}

			if (Problem != null && Results == null) item {
				EmptyNote(stringResource(Res.string.search_problem), stringResource(Res.string.search_problem_detail), Symbol = Glyphs.Cloud) { ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh) { Attempt++ } }
			}
			if (Results == null && IsLoading) items(6) {
				Row(Modifier.fillMaxWidth().padding(horizontal = Edge).height(54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					Skeleton(Modifier.size(40.dp))
					Skeleton(Modifier.size(220.dp, 14.dp))

				}
			}
			if (Results != null && Songs.isEmpty() && Results.albums.isEmpty() && Results.artists.isEmpty() && Mine.isEmpty()) item {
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
				itemsIndexed(if (Kind == "all") Songs.take(6) else Songs, key = { Index, Song -> "$Index" + Song.id }) { Index, Song ->
					TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, Modifier.padding(horizontal = Edge - 10.dp), OnArtist = Actions::OpenArtist, OnAlbum = { Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song) }) { Keep(); Actions.Play(listOf(Song), 0, null) }
				}

			}
			if (Kind == "all" && Results != null) {

				if (Results.artists.isNotEmpty()) item(key = "artists") {
					Shelf(stringResource(Res.string.search_filter_artists), Modifier.padding(top = 28.dp), OnAll = { Kind = "artists" }, Source = Results) {
						items(Results.artists, key = { it.id }) { Artist -> ArtTile(Artist.name, "", Artist.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(132.dp), IsRound = true, OnPlay = { Actions.PlayArtist(Artist.id, Artist.name, Artist.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Artist.id) { Keep(); Actions.OpenArtist(Artist.id) } }
					}
				}
				if (Results.albums.isNotEmpty()) item(key = "albums") {
					Shelf(stringResource(Res.string.search_filter_albums), Modifier.padding(top = 28.dp), OnAll = { Kind = "albums" }, Source = Results) {
						items(Results.albums, key = { it.id }) { Album -> ArtTile(Album.name, Album.artists.joinToString(", ") { it.name }, Album.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(160.dp), OnPlay = { Actions.PlayAlbum(Album.id, Album.name, Album.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Album.id, OnPeek = { Actions.Peek("album", Album.id) }) { Keep(); Actions.OpenAlbum(Album.id, Album.name, Album.images) } }
					}
				}
				if (Results.playlists.isNotEmpty()) item(key = "playlists") {
					Shelf(stringResource(Res.string.search_filter_playlists), Modifier.padding(top = 28.dp), OnAll = { Kind = "playlists" }, Source = Results) {
						items(Results.playlists, key = { it.id }) { Playlist -> ArtTile(Playlist.name, Playlist.owner?.name.orEmpty(), Playlist.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(160.dp), OnPlay = { Actions.PlayPlaylist(Playlist.id, Playlist.name, Playlist.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Playlist.id, OnPeek = { Actions.Peek("playlist", Playlist.id) }) { Keep(); Host.navigate(Screen.PlaylistDetail(Playlist.id, Playlist.name, Playlist.images)) } }
					}
				}

			}

		}

	}

}

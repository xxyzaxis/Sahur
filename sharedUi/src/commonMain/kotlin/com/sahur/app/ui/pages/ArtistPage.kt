package com.sahur.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.design.AsyncImage
import com.sahur.app.Screen
import com.sahur.app.bridge.ArtistAbout
import com.sahur.app.bridge.FullArtist
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SimpleAlbum
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.components.EntityOptionsMenuBottomSheet
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.SectionHeader
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Shelf
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.formatCount
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.builtins.ListSerializer
import org.jetbrains.compose.resources.stringResource

@Composable
fun ArtistPage(Actions: PageActions, Id: String) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Scope = rememberCoroutineScope()
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page

	var Artist by remember(Id) { mutableStateOf<FullArtist?>(null) }
	var Songs by remember(Id) { mutableStateOf(SpotifyRepository.artistTopTracksCache[Id] ?: emptyList()) }
	var Albums by remember(Id) { mutableStateOf(SpotifyRepository.artistAlbumsCache[Id] ?: emptyList()) }
	var Related by remember(Id) { mutableStateOf<List<FullArtist>>(emptyList()) }
	var About by remember(Id) { mutableStateOf<ArtistAbout?>(null) }
	var Problem by remember(Id) { mutableStateOf<String?>(null) }
	var Attempt by remember(Id) { mutableStateOf(0) }
	var Kind by remember(Id) { mutableStateOf("all") }
	var IsLong by remember(Id) { mutableStateOf(false) }
	var IsAll by remember(Id) { mutableStateOf(false) }
	var IsMenuOpen by remember { mutableStateOf(false) }

	val IsLocal = Id.startsWith("local_artist:")

	LaunchedEffect(Id, Attempt) {

		Problem = null
		if (IsLocal) {

			val Name = Id.removePrefix("local_artist:")
			Songs = Repo.localTracks.filter { Song -> Song.artists.any { it.name == Name } }
			Albums = Songs.distinctBy { it.album?.id }.mapNotNull { it.album }
			Artist = FullArtist(Id, Name, "", listOfNotNull(Albums.firstOrNull()?.images?.firstOrNull()))
			return@LaunchedEffect

		}

		val StartedAt = Repo.pages.generation()
		val TrackList = ListSerializer(FullTrack.serializer())
		val AlbumList = ListSerializer(SimpleAlbum.serializer())
		Artist = Repo.pages.read("artist", Id, FullArtist.serializer())
		if (Songs.isEmpty()) Songs = Repo.pages.read("artist_tracks", Id, TrackList).orEmpty()
		if (Albums.isEmpty()) Albums = Repo.pages.read("artist_albums", Id, AlbumList).orEmpty()

		try {
			supervisorScope {

				val Details = async { Repo.getArtist(Id) }
				val Top = async { Repo.getArtistTopTracks(Id, 10).items }
				val Works = async { Repo.getArtistAlbums(Id, 50).items }
				val Near = async { Repo.getRelatedArtists(Id, 16).items }
				launch { About = runCatching { Repo.getArtistAbout(Id) }.getOrNull() }

				Artist = Details.await().also { Repo.pages.write("artist", Id, FullArtist.serializer(), it, StartedAt) }
				Songs = Top.await().also { Repo.pages.write("artist_tracks", Id, TrackList, it, StartedAt) }
				Albums = Works.await().also { Repo.pages.write("artist_albums", Id, AlbumList, it, StartedAt) }
				SpotifyRepository.artistTopTracksCache[Id] = Songs
				SpotifyRepository.artistAlbumsCache[Id] = Albums
				Related = runCatching { Near.await() }.getOrDefault(emptyList())

			}
		} catch (Error: CancellationException) {
			throw Error
		} catch (Error: Exception) {
			Problem = Error.message ?: "?"
		}

	}

	val Current = Artist
	if (Current == null) {

		if (Problem != null) return EmptyNote(stringResource(Res.string.page_problem), stringResource(Res.string.search_problem_detail), Symbol = Glyphs.Cloud) { ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh) { Attempt++ } }
		Column(Modifier.padding(Edge), Arrangement.spacedBy(16.dp)) {

			Skeleton(Modifier.fillMaxWidth().height(260.dp))
			Skeleton(Modifier.size(260.dp, 24.dp))
			repeat(5) { Skeleton(Modifier.fillMaxWidth().height(40.dp)) }

		}
		return

	}

	if (IsMenuOpen) EntityOptionsMenuBottomSheet(entityType = "artist", entityId = Id, entityName = Current.name, primaryArtistId = null, tracks = Songs, onDismiss = { IsMenuOpen = false }, onGoToArtist = Actions::OpenArtist, coverUrl = Current.images.firstOrNull()?.url)

	val Portrait = Current.images.maxByOrNull { it.width ?: 0 }?.url
	val Latest = Albums.maxByOrNull { it.releaseDate.orEmpty() }
	val IsActive = Songs.any { it.id == Now.Id }
	val Works = Albums.filter { Kind == "all" || (it.albumType?.lowercase() in listOf("single", "ep")) == (Kind == "singles") }

	LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {

		item(key = "banner") {
			Box(Modifier.fillMaxWidth().height(if (IsWide) 340.dp else 320.dp)) {

				if (Portrait != null) {

					AsyncImage(Portrait, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(if (IsWide) .72f else 1f), alignment = BiasAlignment(0f, -.4f), contentScale = ContentScale.Crop)
					Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(if (IsWide) .74f else 1f).background(if (IsWide) Brush.horizontalGradient(listOf(DarkSurface, DarkSurface.copy(alpha = .35f), Color.Transparent)) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))))
					Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(DarkSurface.copy(alpha = .25f), Color.Transparent, DarkSurface.copy(alpha = .4f), DarkSurface))))

				}
				BackRow(Host.back, Modifier.padding(horizontal = Edge - 8.dp))

				Column(Modifier.align(Alignment.BottomStart).padding(horizontal = Edge).padding(bottom = 8.dp).widthIn(max = 640.dp), Arrangement.spacedBy(4.dp)) {

					Text(Current.name, color = LightText, style = Type.Hero.copy(fontSize = Type.Hero.fontSize * if (IsWide) 1.35f else 1f, lineHeight = Type.Hero.lineHeight * if (IsWide) 1.3f else 1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
					Text(
						when {
							IsLocal -> SongCount(Songs.size)
							About?.monthlyListeners != null -> stringResource(Res.string.panel_listeners, formatCount(About!!.monthlyListeners!!))
							else -> stringResource(Res.string.artist_followers, formatCount((Current.followersTotal ?: 0).toLong()))
						},
						color = SecondaryText, style = Type.Body,
					)
					Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

						PlayButton(IsActive && Now.IsPlaying, stringResource(Res.string.shell_play)) { if (IsActive) Host.player.togglePlayPause() else if (Songs.isNotEmpty()) Actions.Play(Songs, 0, null) }
						IconAction(Glyphs.Shuffle, stringResource(Res.string.shell_shuffle), Side = 44.dp, Tint = LightText, IsEnabled = Songs.isNotEmpty()) { Actions.Shuffle(Songs) }
						if (!IsLocal) ActionButton(stringResource(if (Repo.isArtistFollowed(Id)) Res.string.artist_following else Res.string.artist_follow)) { Scope.launch { Repo.toggleFollowArtist(Current) } }
						IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 44.dp, Tint = LightText) { IsMenuOpen = true }

					}

				}

			}
		}

		if (Songs.isNotEmpty()) item(key = "popular") {
			Row(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 24.dp), Arrangement.spacedBy(40.dp)) {

				Column(Modifier.weight(1.7f)) {

					SectionHeader(stringResource(if (IsLocal) Res.string.search_filter_tracks else Res.string.artist_popular)) {
						if (!IsLocal) Text(stringResource(Res.string.artist_all_songs), color = SecondaryText, style = Type.Strong, maxLines = 1, modifier = Modifier.Press { Host.navigate(Screen.ArtistAllSongs(Id, Current.name)) }.padding(horizontal = 10.dp, vertical = 6.dp))
					}
					Songs.take(if (IsAll) 200 else 5).forEachIndexed { Index, Song ->
						TrackRow(Song, Index + 1, Now.Id == Song.id, Now.IsPlaying, HasAlbum = false, HasArtist = false, OnMenu = { ShellState.OpenMenu(Song) }) { Actions.Play(Songs, Index, null) }
					}
					if (Songs.size > 5) Text(stringResource(if (IsAll) Res.string.page_less else Res.string.page_more), color = SecondaryText, style = Type.Strong, modifier = Modifier.padding(top = 4.dp).Press { IsAll = !IsAll }.padding(horizontal = 10.dp, vertical = 8.dp))

				}

				if (Latest != null && windowWidthDp() >= 1000) Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {

					SectionHeader(stringResource(Res.string.artist_latest))
					Row(Modifier.fillMaxWidth().Press { Actions.OpenAlbum(Latest.id, Latest.name, Latest.images) }.padding(8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {

						Art(Latest.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.size(124.dp), Fallback = Glyphs.Album)
						Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {

							Text(Latest.name, color = LightText, style = Type.Heading, maxLines = 3, overflow = TextOverflow.Ellipsis)
							Text(Latest.releaseDate.orEmpty(), color = SecondaryText, style = Type.Meta)

						}

					}

				}

			}
		}

		if (Albums.isNotEmpty()) item(key = "works") {
			Column(Modifier.padding(top = 36.dp), Arrangement.spacedBy(12.dp)) {

				Row(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {

					Text(stringResource(Res.string.artist_discography), color = LightText, style = Type.Title)
					if (!IsLocal) Segments(listOf("all" to stringResource(Res.string.search_filter_all), "albums" to stringResource(Res.string.search_filter_albums), "singles" to stringResource(Res.string.artist_singles)), Kind) { Kind = it }

				}
				androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
					items(Works, key = { it.id }) { Album -> ArtTile(Album.name, Album.releaseDate?.take(4).orEmpty(), Album.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(Appearance.CardSize.dp), OnPlay = { Actions.PlayAlbum(Album.id, Album.name, Album.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Album.id, OnPeek = { Actions.Peek("album", Album.id) }) { Actions.OpenAlbum(Album.id, Album.name, Album.images) } }
				}

			}
		}

		if (Related.isNotEmpty()) item(key = "related") {
			Shelf(stringResource(Res.string.artist_related), Modifier.padding(top = 36.dp)) {
				items(Related, key = { it.id }) { Item -> ArtTile(Item.name, "", Item.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(132.dp), IsRound = true, OnPlay = { Actions.PlayArtist(Item.id, Item.name, Item.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Item.id) { Actions.OpenArtist(Item.id) } }
			}
		}

		About?.biography?.takeIf { it.isNotBlank() }?.let { Biography ->
			item(key = "about") {
				Column(Modifier.padding(horizontal = Edge).padding(top = 36.dp).widthIn(max = 720.dp), Arrangement.spacedBy(8.dp)) {

					Text(stringResource(Res.string.panel_about, Current.name), color = LightText, style = Type.Title)
					Text(Biography, color = SecondaryText, style = Type.Body, maxLines = if (IsLong) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.Fade { IsLong = !IsLong })
					About?.topCities?.takeIf { it.isNotEmpty() }?.let { Cities -> Text(Cities.take(4).joinToString("  ·  ") { it.city }, color = FaintText, style = Type.Meta) }

				}
			}
		}

	}

}

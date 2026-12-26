package com.sahur.app.ui.pages

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.sahur.app.Screen
import com.sahur.app.bridge.BrowseSection
import com.sahur.app.bridge.BrowseSectionItem
import com.sahur.app.bridge.ContinueListening
import com.sahur.app.bridge.CoreRequests
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.ListenAgain
import com.sahur.app.bridge.ListeningSession
import com.sahur.app.bridge.SimpleAlbum
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.bridge.toFullTrack
import com.sahur.app.metrics.ListeningTracker
import com.sahur.app.player.PlaybackContext
import com.sahur.app.player.RecentContexts
import com.sahur.app.resumeListening
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.currentHourOfDay
import com.sahur.app.ui.currentYear
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.MenuButton
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.SectionHeader
import com.sahur.app.ui.design.Shelf
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.screens.MyDevicesDialog
import com.sahur.app.ui.screens.RecapDialog
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.LineColor
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import com.sahur.app.util.deviceZoneOffsetsJson
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomePage(
	Actions: PageActions,
	Sections: List<BrowseSection>?,
	IsLoading: Boolean,
	Problem: String?,
	IsSignedIn: Boolean,
	IsExpired: Boolean,
	OnRetry: () -> Unit,
) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Services = LocalAppServices.current
	val Scope = rememberCoroutineScope()
	val Now by RememberNow(Actions)
	val IsWide = IsWideWindow()
	val Edge = Space.Page

	var Sessions by remember { mutableStateOf<List<ListeningSession>>(emptyList()) }
	var Again by remember { mutableStateOf(ListenAgain()) }
	var Recent by remember { mutableStateOf<List<FullTrack>>(emptyList()) }
	var Releases by remember { mutableStateOf<List<SimpleAlbum>>(emptyList()) }
	var Resuming by remember { mutableStateOf<String?>(null) }
	var IsOrganizing by rememberSaveable { mutableStateOf(false) }
	var IsRecapOpen by remember { mutableStateOf(false) }
	var IsJamOpen by remember { mutableStateOf(false) }
	var IsDevicesOpen by remember { mutableStateOf(false) }

	LaunchedEffect(Now.Id) {

		Sessions = ContinueListening.list()
		runCatching {
			ListeningTracker.migrateLegacyFile(Platform)
			Again = CoreRequests.listenAgain(deviceZoneOffsetsJson(), songs = 24, shortcuts = 24)
			Recent = ListeningTracker.loadEvents(Platform).sortedByDescending { it.startedAt }.distinctBy { it.trackId }.take(12).map { it.toFullTrack() }
		}

	}
	LaunchedEffect(IsSignedIn) {
		if (IsSignedIn) Releases = runCatching { Repo.getNewReleases(12).items }.getOrDefault(emptyList())
	}

	fun Resume(Session: ListeningSession) {

		if (Resuming != null) return
		Resuming = Session.id
		Scope.launch {
			try {
				resumeListening(Session, Repo, Host.player, onPlaying = { Resuming = null })
			} finally {
				Resuming = null
			}
		}

	}

	if (IsRecapOpen) RecapDialog(currentYear()) { IsRecapOpen = false }
	if (IsJamOpen) Services.JamDialog { IsJamOpen = false }
	if (IsDevicesOpen) MyDevicesDialog { IsDevicesOpen = false }

	val LocalAlbums = remember(Repo.localTracks.size) {
		Repo.localTracks.sortedByDescending { it.addedAt }.distinctBy { it.album?.id }.mapNotNull { Song -> Song.album?.copy(artists = Song.artists) }.take(24)
	}
	val Playlists = remember(Repo.savedPlaylists.size, Repo.localPlaylists.size) {

		val Touched = RecentContexts.read(Platform.prefs())
		(Repo.localPlaylists.map { Local ->

			val Songs = Repo.localPlaylistTracks(Local.id)
			Triple(Screen.PlaylistDetail(Local.id, Local.name, emptyList()), Songs.size, Songs.firstOrNull()?.effectiveCoverUrl())

		} + Repo.savedPlaylists.map { Triple(Screen.PlaylistDetail(it.id, it.name, it.images), it.totalTracks ?: 0, it.images.firstOrNull()?.url) })
			.sortedByDescending { Touched["playlist:" + it.first.id] ?: 0L }.take(12)

	}
	val Artists = Again.shortcuts.filter { it.kind == "artist" }
	val Tile = Appearance.CardSize.dp.let { if (IsWide) it else (it * .84f) }

	val LikedTitle = stringResource(Res.string.library_tab_liked_tracks)
	LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = if (IsWide) 20.dp else 12.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(36.dp)) {

		item(key = "greeting") {
			Row(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

				if (!IsWide) androidx.compose.foundation.Image(
					org.jetbrains.compose.resources.painterResource(Res.drawable.logo), stringResource(Res.string.home_settings),
					Modifier.padding(end = 8.dp).size(34.dp).Press(com.sahur.app.ui.design.Corner.Round) { Host.navigate(Screen.Settings) },
				)
				Text(
					stringResource(
						when (currentHourOfDay()) {
							in 5..11 -> Res.string.home_greeting_morning
							in 12..17 -> Res.string.home_greeting_afternoon
							else -> Res.string.home_greeting_evening
						}
					),
					color = LightText, style = if (IsWide) Type.Display else Type.Title, maxLines = 1, modifier = Modifier.weight(1f),
				)
				if (IsOrganizing) {

					ActionButton(stringResource(Res.string.organize_done), Symbol = Glyphs.Check, IsPrimary = true) { IsOrganizing = false }
					return@Row

				}
				if (IsWide) IconAction(Glyphs.Tune, stringResource(Res.string.organize_home), Side = 38.dp) { IsOrganizing = true }
				if (Repo.localTracks.size + Repo.likedTracks.size > 0) {
					if (IsWide) ActionButton(stringResource(Res.string.hero_shuffle), Symbol = Glyphs.Shuffle) { Actions.Shuffle(Repo.localTracks + Repo.likedTracks) }
					else IconAction(Glyphs.Shuffle, stringResource(Res.string.hero_shuffle), Side = 44.dp) { Actions.Shuffle(Repo.localTracks + Repo.likedTracks) }
				}
				MenuButton(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), (if (IsWide) emptyList() else listOf(MenuEntry(stringResource(Res.string.organize_home), Glyphs.Tune) { IsOrganizing = true })) + listOf(
					MenuEntry(stringResource(Res.string.recap_open, currentYear()), Glyphs.AutoAwesome) { IsRecapOpen = true },
					MenuEntry(stringResource(Res.string.home_new_releases), Glyphs.Album) { Host.navigate(Screen.NewReleases) },
					MenuEntry(stringResource(Res.string.jam_title), Glyphs.Groups) { IsJamOpen = true },
					MenuEntry(stringResource(Res.string.my_devices), Glyphs.Devices) { IsDevicesOpen = true },
					MenuEntry(stringResource(Res.string.home_travel), Glyphs.Map) { Host.navigate(Screen.Travel) },
					MenuEntry(stringResource(Res.string.home_dj), Glyphs.Radio, IsDivided = true) { Host.navigate(Screen.Dj) },
					MenuEntry(stringResource(Res.string.shell_stats), Glyphs.BarChart) { Host.navigate(Screen.Metrics) },
					MenuEntry(stringResource(Res.string.home_downloads), Glyphs.Download) { Host.navigate(Screen.Downloads) },
					MenuEntry(stringResource(Res.string.home_settings), Glyphs.Settings) { Host.navigate(Screen.Settings) },
				), Side = if (IsWide) 38.dp else 44.dp)

			}
		}

		if (IsOrganizing) {

			item(key = "organizer") { HomeOrganizer(Modifier.padding(horizontal = Edge)) }
			return@LazyColumn

		}

		if (!IsSignedIn && LocalAlbums.isEmpty() && Sessions.isEmpty()) item(key = "welcome") {
			EmptyNote(stringResource(Res.string.home_welcome), stringResource(Res.string.home_welcome_detail), Symbol = Glyphs.LibraryMusic) {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

					ActionButton(stringResource(Res.string.spotify_sign_in), IsPrimary = true) { Host.signIn() }
					ActionButton(stringResource(Res.string.merged_add_folder)) {

						Host.onSettingsCategory("library")
						Host.navigate(Screen.Settings)

					}

				}
			}
		}

		val Quick = if (IsWide) emptyList() else (
			(if (Repo.likedTracks.isEmpty()) emptyList() else listOf(Triple(LikedTitle, null as String?) { Actions.OpenLibrary(LibraryTab.TRACKS) })) +
				Playlists.take(3).map { (Target, _, Url) -> Triple(Target.name, Url) { Host.navigate(Target) } } +
				Artists.filter { !it.youtubeMusic }.take(2).map { Item -> Triple(Item.name, Item.imageUrl.ifBlank { null }) { Actions.OpenArtist(Item.id) } } +
				LocalAlbums.map { Album -> Triple(Album.name, Album.images.firstOrNull()?.url) { Actions.OpenAlbum(Album.id, Album.name, Album.images) } }
			).take(8).let { it.take(it.size / 2 * 2) }

		if (Quick.isNotEmpty()) item(key = "quick") {
			Column(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(8.dp)) {
				Quick.chunked(2).forEach { Pair ->
					Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
						Pair.forEach { (Name, Url, Open) ->
							Row(Modifier.weight(1f).height(56.dp).Press(com.sahur.app.ui.design.Corner.Control, Rest = DarkSurfaceHigh, OnClick = Open), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

								com.sahur.app.ui.design.Art(Url, Modifier.size(56.dp), Fallback = if (Name == LikedTitle) Glyphs.Favorite else Glyphs.QueueMusic)
								Text(Name, color = LightText, style = Type.Strong, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))

							}
						}
					}
				}
			}
		}

		fun SongShelf(Key: String, Title: String, Songs: List<FullTrack>, OnAll: () -> Unit) {

			if (Songs.isEmpty()) return
			item(key = Key) {
				Shelf(Title, Gap = 16.dp, OnAll = OnAll) {
					itemsIndexed(Songs.take(24), key = { Index, Song -> Song.id ?: "n$Index" }) { Index, Song ->
						com.sahur.app.ui.design.SongTile(Song, Song.effectiveCoverUrl(), Modifier.width(Tile * .76f)) { Actions.Play(Songs, Index, null) }
					}
				}
			}

		}

		Appearance.ShownSections.forEach { Section ->

			if (Section.startsWith("list:")) {

				val Id = Section.removePrefix("list:")
				val Item = Repo.localPlaylists.firstOrNull { it.id == Id } ?: return@forEach
				SongShelf(Section, Item.name, Repo.localPlaylistTracks(Id)) { Host.navigate(Screen.PlaylistDetail(Id, Item.name, emptyList())) }
				return@forEach

			}

			when (Section) {

				"liked" -> SongShelf("liked", LikedTitle, Repo.likedTracks + Repo.localTracks.filter { Repo.isLocalFavorite(it.id.orEmpty()) }) { Actions.OpenLibrary(LibraryTab.TRACKS) }

				"hero" -> if (Sessions.isNotEmpty()) item(key = "hero") {
					Lead(Sessions, Resuming, Modifier.padding(horizontal = Edge), { Scope.launch { ContinueListening.forget(it.id); Sessions = ContinueListening.list() } }, ::Resume)
				}

				"recent" -> if (Recent.isNotEmpty()) item(key = "recent") {
					Column(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(8.dp)) {

						SectionHeader(stringResource(Res.string.home_recent)) {
							Text(stringResource(Res.string.shell_stats), color = SecondaryText, style = Type.Strong, modifier = Modifier.Press { Host.navigate(Screen.Metrics) }.padding(horizontal = 10.dp, vertical = 6.dp))
						}
						val Columns = if (windowWidthDp() >= 1500) 3 else if (IsWide) 2 else 1
						Row(Modifier.layout { Item, Limits ->

							val Placed = Item.measure(Limits.copy(minWidth = Limits.maxWidth + 20.dp.roundToPx(), maxWidth = Limits.maxWidth + 20.dp.roundToPx()))
							layout(Limits.maxWidth, Placed.height) { Placed.place(-10.dp.roundToPx(), 0) }

						}, Arrangement.spacedBy(8.dp)) {
							Recent.take(if (IsWide) Columns * 4 else 5).withIndex().groupBy { it.index % Columns }.values.forEach { Group ->
								Column(Modifier.weight(1f)) {
									Group.forEach { (Index, Song) ->
										TrackRow(Song, null, Now.Id == Song.id, Now.IsPlaying, HasAlbum = false, OnArtist = Actions::OpenArtist, OnMenu = { com.sahur.app.ui.shell.ShellState.OpenMenu(Song) }) { Actions.Play(Recent, Index, null) }
									}
								}
							}
						}

					}
				}

				"playlists" -> if (Playlists.isNotEmpty()) item(key = "playlists") {
					Shelf(stringResource(Res.string.shell_your_playlists), OnAll = { Actions.OpenLibrary(LibraryTab.PLAYLISTS) }) {
						items(Playlists, key = { it.first.id }) { (Target, Count, Url) ->
							ArtTile(Target.name, SongCount(Count), Url, Modifier.width(Tile), Fallback = Glyphs.QueueMusic, OnPlay = { Actions.PlayPlaylist(Target.id, Target.name, Url) }, PlayId = Target.id, OnPeek = { Actions.Peek("playlist", Target.id) }) { Host.navigate(Target) }
						}
					}
				}

				"artists" -> if (Artists.isNotEmpty()) item(key = "artists") {
					Shelf(stringResource(Res.string.home_your_artists), OnAll = { Actions.OpenLibrary(LibraryTab.ARTISTS) }) {
						items(Artists, key = { it.id }) { Item ->
							ArtTile(Item.name, "", Item.imageUrl.ifBlank { null }, Modifier.width(Tile * .8f), IsRound = true, OnPlay = if (Item.youtubeMusic) null else ({ Actions.PlayArtist(Item.id, Item.name, Item.imageUrl) }), PlayId = Item.id) {
								if (Item.youtubeMusic) Host.navigate(Screen.YtmArtistDetail(Item.id, Item.name)) else Actions.OpenArtist(Item.id)
							}
						}
					}
				}

				"albums" -> if (LocalAlbums.isNotEmpty()) item(key = "albums") {
					Shelf(stringResource(Res.string.home_on_device), OnAll = { Actions.OpenLibrary(LibraryTab.LOCAL) }) {
						items(LocalAlbums, key = { it.id }) { Album ->
							ArtTile(Album.name, Album.artists.joinToString(", ") { it.name }, Album.images.firstOrNull()?.url, Modifier.width(Tile), OnPlay = {

								val Songs = Repo.localTracks.filter { it.album?.id == Album.id }
								Actions.Play(Songs, 0, PlaybackContext("album:${Album.id}", Album.name, imageUrl = Album.images.firstOrNull()?.url.orEmpty()))

							}) { Actions.OpenAlbum(Album.id, Album.name, Album.images) }
						}
					}
				}

				"rediscover" -> if (Again.songs.isNotEmpty()) item(key = "rediscover") {
					val Songs = remember(Again) { Again.songs.map { it.toFullTrack() } }
					Shelf(stringResource(Res.string.home_listen_again), Gap = 16.dp) {
						itemsIndexed(Songs, key = { _, Song -> Song.id.orEmpty() }) { Index, Song ->
							com.sahur.app.ui.design.SongTile(Song, Song.effectiveCoverUrl(), Modifier.width(Tile * .76f)) { Actions.Play(Songs, Index, null) }
						}
					}
				}

				"releases" -> if (Releases.size > 4) item(key = "releases") { Editorial(Releases, Actions, Modifier.padding(horizontal = Edge)) }

				"discover" -> {

					if (!IsSignedIn) item(key = "connect") {
						Row(
							Modifier.fillMaxWidth().padding(horizontal = Edge).background(LineColor.copy(alpha = LineColor.alpha * .6f), Corner.Menu).padding(20.dp),
							Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
						) {

							Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {

								Text(stringResource(if (IsExpired) Res.string.spotify_session_expired else Res.string.spotify_sign_in_title), color = LightText, style = Type.Heading)
								Text(stringResource(Res.string.spotify_sign_in_body), color = SecondaryText, style = Type.Meta)

							}
							ActionButton(stringResource(Res.string.spotify_sign_in), IsPrimary = true) { Host.signIn() }

						}
					}
					if (Problem != null) item(key = "problem") {
						Row(Modifier.fillMaxWidth().padding(horizontal = Edge), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

							Text(stringResource(if (Sections != null) Res.string.home_offline_cached else Res.string.home_error_loading), color = SecondaryText, style = Type.Body, modifier = Modifier.weight(1f))
							ActionButton(stringResource(Res.string.general_retry), Symbol = Glyphs.Refresh, OnClick = OnRetry)

						}
					}
					if (Sections == null && IsLoading) items(2) {
						Column(Modifier.padding(horizontal = Edge), Arrangement.spacedBy(14.dp)) {

							Skeleton(Modifier.size(180.dp, 20.dp))
							Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { repeat(if (IsWide) 5 else 2) { Skeleton(Modifier.size(Tile)) } }

						}
					}
					itemsIndexed(Sections.orEmpty().filter { it.items.isNotEmpty() }, key = { Index, Item -> "d$Index" + Item.id }) { Index, Item ->
						Shelf(Item.title) {
							items(Item.items) { Entry ->

								val Wide = if (Index % 3 == 1) Tile * .82f else Tile
								when (Entry) {
									is BrowseSectionItem.PlaylistItem -> ArtTile(Entry.playlist.name, Entry.playlist.description.orEmpty(), Entry.playlist.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(Wide), OnPlay = { Actions.PlayPlaylist(Entry.playlist.id, Entry.playlist.name, Entry.playlist.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Entry.playlist.id, OnPeek = { Actions.Peek("playlist", Entry.playlist.id) }) { Actions.Open(Entry) }
									is BrowseSectionItem.AlbumItem -> ArtTile(Entry.album.name, Entry.album.artists.joinToString(", ") { it.name }, Entry.album.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(Wide), OnPlay = { Actions.PlayAlbum(Entry.album.id, Entry.album.name, Entry.album.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Entry.album.id, OnPeek = { Actions.Peek("album", Entry.album.id) }) { Actions.Open(Entry) }
								}

							}
						}
					}

				}

			}
		}

	}

}

@Composable
private fun Lead(Sessions: List<ListeningSession>, Resuming: String?, modifier: Modifier, OnForget: (ListeningSession) -> Unit, OnResume: (ListeningSession) -> Unit) {

	val First = Sessions.first()
	val Width = windowWidthDp()
	val IsRoomy = Width >= 1000
	val Side = if (Width >= 680) 208.dp else 116.dp

	Row(modifier.fillMaxWidth(), Arrangement.spacedBy(32.dp)) {

		Row(Modifier.weight(1.3f), Arrangement.spacedBy(if (Width >= 680) 24.dp else 16.dp), Alignment.Bottom) {

			Art(First.imageUrl.ifBlank { First.trackImageUrl }.ifBlank { null }, Modifier.size(Side))
			Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {

				Text(stringResource(Res.string.home_continue_listening), color = Accent, style = Type.Micro)
				Text(First.label, color = LightText, style = if (Width >= 680) Type.Hero else Type.Title, maxLines = 2, overflow = TextOverflow.Ellipsis)
				Text(listOf(First.trackTitle, First.trackArtist).filter { it.isNotBlank() }.joinToString("  ·  "), color = SecondaryText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
				Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					ActionButton(stringResource(if (Resuming == First.id) Res.string.home_resuming else Res.string.home_resume), Symbol = Glyphs.PlayArrow, IsPrimary = true) { OnResume(First) }
					if (Width >= 680) Bar(First.progress, Modifier.width(96.dp))

				}

			}

		}

		if (IsRoomy && Sessions.size > 1) Column(Modifier.weight(1f).height(208.dp), Arrangement.SpaceBetween) {
			Sessions.drop(1).take(4).forEach { Session ->
				Row(Modifier.fillMaxWidth().weight(1f).Press(OnSecondary = { OnForget(Session) }) { OnResume(Session) }.padding(horizontal = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					Art(Session.imageUrl.ifBlank { Session.trackImageUrl }.ifBlank { null }, Modifier.size(38.dp))
					Column(Modifier.weight(1f)) {

						Text(Session.label, color = LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
						Text(if (Resuming == Session.id) stringResource(Res.string.home_resuming) else Session.trackTitle, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

					}
					Bar(Session.progress, Modifier.width(56.dp))

				}
			}
			repeat(4 - (Sessions.size - 1).coerceAtMost(4)) { Box(Modifier.weight(1f)) }
		}

	}

}

@Composable
private fun Bar(Value: Float, modifier: Modifier) {

	Box(modifier.height(3.dp).background(DarkSurfaceHigh, Corner.Round)) {
		Box(Modifier.fillMaxWidth(Value.coerceIn(0f, 1f)).fillMaxHeight().background(FaintText, Corner.Round))
	}

}

@Composable
private fun Editorial(Albums: List<SimpleAlbum>, Actions: PageActions, modifier: Modifier) {

	val Lead = Albums.first()
	val Width = windowWidthDp()

	Column(modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {

		SectionHeader(stringResource(Res.string.home_new_releases)) {
			Text(stringResource(Res.string.design_show_all), color = SecondaryText, style = Type.Strong, modifier = Modifier.Press { Actions.Host.navigate(Screen.NewReleases) }.padding(horizontal = 10.dp, vertical = 6.dp))
		}
		Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {

			ArtTile(Lead.name, Lead.artists.joinToString(", ") { it.name }, Lead.images.maxByOrNull { it.width ?: 0 }?.url, Modifier.weight(if (Width >= 680) 2.12f else 1f), OnPlay = { Actions.PlayAlbum(Lead.id, Lead.name, Lead.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Lead.id, OnPeek = { Actions.Peek("album", Lead.id) }) { Actions.OpenAlbum(Lead.id, Lead.name, Lead.images) }
			if (Width >= 680) (0 until (if (Width >= 1300) 3 else 2)).forEach { Column ->
				Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
					Albums.drop(1 + Column * 2).take(2).forEach { Album ->
						ArtTile(Album.name, Album.artists.joinToString(", ") { it.name }, Album.images.maxByOrNull { it.width ?: 0 }?.url, OnPlay = { Actions.PlayAlbum(Album.id, Album.name, Album.images.maxByOrNull { it.width ?: 0 }?.url) }, PlayId = Album.id, OnPeek = { Actions.Peek("album", Album.id) }) { Actions.OpenAlbum(Album.id, Album.name, Album.images) }
					}
				}
			}

		}

	}

}

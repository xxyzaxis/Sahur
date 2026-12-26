package com.sahur.app.ui.pages

import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableCollectionItemScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.writeTextAtomically
import com.sahur.app.ui.readAllText
import com.sahur.app.ui.fileExists
import com.sahur.app.ui.child
import com.sahur.app.platform.Log
import com.sahur.app.platform.IO
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.MergedLibrary
import com.sahur.app.bridge.MergedTrack
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.metrics.ListeningTracker
import com.sahur.app.player.PlaybackContext
import com.sahur.app.player.RecentContexts
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Field
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.MenuButton
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Skeleton
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.design.TrackRow
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryLocalMusic
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.screens.formatAddedAt
import com.sahur.app.ui.shell.NameDialog
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import com.sahur.app.util.foldForSort
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private class Shelved(
	val Id: String,
	val Name: String,
	val Creator: String,
	val Detail: String,
	val ImageUrl: String?,
	val Songs: Int,
	val Heard: Long,
	val IsRound: Boolean,
	val Play: (() -> Unit)?,
	val Open: () -> Unit,
)

@OptIn(FlowPreview::class)
@Composable
fun LibraryPage(
	Actions: PageActions,
	Tab: LibraryTab,
	Group: String,
	IsSignedIn: Boolean,
	OnTab: (LibraryTab) -> Unit,
	OnGroup: (String) -> Unit,
	YouTube: @Composable (Query: String) -> Unit,
) {

	val Host = Actions.Host
	val Repo = Host.spotifyRepo
	val Platform = LocalAppPlatform.current
	val Store = Platform.prefs()
	val IsWide = IsWideWindow()
	val Edge = Space.Page
	val Now by RememberNow(Actions)

	var Query by rememberSaveable(Tab) { mutableStateOf("") }
	var Filter by rememberSaveable { mutableStateOf("all") }
	var IsLocalPreferred by remember { mutableStateOf(Store.getBoolean("settings_match_local_first", true)) }
	var Merged by remember { mutableStateOf<List<MergedTrack>?>(null) }
	var IsNaming by remember { mutableStateOf(false) }

	val IsSongs = Tab == LibraryTab.ALL || Tab == LibraryTab.TRACKS
	val IsShelves = Tab == LibraryTab.PLAYLISTS || Tab == LibraryTab.ALBUMS || Tab == LibraryTab.ARTISTS
	val Order = Appearance.LibraryOrder
	val View = if (IsSongs) Appearance.SongView else Appearance.LibraryView

	val OwnFile = Platform.filesDir.child("order_${Tab.name.lowercase()}.txt")
	var OwnOrder by remember(Tab) { mutableStateOf(runCatching { if (OwnFile.fileExists()) OwnFile.readAllText().lines().filter { it.isNotBlank() } else emptyList() }.getOrDefault(emptyList())) }
	val Places = remember(OwnOrder) { buildMap { OwnOrder.forEachIndexed { Index, Line -> Line.split('|').forEach { if (it.isNotBlank()) put(it, Index) } } } }
	var Moving by remember(Tab) { mutableStateOf<List<String>?>(null) }
	val CanArrange = Query.isBlank() && (Tab != LibraryTab.ALL || Filter == "all")
	val Scope = rememberCoroutineScope()

	val Plays by produceState(emptyMap<String, Int>(), Order) {
		if (Order == "plays") value = runCatching { ListeningTracker.loadEvents(Platform).filter { it.counted }.groupingBy { it.trackId }.eachCount() }.getOrDefault(emptyMap())
	}

	LaunchedEffect(IsLocalPreferred) {
		snapshotFlow { Repo.localTracks.toList() to (Repo.likedTracks + Host.ytmRepo.favorites.map { it.toFullTrack() }) }
			.debounce { if (Merged == null) 0L else 400L }
			.collectLatest { (Local, Online) -> Merged = MergedLibrary.Build(Local, Online, IsLocalPreferred) }
	}

	val Titles: Map<LibraryTab, StringResource> = mapOf(
		LibraryTab.ALL to Res.string.library_tab_all, LibraryTab.TRACKS to Res.string.library_tab_liked_tracks, LibraryTab.PLAYLISTS to Res.string.library_tab_playlists,
		LibraryTab.ALBUMS to Res.string.library_tab_albums, LibraryTab.ARTISTS to Res.string.library_tab_artists, LibraryTab.LOCAL to Res.string.library_tab_local_music, LibraryTab.YTMUSIC to Res.string.ytm_title,
	)
	val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }

	val Sorted by remember(Merged, Tab, Filter, Order, Query, Plays, Places) { derivedStateOf {

		val Kept = Merged.orEmpty().filter { Song ->
			when {
				Tab == LibraryTab.TRACKS -> Song.Online != null || Repo.isLocalFavorite(Song.Local?.id.orEmpty())
				Filter == "local" -> Song.Local != null
				Filter == "online" -> Song.Online != null
				Filter == "both" -> Song.Local != null && Song.Online != null
				else -> true
			} && Words.all { it in Song.SearchText }
		}
		when (Order) {
			"name" -> Kept.sortedBy { it.Track.name.foldForSort() }
			"creator" -> Kept.sortedBy { it.Track.artists.firstOrNull()?.name.orEmpty().foldForSort() }
			"length" -> Kept.sortedBy { it.Track.durationMs }
			"own" -> Kept.sortedBy { it.AddedOrder }.sortedBy { Places[it.Local?.id] ?: Places[it.Online?.id] ?: -1 }
			"plays" -> Kept.sortedByDescending { (Plays[it.Local?.id] ?: 0) + (Plays[it.Online?.id] ?: 0) }
			else -> Kept.sortedBy { it.AddedOrder }
		}

	} }
	fun KeyOf(Song: MergedTrack) = (Song.Local?.id ?: "") + "|" + (Song.Online?.id ?: "")

	val Songs = remember(Sorted, Moving) {

		val At = Moving?.withIndex()?.associate { it.value to it.index }
		if (At == null) Sorted else Sorted.sortedBy { At[KeyOf(it)] ?: -1 }

	}
	val Tracks = remember(Songs) { Songs.map { it.Track } }

	val Touched = remember(Tab) { RecentContexts.read(Store) }
	val Shelves = if (!IsShelves) emptyList() else when (Tab) {
		LibraryTab.PLAYLISTS -> Repo.localPlaylists.map { Item ->

			val Inside = Repo.localPlaylistTracks(Item.id)
			Shelved(Item.id, Item.name, stringResource(Res.string.library_mixed), "", Inside.firstOrNull()?.effectiveCoverUrl(), Item.trackIds.size, Touched["playlist:" + Item.id] ?: 0L, false,
				{ if (Inside.isNotEmpty()) Actions.Play(Inside, 0, PlaybackContext("playlist:" + Item.id, Item.name)) }) { Host.navigate(Screen.PlaylistDetail(Item.id, Item.name, emptyList())) }

		} + Repo.savedPlaylists.map { Item ->
			Shelved(Item.id, Item.name, Item.owner?.name.orEmpty(), Item.description.orEmpty(), Item.images.maxByOrNull { it.width ?: 0 }?.url, Item.totalTracks ?: 0, Touched["playlist:" + Item.id] ?: 0L, false, { Actions.PlayPlaylist(Item.id, Item.name, Item.images.maxByOrNull { it.width ?: 0 }?.url) }) { Host.navigate(Screen.PlaylistDetail(Item.id, Item.name, Item.images)) }
		}
		LibraryTab.ALBUMS -> Repo.localTracks.groupBy { it.album?.id }.mapNotNull { (_, Inside) ->

			val Album = Inside.first().album ?: return@mapNotNull null
			val Creator = Inside.first().artists.firstOrNull()?.name.orEmpty()
			Shelved(Album.id, Album.name, Creator, Album.releaseDate.orEmpty().take(4), Album.images.firstOrNull()?.url, Inside.size, Touched["album:" + Album.id] ?: 0L, false,
				{ Actions.Play(Inside, 0, PlaybackContext("album:" + Album.id, Album.name)) }) { Actions.OpenAlbum(Album.id, Album.name, Album.images) }

		} + Repo.savedAlbums.map { Item ->
			Shelved(Item.id, Item.name, Item.artists.joinToString(", ") { it.name }, Item.releaseDate.orEmpty().take(4), Item.images.maxByOrNull { it.width ?: 0 }?.url, Item.totalTracks ?: 0, Touched["album:" + Item.id] ?: 0L, false, { Actions.PlayAlbum(Item.id, Item.name, Item.images.maxByOrNull { it.width ?: 0 }?.url) }) { Actions.OpenAlbum(Item.id, Item.name, Item.images) }
		}
		else -> Repo.localTracks.flatMap { Song -> Song.artists.map { it to Song } }.groupBy({ it.first.name }, { it.second }).map { (Name, Inside) ->
			Shelved("local_artist:$Name", Name, Name, "", Inside.firstOrNull()?.effectiveCoverUrl(), Inside.size, 0L, true, { Actions.Play(Inside, 0, null) }) { Actions.OpenArtist("local_artist:$Name") }
		} + Repo.followedArtists.map { Item -> Shelved(Item.id, Item.name, Item.name, Item.genres.take(2).joinToString(", "), Item.images.maxByOrNull { it.width ?: 0 }?.url, 0, 0L, true, { Actions.PlayArtist(Item.id, Item.name, Item.images.maxByOrNull { it.width ?: 0 }?.url) }) { Actions.OpenArtist(Item.id) } }
	}.filter { Item -> (Item.Name + " " + Item.Creator).foldForSort().let { Text -> Words.all { it in Text } } }.let { Items ->
		when (Order) {
			"name" -> Items.sortedBy { it.Name.foldForSort() }
			"creator" -> Items.sortedBy { it.Creator.foldForSort() }
			"length" -> Items.sortedByDescending { it.Songs }
			"heard", "plays" -> Items.sortedByDescending { it.Heard }
			"own" -> Items.sortedBy { Places[it.Id] ?: -1 }
			else -> Items
		}
	}.let { Items ->

		val At = Moving?.withIndex()?.associate { it.value to it.index }
		if (At == null) Items else Items.sortedBy { At[it.Id] ?: -1 }

	}

	fun Move(From: Int, To: Int) {

		val Keys = (if (IsSongs) Songs.map { KeyOf(it) } else Shelves.map { it.Id }).toMutableList()
		if (From !in Keys.indices || To !in Keys.indices) return
		Keys.add(To, Keys.removeAt(From))
		Moving = Keys

	}

	fun Drop() {

		val Keys = Moving ?: return
		OwnOrder = Keys
		Scope.launch(Dispatchers.IO) { runCatching { OwnFile.writeTextAtomically(Keys.joinToString("\n")) }.onFailure { Log.w("[LibraryPage]", "the order was not saved: ${it.message}") } }
		Appearance.SetLibraryOrder("own")
		Moving = null

	}

	val Dropped by androidx.compose.runtime.rememberUpdatedState { Drop() }
	val GridPlace = remember(Tab) { androidx.compose.foundation.lazy.grid.LazyGridState() }
	val ListPlace = remember(Tab) { androidx.compose.foundation.lazy.LazyListState() }
	val GridDrag = rememberReorderableLazyGridState(GridPlace) { From, To -> Move(From.index, To.index) }
	val ListDrag = rememberReorderableLazyListState(ListPlace) { From, To -> Move(From.index, To.index) }
	val HasMouse = Platform.kind == com.sahur.app.ui.AppPlatform.Kind.DESKTOP || Platform.kind == com.sahur.app.ui.AppPlatform.Kind.WEB

	@Composable
	fun ReorderableCollectionItemScope.Held(IsHeld: Boolean): Modifier {

		val Lift by animateFloatAsState(if (IsHeld) 1f else 0f, Motion.Fast())
		val Handle = if (HasMouse) Modifier.draggableHandle(enabled = CanArrange, onDragStopped = { Dropped() }) else Modifier.longPressDraggableHandle(enabled = CanArrange, onDragStopped = { Dropped() })
		return Handle.graphicsLayer {

			scaleX = 1f + Lift * .03f
			scaleY = 1f + Lift * .03f
			alpha = 1f - Lift * .12f

		}

	}

	if (IsNaming) NameDialog(stringResource(Res.string.local_playlist_create), "", { IsNaming = false }) { Name ->

		val Created = Repo.createLocalPlaylist(Name)
		Host.navigate(Screen.PlaylistDetail(Created.id, Created.name, emptyList()))

	}

	Column(Modifier.fillMaxSize()) {

		Column(Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = if (IsWide) 20.dp else 12.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp)) {

			Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

				Column(Modifier.weight(1f)) {

					Text(stringResource(if (IsWide) Titles.getValue(Tab) else Res.string.nav_library), color = LightText, style = Type.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
					if (IsSongs && Merged != null && IsWide) Text(SongCount(Songs.size), color = FaintText, style = Type.Meta)

				}
				if (Tab == LibraryTab.PLAYLISTS) IconAction(Glyphs.Add, stringResource(Res.string.local_playlist_create), Side = 38.dp) { IsNaming = true }
				if (IsSongs && Tracks.isNotEmpty()) {

					val Context = if (Tab == LibraryTab.TRACKS) PlaybackContext(PlaybackContext.LIKED_SONGS_ID, stringResource(Titles.getValue(Tab))) else null
					IconAction(Glyphs.Shuffle, stringResource(Res.string.merged_shuffle), Side = 40.dp) { Actions.Shuffle(Tracks, Context) }
					PlayButton(false, stringResource(Res.string.shell_play), 44.dp) { Actions.Play(Tracks, 0, Context) }

				}

			}

			if (!IsWide) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) { Segments(Titles.map { it.key to stringResource(it.value) }, Tab, OnChoose = OnTab) }

			Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

				Field(Query, stringResource(Res.string.library_filter), if (IsWide) Modifier.width(260.dp) else Modifier.weight(1f), Tall = 36.dp) { Query = it }
				if (IsWide) Box(Modifier.weight(1f)) {
					if (Tab == LibraryTab.ALL && windowWidthDp() >= 900) Segments(
						listOf("all" to stringResource(Res.string.merged_filter_all), "local" to stringResource(Res.string.merged_filter_local), "online" to stringResource(Res.string.merged_filter_online), "both" to stringResource(Res.string.merged_filter_both)), Filter,
					) { Filter = it }
				}
				if (IsSongs || IsShelves) {

					val Orders = buildList {

						if (OwnOrder.isNotEmpty()) add("own" to Res.string.order_mine)
						add("recent" to Res.string.merged_order_added)
						add("name" to Res.string.merged_order_title)
						add("creator" to if (Tab == LibraryTab.PLAYLISTS) Res.string.order_creator else Res.string.merged_order_artist)
						add("length" to if (IsSongs) Res.string.merged_order_length else Res.string.order_size)
						if (IsSongs) add("plays" to Res.string.order_plays) else add("heard" to Res.string.order_heard)

					}
					MenuButton(Glyphs.Sort, stringResource(Orders.firstOrNull { it.first == Order }?.second ?: Res.string.merged_order_added), Orders.map { (Key, Label) ->
						MenuEntry(stringResource(Label), null, Order == Key) { Appearance.SetLibraryOrder(Key) }
					} + if (Tab != LibraryTab.ALL) emptyList() else listOf(true to Res.string.play_source_local, false to Res.string.play_source_online).mapIndexed { Index, (Value, Label) ->
						MenuEntry(stringResource(Label), null, IsLocalPreferred == Value, IsDivided = Index == 0) {

							IsLocalPreferred = Value
							Store.putBoolean("settings_match_local_first", Value)

						}
					})

					val Views = listOf("grid" to Glyphs.Grid, "compact" to Glyphs.ListCompact, "detailed" to Glyphs.Rows)
					val Names = listOf(Res.string.view_grid, Res.string.view_compact, Res.string.view_detailed)
					MenuButton(Views.firstOrNull { it.first == View }?.second ?: Glyphs.Grid, stringResource(Res.string.view_change), Views.mapIndexed { Index, (Key, Symbol) ->
						MenuEntry(stringResource(Names[Index]), Symbol, View == Key) { if (IsSongs) Appearance.SetSongView(Key) else Appearance.SetLibraryView(Key) }
					})

				}

			}

		}

		Box(Modifier.weight(1f)) {
			when {

				Tab == LibraryTab.YTMUSIC -> YouTube(Query)

				Tab == LibraryTab.LOCAL -> LibraryLocalMusic(
					spotifyRepo = Repo, onTrackClick = { List, Index -> Actions.Play(List, Index, null) }, onAddToQueue = { Host.player.enqueue(it) }, onGoToQueue = {},
					onOpenSettings = {

						Host.onSettingsCategory("library")
						Host.navigate(Screen.Settings)

					},
					onAlbumClick = Actions::OpenAlbum, onArtistClick = Actions::OpenArtist, onPlaylistClick = { Id, Name, Images -> Host.navigate(Screen.PlaylistDetail(Id, Name, Images)) },
					currentTrackId = Now.Id, searchQuery = Query, selectedGroup = Group, onGroupSelected = OnGroup,
				)

				IsSongs && Merged == null -> Column(Modifier.padding(horizontal = Edge)) { repeat(8) { Row(Modifier.height(54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Skeleton(Modifier.size(40.dp)); Skeleton(Modifier.size(240.dp, 14.dp)) } } }

				IsSongs && Songs.isEmpty() || IsShelves && Shelves.isEmpty() -> EmptyNote(
					stringResource(if (Query.isNotBlank()) Res.string.merged_no_match else Res.string.library_empty), if (Query.isNotBlank()) "" else stringResource(when (Tab) {
						LibraryTab.PLAYLISTS -> Res.string.library_empty_playlists
						LibraryTab.TRACKS -> Res.string.library_empty_liked
						else -> Res.string.library_empty_detail
					}), Symbol = Glyphs.LibraryMusic,
				) {
					if (Query.isBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

						if (Tab == LibraryTab.PLAYLISTS) ActionButton(stringResource(Res.string.local_playlist_create), IsPrimary = true) { IsNaming = true }

						if (!IsSignedIn) ActionButton(stringResource(Res.string.spotify_sign_in), IsPrimary = Tab != LibraryTab.PLAYLISTS) { Host.signIn() }
						if (LocalAppPlatform.current.kind != com.sahur.app.ui.AppPlatform.Kind.DESKTOP && Tab != LibraryTab.PLAYLISTS && Tab != LibraryTab.TRACKS) ActionButton(stringResource(Res.string.merged_add_folder)) {

							Host.onSettingsCategory("library")
							Host.navigate(Screen.Settings)

						} else if (Tab != LibraryTab.PLAYLISTS && Tab != LibraryTab.TRACKS) ActionButton(stringResource(if (Repo.isScanningLocalTracks) Res.string.common_searching else Res.string.local_find), IsEnabled = !Repo.isScanningLocalTracks) { Repo.findLocalMusic() }
						if (Tab != LibraryTab.PLAYLISTS && Tab != LibraryTab.TRACKS) ActionButton(stringResource(Res.string.merged_add_folder)) {

							Host.onSettingsCategory("library")
							Host.navigate(Screen.Settings)

						}

					}
				}

				IsSongs && View == "grid" -> LazyVerticalGrid(GridCells.Adaptive((Appearance.CardSize * .82f).dp), Modifier.fillMaxSize(), GridPlace, contentPadding = PaddingValues(start = Edge, end = Edge, top = 10.dp, bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
					items(Songs.indices.toList(), key = { (Songs[it].Local?.id ?: "") + "|" + (Songs[it].Online?.id ?: "") }) { Index ->

						val Song = Songs[Index]
						ReorderableItem(GridDrag, KeyOf(Song)) { IsHeld -> com.sahur.app.ui.design.SongTile(Song.Track, Song.CoverUrl, Held(IsHeld)) { Actions.Play(Tracks, Index, null) } }

					}
				}

				IsSongs -> LazyColumn(Modifier.fillMaxSize(), ListPlace, contentPadding = PaddingValues(start = Edge - 10.dp, end = Edge - 10.dp, bottom = 32.dp)) {
					itemsIndexed(Songs, key = { _, Song -> (Song.Local?.id ?: "") + "|" + (Song.Online?.id ?: "") }) { Index, Song ->
						ReorderableItem(ListDrag, KeyOf(Song)) { IsHeld -> TrackRow(
							Song.Track, null, Now.Id != null && (Now.Id == Song.Local?.id || Now.Id == Song.Online?.id), Now.IsPlaying, Held(IsHeld), CoverUrl = Song.CoverUrl, IsCompact = View == "compact",
							Note = if (Order == "plays") ((Plays[Song.Local?.id] ?: 0) + (Plays[Song.Online?.id] ?: 0)).let { org.jetbrains.compose.resources.pluralStringResource(Res.plurals.count_plays, it, it) } else Song.Online?.addedAt?.let { formatAddedAt(it) }, IsOnDevice = Song.Local != null,
							OnArtist = Actions::OpenArtist, OnAlbum = { Song.Track.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song.Track) },
						) { Actions.Play(Tracks, Index, null) } }
					}
				}

				View == "grid" -> LazyVerticalGrid(GridCells.Adaptive(if (IsWide) Appearance.CardSize.dp else 140.dp), Modifier.fillMaxSize(), GridPlace, contentPadding = PaddingValues(start = Edge, end = Edge, top = 10.dp, bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
					items(Shelves, key = { it.Id }) { Item -> ReorderableItem(GridDrag, Item.Id) { IsHeld -> ArtTile(Item.Name, if (Item.IsRound) "" else Item.Creator, Item.ImageUrl, Held(IsHeld), IsRound = Item.IsRound, OnPlay = Item.Play, PlayId = Item.Id, OnPeek = { if (Tab == LibraryTab.PLAYLISTS) Actions.Peek("playlist", Item.Id) else if (Tab == LibraryTab.ALBUMS) Actions.Peek("album", Item.Id) }, OnClick = Item.Open) } }
				}

				else -> LazyColumn(Modifier.fillMaxSize(), ListPlace, contentPadding = PaddingValues(start = Edge - 10.dp, end = Edge - 10.dp, bottom = 32.dp)) {
					items(Shelves, key = { it.Id }) { Item ->

						val IsCompact = View == "compact"
						ReorderableItem(ListDrag, Item.Id) { IsHeld -> Row(Held(IsHeld).fillMaxWidth().height(if (IsCompact) 40.dp else 68.dp).Press(OnClick = Item.Open).padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {

							Art(Item.ImageUrl, Modifier.size(if (IsCompact) 28.dp else 54.dp), Item.IsRound, if (Item.IsRound) Glyphs.Person else Glyphs.Album)
							Column(Modifier.weight(1.4f)) {

								Text(Item.Name, color = LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
								if (!IsCompact && !Item.IsRound) Text(Item.Creator, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

							}
							if (windowWidthDp() >= 900) Text(if (IsCompact && !Item.IsRound) Item.Creator else Item.Detail, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
							if (Item.Songs > 0) Text(SongCount(Item.Songs), color = FaintText, style = Type.Meta)
							Item.Play?.let { IconAction(Glyphs.PlayArrow, stringResource(Res.string.shell_play), Side = 32.dp, Glyph = 15.dp, OnClick = it) }

						} }

					}
				}

			}
		}

	}

}

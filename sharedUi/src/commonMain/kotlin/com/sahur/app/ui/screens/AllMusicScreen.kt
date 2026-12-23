package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.AppShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.rounded.Sort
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.MergedLibrary
import com.sahur.app.bridge.MergedTrack
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.components.TrackOptionsMenuBottomSheet
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.Cover
import com.sahur.app.ui.shell.HoverRow
import com.sahur.app.ui.shell.Pill
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import com.sahur.app.util.foldForSort
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import org.jetbrains.compose.resources.stringResource

@OptIn(FlowPreview::class, ExperimentalLayoutApi::class)
@Composable
fun AllMusicScreen(
	Repo: SpotifyRepository,
	Ytm: YtMusicRepository?,
	Query: String,
	CurrentTrackId: String?,
	OnPlay: (List<FullTrack>, Int) -> Unit,
	OnShuffle: (List<FullTrack>) -> Unit,
	OnQueue: (FullTrack) -> Unit,
	OnGoToQueue: () -> Unit,
	OnAlbum: (String, String, List<SpotifyImage>) -> Unit,
	OnArtist: (String) -> Unit,
	OnRadio: ((String, String) -> Unit)?,
	OnOpenSettings: () -> Unit,
) {

	val Store = LocalAppPlatform.current.prefs()
	var Songs by remember { mutableStateOf<List<MergedTrack>?>(null) }
	var Filter by rememberSaveable { mutableStateOf("all") }
	var Order by remember { mutableStateOf(Store.getString("merged_order") ?: "added") }
	var IsLocalPreferred by remember { mutableStateOf(Store.getBoolean("settings_match_local_first", true)) }
	var MenuTrack by remember { mutableStateOf<FullTrack?>(null) }

	LaunchedEffect(IsLocalPreferred) {
		snapshotFlow { Repo.localTracks.toList() to (Repo.likedTracks + Ytm?.favorites.orEmpty().map { it.toFullTrack() }) }
			.debounce { if (Songs == null) 0L else 400L }
			.collectLatest { (Local, Online) -> Songs = MergedLibrary.Build(Local, Online, IsLocalPreferred) }
	}

	val Loaded = Songs
	val Shown = remember(Loaded, Filter, Order, Query) {

		val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
		val Kept = Loaded.orEmpty().filter { Song ->
			when (Filter) {
				"local" -> Song.Local != null
				"online" -> Song.Online != null
				"both" -> Song.Local != null && Song.Online != null
				else -> true
			} && Words.all { it in Song.SearchText }
		}

		when (Order) {
			"title" -> Kept.sortedBy { it.Track.name.foldForSort() }
			"artist" -> Kept.sortedBy { it.Track.artists.firstOrNull()?.name.orEmpty().foldForSort() }
			"album" -> Kept.sortedBy { it.Track.album?.name.orEmpty().foldForSort() }
			"length" -> Kept.sortedBy { it.Track.durationMs }
			else -> Kept.sortedBy { it.AddedOrder }
		}

	}
	val Tracks = remember(Shown) { Shown.map { it.Track } }
	val IsRoomy = windowWidthDp() >= 1000

	Column(Modifier.fillMaxSize()) {

		FlowRow(
			Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {

			Pill(stringResource(Res.string.merged_play), true, Icons.Rounded.PlayArrow) { if (Tracks.isNotEmpty()) OnPlay(Tracks, 0) }
			Pill(stringResource(Res.string.merged_shuffle), false, Icons.Rounded.Shuffle) { if (Tracks.isNotEmpty()) OnShuffle(Tracks) }

			listOf(
				"all" to Res.string.merged_filter_all, "local" to Res.string.merged_filter_local,
				"online" to Res.string.merged_filter_online, "both" to Res.string.merged_filter_both,
			).forEach { (Key, Label) ->

				Text(
					stringResource(Label), color = if (Filter == Key) Accent else SecondaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold,
					modifier = Modifier.HoverRow(Corner = 10.dp) { Filter = Key }.padding(horizontal = 10.dp, vertical = 9.dp),
				)

			}

			Box {

				var IsMenuOpen by remember { mutableStateOf(false) }
				val Orders = listOf(
					"added" to Res.string.merged_order_added, "title" to Res.string.merged_order_title, "artist" to Res.string.merged_order_artist,
					"album" to Res.string.merged_order_album, "length" to Res.string.merged_order_length,
				)

				IconButton({ IsMenuOpen = true }, Modifier.size(36.dp)) { Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(Orders.first { it.first == Order }.second), tint = LightText) }
				DropdownMenu(IsMenuOpen, { IsMenuOpen = false }, containerColor = DarkSurfaceHigh, shape = AppShape(16.dp)) {

					Orders.forEach { (Key, Label) ->
						DropdownMenuItem(
							text = { Text(stringResource(Label), color = if (Order == Key) Accent else LightText, fontWeight = FontWeight.SemiBold) },
							onClick = {

								Order = Key
								Store.putString("merged_order", Key)
								IsMenuOpen = false

							},
						)
					}
					HorizontalDivider(color = DarkSurfaceVariant)
					Text(stringResource(Res.string.merged_prefer), color = SecondaryText, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
					listOf(true to Res.string.merged_prefer_local, false to Res.string.merged_prefer_online).forEach { (Value, Label) ->
						DropdownMenuItem(
							text = { Text(stringResource(Label), color = if (IsLocalPreferred == Value) Accent else LightText, fontWeight = FontWeight.SemiBold) },
							onClick = {

								IsLocalPreferred = Value
								Store.putBoolean("settings_match_local_first", Value)
								IsMenuOpen = false

							},
						)
					}

				}

			}

		}

		if (Loaded == null) {
			Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
			return@Column
		}

		if (Shown.isEmpty()) {
			Column(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {

				Text(stringResource(if (Loaded.isEmpty()) Res.string.merged_empty else Res.string.merged_no_match), color = SecondaryText, fontSize = 15.sp)
				if (Loaded.isEmpty()) Pill(stringResource(Res.string.merged_add_folder), true) { OnOpenSettings() }

			}
			return@Column
		}

		LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
			itemsIndexed(Shown, key = { _, Song -> (Song.Local?.id ?: "") + "|" + (Song.Online?.id ?: "") }) { Index, Song ->

				val Track = Song.Track
				val IsCurrent = CurrentTrackId != null && (CurrentTrackId == Song.Local?.id || CurrentTrackId == Song.Online?.id)

				Row(
					Modifier.fillMaxWidth().height(56.dp).HoverRow(IsCurrent) { OnPlay(Tracks, Index) }.padding(horizontal = 8.dp),
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {

					Cover(Song.CoverUrl, 42.dp, 8.dp)
					Column(Modifier.weight(1.4f)) {

						Text(Track.name, color = if (IsCurrent) Accent else LightText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
						Text(Track.artists.joinToString(", ") { it.name }, color = SecondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

					}
					if (IsRoomy) Text(Track.album?.name.orEmpty(), color = SecondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))

					Row(Modifier.width(44.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {

						if (Song.Local != null) Icon(Icons.Rounded.Computer, stringResource(Res.string.merged_filter_local), tint = SecondaryText, modifier = Modifier.size(16.dp))
						if (Song.Online != null) Icon(Icons.Rounded.Cloud, stringResource(Res.string.merged_filter_online), tint = SecondaryText, modifier = Modifier.size(16.dp))

					}
					Text(formatMinSec(Track.durationMs / 60_000L, Track.durationMs / 1000L % 60), color = SecondaryText, fontSize = 13.sp)
					IconButton({ MenuTrack = Track }, Modifier.size(32.dp)) { Icon(Icons.Rounded.MoreHoriz, stringResource(Res.string.shell_more), tint = SecondaryText) }

				}

			}
		}

	}

	MenuTrack?.let { Track ->
		TrackOptionsMenuBottomSheet(
			track = Track,
			spotifyRepo = Repo,
			onDismiss = { MenuTrack = null },
			onAddToQueue = { OnQueue(Track) },
			onGoToQueue = OnGoToQueue,
			onGoToAlbum = OnAlbum,
			onGoToArtist = OnArtist,
			onGoToRadio = OnRadio?.let { Open -> { Open(Track.id.orEmpty(), Track.name) } },
			onRemoveFromPlaylist = null,
		)
	}

}

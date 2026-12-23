package com.sahur.app.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.bridge.ArtistAbout
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.TrackRef
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.EmptyNote
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.Line
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.formatCount
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.QueueBottomSheet
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun QueueRow(Song: FullTrack, IsCurrent: Boolean, modifier: Modifier = Modifier, OnRemove: (() -> Unit)?, OnClick: () -> Unit) {

	Row(modifier.fillMaxWidth().height(52.dp).Press(OnClick = OnClick).padding(horizontal = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

		Art(Song.effectiveCoverUrl(), Modifier.size(38.dp))
		Column(Modifier.weight(1f)) {

			Text(Song.name, color = if (IsCurrent) Accent else LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
			Text(Song.artists.joinToString(", ") { it.name }, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

		}
		if (OnRemove == null) Text(formatMinSec(Song.durationMs / 60_000L, Song.durationMs / 1000L % 60), color = FaintText, style = Type.Meta)
		else IconAction(Glyphs.Close, stringResource(Res.string.shell_remove), Side = 28.dp, Glyph = 14.dp, OnClick = OnRemove)

	}

}

@Composable
fun QueueList(Player: PlayerController, modifier: Modifier = Modifier) {

	val State = Player.state.collectAsState()
	val Queue by remember { derivedStateOf { State.value.queue } }
	val Position by remember { derivedStateOf { Player.currentQueuePosition(State.value).coerceAtLeast(0) } }
	val Upcoming = remember(Queue, Position) { Queue.withIndex().drop(Position + 1) }
	var IsFull by remember { mutableStateOf(false) }

	val ListState = rememberLazyListState()
	val Order = rememberReorderableLazyListState(ListState) { From, To ->

		val Start = (From.key as? String)?.substringBefore('|')?.toIntOrNull() ?: return@rememberReorderableLazyListState
		val End = (To.key as? String)?.substringBefore('|')?.toIntOrNull() ?: return@rememberReorderableLazyListState
		Player.moveQueueItem(Start, End)

	}

	if (IsFull) QueueBottomSheet(State.value, Player) { IsFull = false }

	Column(modifier) {

		Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {

			Text(if (Upcoming.isEmpty()) stringResource(Res.string.shell_up_next) else stringResource(Res.string.panel_queue_left, Upcoming.size), color = FaintText, style = Type.Micro, modifier = Modifier.weight(1f))
			if (Upcoming.isNotEmpty()) IconAction(Glyphs.DeleteSweep, stringResource(Res.string.panel_queue_clear), Side = 30.dp, Glyph = IconSize.Small) { Upcoming.asReversed().forEach { Player.removeFromQueue(it.index) } }
			IconAction(Glyphs.Save, stringResource(Res.string.panel_queue_saved), Side = 30.dp, Glyph = IconSize.Small) { IsFull = true }

		}
		if (Upcoming.isEmpty()) {
			EmptyNote(stringResource(Res.string.panel_queue_end), stringResource(Res.string.panel_queue_end_detail), Symbol = Glyphs.QueueMusic)
			return@Column
		}

		LazyColumn(Modifier.weight(1f), ListState, PaddingValues(bottom = 12.dp)) {
			itemsIndexed(Upcoming, key = { _, Item -> "${Item.index}|${Item.value.id}" }) { _, Item ->
				ReorderableItem(Order, "${Item.index}|${Item.value.id}") {
					QueueRow(Item.value, false, Modifier.longPressDraggableHandle(), { Player.removeFromQueue(Item.index) }) { Item.value.id?.let { Id -> Player.playSpecificTrackInQueue(Id, queueIndex = Item.index) } }
				}
			}
		}

	}

}

@Composable
fun SidePanel(Host: ShellHost, OnMenu: (FullTrack) -> Unit) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val Current = Song

	Column(Modifier.fillMaxSize().padding(start = 6.dp, end = 12.dp, top = 12.dp)) {

		Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {

			Segments(
				listOf("now" to stringResource(Res.string.panel_now), "queue" to stringResource(Res.string.panel_queue), "lyrics" to stringResource(Res.string.panel_lyrics)),
				ShellState.PanelView, Modifier.weight(1f),
			) { ShellState.PanelView = it }
			IconAction(Glyphs.Close, stringResource(Res.string.shell_close), Side = 30.dp, Glyph = IconSize.Small) { ShellState.ShowPanel(false) }

		}

		if (Current == null) {
			EmptyNote(stringResource(Res.string.panel_idle), stringResource(Res.string.panel_idle_detail))
			return@Column
		}

		AnimatedContent(ShellState.PanelView, Modifier.weight(1f).padding(top = 8.dp), transitionSpec = { fadeIn(Motion.Normal()) togetherWith fadeOut(Motion.Fast()) }) { View ->
			when (View) {
				"queue" -> QueueList(Player, Modifier.fillMaxSize())
				"lyrics" -> LyricsHost(Player, Current, Modifier.fillMaxSize().padding(horizontal = 8.dp))
				else -> NowView(Host, Current, OnMenu)
			}
		}

	}

}

@Composable
private fun NowView(Host: ShellHost, Song: FullTrack, OnMenu: (FullTrack) -> Unit) {

	val State = Host.player.state.collectAsState()
	val Next by remember { derivedStateOf { State.value.queue.drop(Host.player.currentQueuePosition(State.value) + 1).take(3) } }
	val IsLocal by remember { derivedStateOf { State.value.isLocalSource || TrackRef.isLocal(State.value.currentTrack?.id) } }
	val Artist = Song.artists.firstOrNull()
	val ArtistId = Artist?.id?.takeIf { it.isNotBlank() && !it.startsWith("local_artist:") && TrackRef.parse(Song.id) is TrackRef.Spotify }
	var About by remember(ArtistId) { mutableStateOf<ArtistAbout?>(null) }
	var IsLong by remember(ArtistId) { mutableStateOf(false) }

	LaunchedEffect(ArtistId) { if (ArtistId != null) About = runCatching { Host.spotifyRepo.getArtistAbout(ArtistId) }.getOrNull() }

	Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {

		AnimatedContent(Song.effectiveCoverUrl(), transitionSpec = { fadeIn(Motion.Slow()) togetherWith fadeOut(Motion.Slow()) }) { Url ->
			Art(Url, Modifier.fillMaxWidth().aspectRatio(1f).Fade { Song.id?.let { Host.navigate(Screen.TrackDetail(it)) } })
		}

		Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Top) {

			Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {

				Text(Song.name, color = LightText, style = Type.Title, maxLines = 2, overflow = TextOverflow.Ellipsis)
				Text(Song.artists.joinToString(", ") { it.name }, color = SecondaryText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.Fade { Artist?.id?.takeIf { it.isNotBlank() }?.let { Host.navigate(Screen.ArtistDetail(it)) } })

			}
			IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 30.dp) { OnMenu(Song) }

		}

		Song.album?.takeIf { it.name.isNotBlank() }?.let { Album ->
			Row(Modifier.fillMaxWidth().padding(top = 12.dp).Press { if (Album.id.isNotBlank()) Host.navigate(Screen.AlbumDetail(Album.id, Album.name, Album.images)) }.padding(vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

				Icon(Glyphs.Album, null, tint = FaintText, modifier = Modifier.size(IconSize.Small))
				Text(listOfNotNull(Album.name, Album.releaseDate?.take(4)).joinToString("  ·  "), color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

			}
		}
		Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

			Icon(if (IsLocal) Glyphs.Computer else Glyphs.Cloud, null, tint = FaintText, modifier = Modifier.size(IconSize.Small))
			Text(stringResource(if (IsLocal) Res.string.panel_from_device else Res.string.panel_from_online), color = SecondaryText, style = Type.Meta)

		}

		if (Next.isNotEmpty()) {

			Line(Modifier.padding(vertical = 12.dp))
			Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {

				Text(stringResource(Res.string.shell_up_next), color = LightText, style = Type.Heading, modifier = Modifier.weight(1f))
				Text(stringResource(Res.string.panel_queue), color = SecondaryText, style = Type.Strong, modifier = Modifier.Press { ShellState.PanelView = "queue" }.padding(horizontal = 8.dp, vertical = 4.dp))

			}
			Next.forEachIndexed { Index, Item ->
				QueueRow(Item, false, OnRemove = null) { Item.id?.let { Id -> Host.player.playSpecificTrackInQueue(Id, queueIndex = Host.player.currentQueuePosition(State.value) + 1 + Index) } }
			}

		}

		val Siblings = remember(Song.id, Next.isEmpty()) {
			if (Next.isNotEmpty() || Song.album?.id.isNullOrBlank()) emptyList() else Host.spotifyRepo.localTracks.filter { it.album?.id == Song.album?.id && it.id != Song.id }.take(6)
		}
		if (Siblings.isNotEmpty()) {

			Line(Modifier.padding(vertical = 12.dp))
			Text(stringResource(Res.string.panel_same_album), color = LightText, style = Type.Heading, modifier = Modifier.padding(bottom = 4.dp))
			Siblings.forEach { Item -> QueueRow(Item, false, OnRemove = null) { Host.player.loadAndPlay(Item) } }

		}

		val Biography = About?.biography.orEmpty()
		if (Biography.isNotBlank()) {

			Line(Modifier.padding(vertical = 12.dp))
			Text(stringResource(Res.string.panel_about, Artist?.name.orEmpty()), color = LightText, style = Type.Heading)
			About?.monthlyListeners?.let { Text(stringResource(Res.string.panel_listeners, formatCount(it)), color = FaintText, style = Type.Meta, modifier = Modifier.padding(top = 2.dp)) }
			Text(
				Biography, color = SecondaryText, style = Type.Meta, maxLines = if (IsLong) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis,
				modifier = Modifier.padding(top = 8.dp).Fade { IsLong = !IsLong },
			)

		}
		Box(Modifier.height(24.dp))

	}

}

package com.sahur.app.ui.shell

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Track
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.MyDevicesDialog
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun SeekLine(Player: PlayerController, modifier: Modifier = Modifier) {

	val State = Player.state.collectAsState()
	val Quarter by remember { derivedStateOf { State.value.positionMs / 500 } }
	val Length by remember { derivedStateOf { State.value.durationMs } }
	var Aim by remember { mutableStateOf<Float?>(null) }

	Box(modifier) {

		Track(if (Length > 0) Quarter * 500f / Length else 0f, Modifier.fillMaxWidth(), OnPreview = { Aim = it.takeIf { Value -> Value >= 0f } }) { Player.seekTo((it * Length).toLong()) }
		Aim?.let { Value ->

			val Ms = (Value * Length).toLong()
			androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
				Text(
					formatMinSec(Ms / 60_000, Ms / 1000 % 60), color = LightText, style = Type.Micro,
					modifier = Modifier.offset(x = (maxWidth * Value - 20.dp).coerceIn(4.dp, maxWidth - 48.dp), y = (-26).dp).background(DarkSurfaceVariant, Corner.Control).padding(horizontal = 8.dp, vertical = 4.dp),
				)
			}

		}

	}

}

@Composable
fun PlayTimes(Player: PlayerController, modifier: Modifier = Modifier) {

	val State = Player.state.collectAsState()
	val Seconds by remember { derivedStateOf { State.value.positionMs / 1000 } }
	val Length by remember { derivedStateOf { State.value.durationMs / 1000 } }
	Text("${formatMinSec(Seconds / 60, Seconds % 60)}  /  ${formatMinSec(Length / 60, Length % 60)}", color = FaintText, style = Type.Micro, maxLines = 1, modifier = modifier)

}

@Composable
fun TransportRow(Player: PlayerController, IsLarge: Boolean = false) {

	val State = Player.state.collectAsState()
	val IsPlaying by remember { derivedStateOf { State.value.isPlaying } }
	val IsBusy by remember { derivedStateOf { State.value.isBuffering } }
	val IsShuffle by remember { derivedStateOf { State.value.isShuffle } }
	val IsRepeat by remember { derivedStateOf { State.value.isRepeat } }
	val HasNext by remember { derivedStateOf { Player.currentQueuePosition(State.value) < State.value.queue.lastIndex || State.value.isRepeat } }

	Row(horizontalArrangement = Arrangement.spacedBy(if (IsLarge) 16.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {

		IconAction(Glyphs.Shuffle, stringResource(Res.string.shell_shuffle), Glyph = 18.dp, IsActive = IsShuffle) {

			if (IsShuffle) repeat(2) { Player.cyclePlaybackMode() } else {
				if (IsRepeat) Player.cyclePlaybackMode()
				Player.cyclePlaybackMode()
			}

		}
		IconAction(Glyphs.SkipPrevious, stringResource(Res.string.shell_previous), Tint = LightText, Side = if (IsLarge) 48.dp else 36.dp, Glyph = if (IsLarge) 24.dp else 18.dp) { Player.skipToPrevious() }
		PlayButton(IsPlaying, stringResource(if (IsPlaying) Res.string.shell_pause else Res.string.shell_play), if (IsLarge) 64.dp else 40.dp, IsBusy) { Player.togglePlayPause() }
		IconAction(Glyphs.SkipNext, stringResource(Res.string.shell_next), Tint = LightText, IsEnabled = HasNext, Side = if (IsLarge) 48.dp else 36.dp, Glyph = if (IsLarge) 24.dp else 18.dp) { Player.skipToNext() }
		IconAction(Glyphs.RepeatOne, stringResource(Res.string.shell_repeat), Glyph = 18.dp, IsActive = IsRepeat) {

			if (IsRepeat) Player.cyclePlaybackMode() else {
				if (!IsShuffle) Player.cyclePlaybackMode()
				Player.cyclePlaybackMode()
			}

		}

	}

}

fun ShellHost.OpenSource(Song: FullTrack) {

	val Album = Song.album
	if (Album != null && Album.id.isNotBlank()) return navigate(Screen.AlbumDetail(Album.id, Album.name, Album.images))

	val VideoId = com.sahur.app.bridge.TrackRef.youtubeVideoIdOf(Song.id)
	val YouTubeAlbum = if (VideoId == null) null else ytmRepo.favorites.firstOrNull { it.videoId == VideoId }?.albumId
	if (YouTubeAlbum != null) return navigate(Screen.YtmAlbumDetail(YouTubeAlbum, ""))

	val Context = player.queueContext
	val Id = Context?.id.orEmpty()
	when {
		Id.startsWith("liked:") && ShellState.GoLiked != null -> ShellState.GoLiked?.invoke()
		Id.startsWith("playlist:") -> navigate(Screen.PlaylistDetail(Id.removePrefix("playlist:"), Context?.label.orEmpty(), emptyList()))
		Id.startsWith("album:") -> navigate(Screen.AlbumDetail(Id.removePrefix("album:"), Context?.label.orEmpty(), emptyList()))
		else -> Song.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() && VideoId == null }?.let { navigate(Screen.ArtistDetail(it)) } ?: Song.id?.let { navigate(Screen.TrackDetail(it)) }
	}

}

@Composable
fun NowIdentity(Song: FullTrack, Side: Int, OnOpen: () -> Unit, OnArtist: (String) -> Unit, modifier: Modifier = Modifier, OnTitle: () -> Unit = OnOpen) {

	AnimatedContent(
		Song, modifier, contentKey = { it.id },
		transitionSpec = { (fadeIn(Motion.Normal()) + slideInVertically(Motion.Normal()) { it / 6 }) togetherWith (fadeOut(Motion.Fast()) + slideOutVertically(Motion.Fast()) { -it / 6 }) },
	) { Shown ->
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {

			Art(Shown.effectiveCoverUrl(), Modifier.size(Side.dp).Fade(OnClick = OnOpen))
			Column(Modifier.weight(1f, fill = false)) {

				com.sahur.app.ui.design.LinkText(Shown.name, LightText, Type.Strong, OnClick = OnTitle)
				com.sahur.app.ui.design.Artists(Shown, OnArtist)

			}

		}
	}

}

@Composable
fun PlayerBar(Host: ShellHost, OnMenu: (FullTrack) -> Unit) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val Error by remember { derivedStateOf { State.value.errorMessage.takeIf { _ -> State.value.isError } } }
	val Current = Song ?: return

	val Folder = LocalAppPlatform.current.filesDir
	val Scope = rememberCoroutineScope()
	val Width = windowWidthDp()
	val IsSaved = TrackFavorites.isSaved(Folder, Current)
	var IsDevicesOpen by remember { mutableStateOf(false) }

	if (IsDevicesOpen) MyDevicesDialog { IsDevicesOpen = false }

	Column(Modifier.fillMaxWidth()) {

		SeekLine(Player, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
		Row(Modifier.fillMaxWidth().height(62.dp).padding(start = 16.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {

			Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {

				NowIdentity(Current, 48, { Current.id?.let { Host.navigate(Screen.TrackDetail(it)) } }, { Host.navigate(Screen.ArtistDetail(it)) }, Modifier.weight(1f, fill = false)) { Host.OpenSource(Current) }
				IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 32.dp, Glyph = IconSize.Small, IsActive = IsSaved) { Scope.launch { TrackFavorites.toggle(Folder, Current) } }
				IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 32.dp, Glyph = IconSize.Small) { OnMenu(Current) }

			}

			Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { TransportRow(Player) }

			Row(Modifier.weight(1f), Arrangement.spacedBy(2.dp, Alignment.End), Alignment.CenterVertically) {

				if (Error != null) IconAction(Glyphs.Error, Error.orEmpty(), Tint = com.sahur.app.ui.theme.Accent) { Player.retryCurrentTrack() }
				if (Width >= 900) PlayTimes(Player, Modifier.padding(end = 10.dp))
				IconAction(Glyphs.Subject, stringResource(Res.string.panel_lyrics), Glyph = 18.dp, IsActive = ShellState.IsPanelShown && ShellState.PanelView == "lyrics") { ShellState.TogglePanel("lyrics") }
				IconAction(Glyphs.QueueMusic, stringResource(Res.string.panel_queue), Glyph = 18.dp, IsActive = ShellState.IsPanelShown && ShellState.PanelView == "queue") { ShellState.TogglePanel("queue") }
				if (Width >= 1000) IconAction(Glyphs.Devices, stringResource(Res.string.my_devices), Glyph = 18.dp) { IsDevicesOpen = true }

				val Level = Player.Volume?.collectAsState()?.value
				if (Level != null && Width >= 820) {

					Row(Modifier.pointerInput(Player) {
						awaitPointerEventScope {
							while (true) {

								val Event = awaitPointerEvent()
								if (Event.type != PointerEventType.Scroll) continue
								val Step = Event.changes.firstOrNull()?.scrollDelta?.y ?: continue
								Player.SetVolume(((Player.Volume?.value ?: 1f) - Step * .05f).coerceIn(0f, 1f))
								Event.changes.forEach { it.consume() }

							}
						}
					}, verticalAlignment = Alignment.CenterVertically) {

						IconAction(
							when {
								Level <= 0f -> Glyphs.VolumeOff
								Level < .5f -> Glyphs.VolumeDown
								else -> Glyphs.VolumeUp
							},
							stringResource(Res.string.shell_volume), Glyph = 18.dp,
						) { ShellState.ToggleMute() }
						Track(Level, Modifier.width(88.dp).padding(end = 6.dp), OnPreview = { if (it >= 0f) Player.SetVolume(it) }) { Player.SetVolume(it) }

					}

				}
				if (ShellState.CanFloat && Width >= 1000) IconAction(Glyphs.Float, stringResource(Res.string.shell_float), Glyph = 18.dp) { ShellState.IsFloating = true }
				IconAction(Glyphs.ViewSidebar, stringResource(Res.string.shell_panel), Glyph = 18.dp, IsActive = ShellState.IsPanelShown && ShellState.PanelView == "now") { ShellState.TogglePanel("now") }

			}

		}

	}

}

@Composable
fun CompactPlayer(Host: ShellHost) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val IsPlaying by remember { derivedStateOf { State.value.isPlaying } }
	val IsBusy by remember { derivedStateOf { State.value.isBuffering } }
	val Done by remember { derivedStateOf { if (State.value.durationMs > 0) State.value.positionMs / 500 * 500f / State.value.durationMs else 0f } }
	val Current = Song ?: return
	val Folder = LocalAppPlatform.current.filesDir
	val Scope = rememberCoroutineScope()
	val IsSaved = TrackFavorites.isSaved(Folder, Current)
	val Slide = remember { androidx.compose.animation.core.Animatable(0f) }
	val Tone = com.sahur.app.ui.theme.Appearance.CoverAccent?.copy(alpha = .34f)?.compositeOver(DarkSurfaceVariant) ?: DarkSurfaceVariant
	val Fill by androidx.compose.animation.animateColorAsState(Tone, Motion.Slow())
	val Ink = LightText

	fun Open() {
		Current.id?.let { Host.navigate(Screen.TrackDetail(it)) }
	}

	Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(com.sahur.app.ui.theme.AppShape(10.dp)).background(Fill).pointerInput(Player) {

		var Drag = androidx.compose.ui.geometry.Offset.Zero
		detectDragGestures(
			onDragStart = { Drag = androidx.compose.ui.geometry.Offset.Zero },
			onDragEnd = {
				Scope.launch {

					if (-Drag.y > 36.dp.toPx() && -Drag.y > kotlin.math.abs(Drag.x)) Open()
					if (kotlin.math.abs(Slide.value) > 72.dp.toPx()) {

						val IsNext = Slide.value < 0
						Slide.animateTo(if (IsNext) -size.width * .6f else size.width * .6f, Motion.Fast())
						if (IsNext) Player.skipToNext() else Player.skipToPrevious()
						Slide.snapTo(if (IsNext) size.width * .4f else size.width * -.4f)

					}
					Slide.animateTo(0f, Motion.Normal())

				}
			},
			onDragCancel = { Scope.launch { Slide.animateTo(0f, Motion.Normal()) } },
		) { Change, Amount ->

			Change.consume()
			Drag += Amount
			if (kotlin.math.abs(Drag.x) > kotlin.math.abs(Drag.y)) Scope.launch { Slide.snapTo(Slide.value + Amount.x) }

		}

	}) {

		Row(Modifier.fillMaxWidth().height(58.dp).padding(start = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {

			Box(Modifier.weight(1f).graphicsLayer {

				translationX = Slide.value
				alpha = 1f - (kotlin.math.abs(Slide.value) / 160.dp.toPx()).coerceIn(0f, 1f)

			}) { NowIdentity(Current, 42, ::Open, { Open() }) }
			IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 44.dp, Glyph = 22.dp, IsActive = IsSaved, Tint = Ink) { Scope.launch { TrackFavorites.toggle(Folder, Current) } }
			if (IsBusy) Box(Modifier.size(44.dp), Alignment.Center) { androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = Ink, strokeWidth = 2.dp) }
			else IconAction(if (IsPlaying) Glyphs.Pause else Glyphs.PlayArrow, stringResource(if (IsPlaying) Res.string.shell_pause else Res.string.shell_play), Side = 44.dp, Glyph = 24.dp, Tint = Ink) { Player.togglePlayPause() }

		}
		Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).drawBehind {

			drawRoundRect(Ink.copy(alpha = .22f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
			drawRoundRect(Ink, size = size.copy(width = size.width * Done), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))

		})

	}

}

package com.sahur.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Artists
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.LinkText
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.LyricsHost
import com.sahur.app.ui.shell.OpenSource
import com.sahur.app.ui.shell.QueueList
import com.sahur.app.ui.shell.SeekLine
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun PhoneStage(Host: ShellHost, IsQueueFirst: Boolean, OnMenu: (FullTrack) -> Unit, OnDetails: () -> Unit) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val Current = Song ?: return
	val IsPlaying by remember { derivedStateOf { State.value.isPlaying } }
	val IsBusy by remember { derivedStateOf { State.value.isBuffering } }
	val IsShuffle by remember { derivedStateOf { State.value.isShuffle } }
	val IsRepeat by remember { derivedStateOf { State.value.isRepeat } }
	val Seconds by remember { derivedStateOf { State.value.positionMs / 1000 } }
	val Length by remember { derivedStateOf { State.value.durationMs / 1000 } }

	val Folder = LocalAppPlatform.current.filesDir
	val Services = LocalAppServices.current
	val Scope = rememberCoroutineScope()
	val Scroll = rememberScrollState()
	val Pull = remember { Animatable(0f) }
	val Slide = remember { Animatable(0f) }

	var View by remember { mutableStateOf(if (IsQueueFirst) "queue" else "none") }
	var IsJamOpen by remember { mutableStateOf(false) }
	var IsDevicesOpen by remember { mutableStateOf(false) }
	val IsSaved = TrackFavorites.isSaved(Folder, Current)
	val Tone = Appearance.CoverAccent.takeIf { Appearance.IsAmbient }?.copy(alpha = .42f)?.compositeOver(DarkBackground) ?: DarkSurfaceHigh
	val Wash by animateColorAsState(Tone, Motion.Slow())

	val Closing = remember {
		object : NestedScrollConnection {

			override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {

				if (Pull.value <= 0f || available.y >= 0f) return Offset.Zero
				Scope.launch { Pull.snapTo((Pull.value + available.y).coerceAtLeast(0f)) }
				return available

			}

			override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {

				if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
				Scope.launch { Pull.snapTo(Pull.value + available.y) }
				return available

			}

			override suspend fun onPreFling(available: Velocity): Velocity {

				if (Pull.value <= 0f) return Velocity.Zero
				if (Pull.value > 320f || available.y > 1400f) Host.back() else Pull.animateTo(0f, Motion.Normal())
				return available

			}

		}
	}

	if (IsJamOpen) Services.JamDialog { IsJamOpen = false }
	if (IsDevicesOpen) MyDevicesDialog { IsDevicesOpen = false }
	com.sahur.app.ui.PlatformBackHandler(View != "none") { View = "none" }

	BoxWithConstraints(Modifier.fillMaxSize().nestedScroll(Closing).graphicsLayer {

		translationY = Pull.value
		alpha = 1f - (Pull.value / size.height.coerceAtLeast(1f)) * .5f

	}.background(DarkBackground).background(Brush.verticalGradient(listOf(Wash, DarkBackground))).statusBarsPadding().navigationBarsPadding()) {

		val Tall = maxHeight
		AnimatedContent(View, Modifier.fillMaxSize(), transitionSpec = { fadeIn(Motion.Normal()) togetherWith fadeOut(Motion.Fast()) }) { Shown ->
			Column(Modifier.fillMaxSize().then(if (Shown == "none") Modifier.verticalScroll(Scroll) else Modifier)) {

				Column((if (Shown == "none") Modifier.height(Tall) else Modifier.weight(1f)).fillMaxWidth().padding(horizontal = 24.dp)) {

					Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {

						IconAction(Glyphs.KeyboardArrowDown, stringResource(Res.string.shell_close), Modifier.graphicsLayer { translationX = -10.dp.toPx() }, Side = 44.dp, Glyph = 24.dp, Tint = LightText) { if (View == "none") Host.back() else View = "none" }
						Text(
							Player.queueContext?.label?.ifBlank { null } ?: Current.album?.name.orEmpty(), color = LightText, style = Type.Strong, maxLines = 1,
							overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
						)
						IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Modifier.graphicsLayer { translationX = 10.dp.toPx() }, Side = 44.dp, Glyph = 22.dp, Tint = LightText) { OnMenu(Current) }

					}

					if (Shown != "none") {

						Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp)) {
							if (Shown == "queue") QueueList(Player, Modifier.fillMaxSize()) else LyricsHost(Player, Current, Modifier.fillMaxSize())
						}
						return@Column

					}

					BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) {

						val Side = minOf(maxWidth, maxHeight)
						Art(Current.effectiveCoverUrl(), Modifier.size(Side).graphicsLayer {

							translationX = Slide.value
							rotationZ = Slide.value / size.width.coerceAtLeast(1f) * 4f
							alpha = 1f - (abs(Slide.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, .8f)

						}.pointerInput(Player) {
							detectHorizontalDragGestures(
								onDragEnd = {
									Scope.launch {

										val Distance = Slide.value
										if (abs(Distance) < size.width * .22f) return@launch run { Slide.animateTo(0f, Motion.Pop()) }

										Slide.animateTo(if (Distance < 0) -size.width.toFloat() else size.width.toFloat(), Motion.Fast())
										if (Distance < 0) Player.skipToNext() else Player.skipToPrevious()
										Slide.snapTo(if (Distance < 0) size.width * .5f else size.width * -.5f)
										Slide.animateTo(0f, Motion.Normal())

									}
								},
								onDragCancel = { Scope.launch { Slide.animateTo(0f, Motion.Pop()) } },
							) { Change, Amount ->

								Change.consume()
								Scope.launch { Slide.snapTo(Slide.value + Amount) }

							}
						})

					}

					Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

						Column(Modifier.weight(1f)) {

							LinkText(Current.name, LightText, Type.Title) { Host.OpenSource(Current) }
							Artists(Current, { Host.navigate(Screen.ArtistDetail(it)) }, Style = Type.Body)

						}
						IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Modifier.graphicsLayer { translationX = 10.dp.toPx() }, Side = 44.dp, Glyph = 24.dp, IsActive = IsSaved) { Scope.launch { TrackFavorites.toggle(Folder, Current) } }

					}

					SeekLine(Player, Modifier.fillMaxWidth().padding(top = 10.dp))
					Row(Modifier.fillMaxWidth()) {

						Text(formatMinSec(Seconds / 60, Seconds % 60), color = SecondaryText, style = Type.Micro)
						Spacer(Modifier.weight(1f))
						Text(formatMinSec(Length / 60, Length % 60), color = SecondaryText, style = Type.Micro)

					}

					Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {

						IconAction(Glyphs.Shuffle, stringResource(Res.string.shell_shuffle), Modifier.graphicsLayer { translationX = -10.dp.toPx() }, Side = 48.dp, Glyph = 22.dp, IsActive = IsShuffle) {

							if (IsShuffle) repeat(2) { Player.cyclePlaybackMode() } else {
								if (IsRepeat) Player.cyclePlaybackMode()
								Player.cyclePlaybackMode()
							}

						}
						IconAction(Glyphs.SkipPrevious, stringResource(Res.string.shell_previous), Side = 56.dp, Glyph = 32.dp, Tint = LightText) { Player.skipToPrevious() }
						PlayButton(IsPlaying, stringResource(if (IsPlaying) Res.string.shell_pause else Res.string.shell_play), 68.dp, IsBusy) { Player.togglePlayPause() }
						IconAction(Glyphs.SkipNext, stringResource(Res.string.shell_next), Side = 56.dp, Glyph = 32.dp, Tint = LightText) { Player.skipToNext() }
						IconAction(Glyphs.RepeatOne, stringResource(Res.string.shell_repeat), Modifier.graphicsLayer { translationX = 10.dp.toPx() }, Side = 48.dp, Glyph = 22.dp, IsActive = IsRepeat) {

							if (IsRepeat) Player.cyclePlaybackMode() else {
								if (!IsShuffle) Player.cyclePlaybackMode()
								Player.cyclePlaybackMode()
							}

						}

					}

					Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {

						IconAction(Glyphs.Devices, stringResource(Res.string.my_devices), Modifier.graphicsLayer { translationX = -10.dp.toPx() }, Side = 44.dp, Glyph = 19.dp) { IsDevicesOpen = true }
						Spacer(Modifier.weight(1f))
						IconAction(Glyphs.Groups, stringResource(Res.string.jam_title), Side = 44.dp, Glyph = 19.dp, IsActive = Services.inJam()) { IsJamOpen = true }
						IconAction(Glyphs.Equalizer, stringResource(Res.string.stage_details), Side = 44.dp, Glyph = 19.dp, OnClick = OnDetails)
						IconAction(Glyphs.QueueMusic, stringResource(Res.string.panel_queue), Modifier.graphicsLayer { translationX = 10.dp.toPx() }, Side = 44.dp, Glyph = 20.dp) { View = "queue" }

					}

				}

				if (Shown == "none") Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp).height(330.dp).clip(AppShape(16.dp)).background(Wash)) {

					Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(10.dp)) {

						Text(stringResource(Res.string.panel_lyrics), color = LightText, style = Type.Strong)
						LyricsHost(Player, Current, Modifier.weight(1f).fillMaxWidth())

					}
					Box(Modifier.fillMaxSize().Press(AppShape(16.dp)) { View = "lyrics" })

				}

			}
		}

	}

}

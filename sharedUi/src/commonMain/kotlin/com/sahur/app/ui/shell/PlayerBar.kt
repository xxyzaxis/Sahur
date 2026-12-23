package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.Screen
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun TrackSlider(Value: Float, modifier: Modifier = Modifier, OnPreview: (Float) -> Unit = {}, OnCommit: (Float) -> Unit) {

	var Dragged by remember { mutableStateOf<Float?>(null) }
	val Commit by rememberUpdatedState(OnCommit)
	val Preview by rememberUpdatedState(OnPreview)
	val Fill = Accent
	val Track = DarkSurfaceVariant
	val Shown = (Dragged ?: Value).coerceIn(0f, 1f)

	Box(
		modifier.height(20.dp)
			.pointerInput(Unit) { detectTapGestures { Commit((it.x / size.width).coerceIn(0f, 1f)) } }
			.pointerInput(Unit) {
				detectDragGestures(
					onDragStart = { Dragged = (it.x / size.width).coerceIn(0f, 1f) },
					onDragEnd = {
						Dragged?.let { Commit(it) }
						Dragged = null
					},
					onDragCancel = { Dragged = null },
				) { Change, _ ->
					Dragged = (Change.position.x / size.width).coerceIn(0f, 1f).also { Preview(it) }
				}
			}
			.drawBehind {

				val Thick = 5.dp.toPx()
				val Top = (size.height - Thick) / 2
				val Knob = 6.dp.toPx()

				drawRoundRect(Track, Offset(0f, Top), Size(size.width, Thick), CornerRadius(Thick / 2))
				drawRoundRect(Fill, Offset(0f, Top), Size(size.width * Shown, Thick), CornerRadius(Thick / 2))
				drawCircle(Color.White, Knob, Offset((size.width * Shown).coerceIn(Knob, size.width - Knob), size.height / 2))

			}
	)

}

@Composable
private fun SeekRow(Player: PlayerController, modifier: Modifier) {

	val State = Player.state.collectAsState()
	val Seconds by remember { derivedStateOf { State.value.positionMs / 1000 } }
	val Length by remember { derivedStateOf { State.value.durationMs / 1000 } }

	Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {

		Text(formatMinSec(Seconds / 60, Seconds % 60), color = SecondaryText, fontSize = 12.sp, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
		TrackSlider(if (Length > 0) Seconds.toFloat() / Length else 0f, Modifier.weight(1f)) { Player.seekTo((it * Length * 1000).toLong()) }
		Text(formatMinSec(Length / 60, Length % 60), color = SecondaryText, fontSize = 12.sp, modifier = Modifier.width(40.dp))

	}

}

@Composable
fun PlayerBar(Host: ShellHost) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Track by remember { derivedStateOf { State.value.currentTrack } }
	val IsPlaying by remember { derivedStateOf { State.value.isPlaying } }
	val IsBuffering by remember { derivedStateOf { State.value.isBuffering } }
	val IsShuffle by remember { derivedStateOf { State.value.isShuffle } }
	val IsRepeat by remember { derivedStateOf { State.value.isRepeat } }

	val Current = Track ?: return
	val Folder = LocalAppPlatform.current.filesDir
	val Scope = rememberCoroutineScope()
	val IsRoomy = windowWidthDp() >= 1060

	Row(
		Modifier.fillMaxWidth().height(84.dp).clip(AppShape(20.dp)).background(DarkSurface.copy(alpha = .86f)).padding(horizontal = 14.dp),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {

		Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {

			Cover(Current.effectiveCoverUrl(), 56.dp, 12.dp, Modifier.clickable { Current.id?.let { Host.navigate(Screen.TrackDetail(it)) } })
			Column(Modifier.weight(1f, fill = false)) {

				Text(Current.name, color = LightText, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
				Text(Current.artists.joinToString(", ") { it.name }, color = SecondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

			}

			val IsSaved = TrackFavorites.isSaved(Folder, Current)
			IconButton({ Scope.launch { TrackFavorites.toggle(Folder, Current) } }) {
				Icon(if (IsSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(Res.string.shell_like), tint = if (IsSaved) Accent else SecondaryText, modifier = Modifier.size(20.dp))
			}

		}

		Column(Modifier.weight(1.5f).widthIn(max = 640.dp), horizontalAlignment = Alignment.CenterHorizontally) {

			Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {

				IconButton({ Player.skipToPrevious() }, Modifier.size(38.dp)) { Icon(Icons.Rounded.SkipPrevious, stringResource(Res.string.shell_previous), tint = LightText) }
				Box(Modifier.size(42.dp).clip(AppShape(14.dp)).background(Accent).clickable { Player.togglePlayPause() }, contentAlignment = Alignment.Center) {

					if (IsBuffering && Appearance.IsMoving) CircularProgressIndicator(Modifier.size(20.dp), color = Color(0xFF101216), strokeWidth = 2.dp)
					else Icon(if (IsPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (IsPlaying) Res.string.shell_pause else Res.string.shell_play), tint = Color(0xFF101216), modifier = Modifier.size(26.dp))

				}
				IconButton({ Player.skipToNext() }, Modifier.size(38.dp)) { Icon(Icons.Rounded.SkipNext, stringResource(Res.string.shell_next), tint = LightText) }
				IconButton({ Player.cyclePlaybackMode() }, Modifier.size(38.dp)) {
					Icon(
						when {
							IsShuffle -> Icons.Rounded.Shuffle
							IsRepeat -> Icons.Rounded.RepeatOne
							else -> Icons.Rounded.Repeat
						},
						stringResource(Res.string.shell_mode), tint = if (IsShuffle || IsRepeat) Accent else SecondaryText, modifier = Modifier.size(20.dp),
					)
				}

			}
			SeekRow(Player, Modifier.fillMaxWidth())

		}

		Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {

			val Level = Player.Volume?.collectAsState()?.value
			if (Level != null && IsRoomy) {

				var LastLevel by remember { mutableStateOf(1f) }
				IconButton({

					if (Level > 0f) LastLevel = Level
					Player.SetVolume(if (Level > 0f) 0f else LastLevel)

				}, Modifier.size(36.dp)) {
					Icon(
						when {
							Level <= 0f -> Icons.AutoMirrored.Rounded.VolumeOff
							Level < .5f -> Icons.AutoMirrored.Rounded.VolumeDown
							else -> Icons.AutoMirrored.Rounded.VolumeUp
						},
						stringResource(Res.string.shell_volume), tint = SecondaryText, modifier = Modifier.size(20.dp),
					)
				}
				TrackSlider(Level, Modifier.width(110.dp), OnPreview = { Player.SetVolume(it) }) { Player.SetVolume(it) }

			}
			IconButton({ Appearance.SetPanelOpen(!Appearance.IsPanelOpen) }, Modifier.size(38.dp)) {
				Icon(Icons.Rounded.ViewSidebar, stringResource(Res.string.shell_panel), tint = if (Appearance.IsPanelOpen) Accent else SecondaryText, modifier = Modifier.size(20.dp))
			}
			IconButton({ Current.id?.let { Host.navigate(Screen.TrackDetail(it)) } }, Modifier.size(38.dp)) {
				Icon(Icons.Rounded.OpenInFull, stringResource(Res.string.shell_full_player), tint = SecondaryText, modifier = Modifier.size(18.dp))
			}

		}

	}

}

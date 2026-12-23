package com.sahur.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.Segments
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.LyricsHost
import com.sahur.app.ui.shell.PlayTimes
import com.sahur.app.ui.shell.QueueList
import com.sahur.app.ui.shell.SeekLine
import com.sahur.app.ui.shell.TransportRow
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun StageScreen(Host: ShellHost, IsQueueFirst: Boolean, OnMenu: (FullTrack) -> Unit, OnDetails: () -> Unit) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val Current = Song ?: return
	val Folder = LocalAppPlatform.current.filesDir
	val Services = LocalAppServices.current
	val Scope = rememberCoroutineScope()

	val View = com.sahur.app.ui.shell.ShellState.StageView
	androidx.compose.runtime.LaunchedEffect(Unit) { if (IsQueueFirst) com.sahur.app.ui.shell.ShellState.StageView = "queue" }
	var IsJamOpen by remember { mutableStateOf(false) }
	var IsDevicesOpen by remember { mutableStateOf(false) }
	val IsSaved = TrackFavorites.isSaved(Folder, Current)
	val Wash by animateColorAsState((Appearance.CoverAccent ?: Color.Transparent).copy(alpha = if (Appearance.CoverAccent != null && Appearance.IsAmbient) .20f else 0f), Motion.Slow())

	if (IsJamOpen) Services.JamDialog { IsJamOpen = false }
	if (IsDevicesOpen) MyDevicesDialog { IsDevicesOpen = false }

	Column(Modifier.fillMaxSize().background(DarkBackground).background(Brush.verticalGradient(listOf(Wash, Color.Transparent))).padding(horizontal = 24.dp, vertical = 12.dp)) {

		Row(Modifier.fillMaxWidth().height(44.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

			IconAction(Glyphs.KeyboardArrowDown, stringResource(Res.string.shell_close), Glyph = 22.dp, Tint = LightText) { Host.back() }
			Text(Player.queueContext?.label.orEmpty(), color = SecondaryText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
			Segments(listOf("none" to stringResource(Res.string.stage_cover), "lyrics" to stringResource(Res.string.panel_lyrics), "queue" to stringResource(Res.string.panel_queue)), View) { com.sahur.app.ui.shell.ShellState.StageView = it }
			IconAction(Glyphs.Groups, stringResource(Res.string.jam_title), Glyph = 18.dp, IsActive = Services.inJam()) { IsJamOpen = true }
			IconAction(Glyphs.Devices, stringResource(Res.string.my_devices), Glyph = 18.dp) { IsDevicesOpen = true }
			IconAction(Glyphs.Equalizer, stringResource(Res.string.stage_details), Glyph = 18.dp, OnClick = OnDetails)

		}

		BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {

			val Side = minOf(maxHeight - 190.dp, (if (View == "none") maxWidth else maxWidth * .46f), 640.dp).coerceAtLeast(160.dp)

			Row(Modifier.fillMaxSize(), Arrangement.spacedBy(56.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {

				Column(Modifier.width(Side), Arrangement.spacedBy(4.dp)) {

					AnimatedContent(Current.effectiveCoverUrl(), transitionSpec = { fadeIn(Motion.Slow()) togetherWith fadeOut(Motion.Slow()) }) { Url -> Art(Url, Modifier.size(Side)) }
					Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {

						Column(Modifier.weight(1f)) {

							Text(Current.name, color = LightText, style = Type.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
							Text(
								Current.artists.joinToString(", ") { it.name }, color = SecondaryText, style = Type.Heading, maxLines = 1, overflow = TextOverflow.Ellipsis,
								modifier = Modifier.Fade { Current.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }?.let { Host.navigate(Screen.ArtistDetail(it)) } },
							)

						}
						IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), IsActive = IsSaved) { Scope.launch { TrackFavorites.toggle(Folder, Current) } }
						IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more)) { OnMenu(Current) }

					}
					SeekLine(Player, Modifier.fillMaxWidth().padding(top = 8.dp))
					Box(Modifier.fillMaxWidth().height(68.dp)) {

						PlayTimes(Player, Modifier.align(Alignment.TopStart))
						Box(Modifier.align(Alignment.Center)) { TransportRow(Player, true) }

					}

				}

				if (View != "none") AnimatedContent(View, Modifier.weight(1f, fill = false).width(620.dp).fillMaxHeight().padding(vertical = 20.dp), transitionSpec = { fadeIn(Motion.Normal()) togetherWith fadeOut(Motion.Fast()) }) { Shown ->
					if (Shown == "queue") QueueList(Player, Modifier.fillMaxSize()) else LyricsHost(Player, Current, Modifier.fillMaxSize())
				}

			}

		}

	}

}

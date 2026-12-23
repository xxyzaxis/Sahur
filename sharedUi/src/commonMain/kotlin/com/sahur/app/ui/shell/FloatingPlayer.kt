package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.PlayButton
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.LineColor
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

@Composable
fun FloatingPlayer(Player: PlayerController, OnExpand: () -> Unit) {

	val State = Player.state.collectAsState()
	val Song by remember { derivedStateOf { State.value.currentTrack } }
	val IsPlaying by remember { derivedStateOf { State.value.isPlaying } }
	val IsBusy by remember { derivedStateOf { State.value.isBuffering } }

	Column(Modifier.fillMaxSize().background(DarkBackground).border(1.dp, LineColor)) {

		Row(Modifier.weight(1f).fillMaxWidth().padding(start = 10.dp, end = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

			Art(Song?.effectiveCoverUrl(), Modifier.size(64.dp))
			Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {

				Row(verticalAlignment = Alignment.CenterVertically) {

					Column(Modifier.weight(1f)) {

						Text(Song?.name ?: stringResource(Res.string.panel_idle), color = LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
						Text(Song?.artists?.joinToString(", ") { it.name }.orEmpty(), color = SecondaryText, style = Type.Micro, maxLines = 1, overflow = TextOverflow.Ellipsis)

					}
					IconAction(Glyphs.Expand, stringResource(Res.string.shell_unfloat), Side = 28.dp, Glyph = 14.dp, OnClick = OnExpand)

				}
				Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {

					IconAction(Glyphs.SkipPrevious, stringResource(Res.string.shell_previous), Tint = LightText, Side = 32.dp, Glyph = 15.dp) { Player.skipToPrevious() }
					PlayButton(IsPlaying, stringResource(if (IsPlaying) Res.string.shell_pause else Res.string.shell_play), 32.dp, IsBusy) { Player.togglePlayPause() }
					IconAction(Glyphs.SkipNext, stringResource(Res.string.shell_next), Tint = LightText, Side = 32.dp, Glyph = 15.dp) { Player.skipToNext() }
					Box(Modifier.weight(1f))
					PlayTimes(Player, Modifier.padding(end = 8.dp))

				}

			}

		}
		SeekLine(Player, Modifier.fillMaxWidth().padding(horizontal = 10.dp))

	}

}

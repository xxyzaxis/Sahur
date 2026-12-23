package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.Screen
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

@Composable
fun SidePanel(Host: ShellHost) {

	val Player = Host.player
	val State = Player.state.collectAsState()
	val Track by remember { derivedStateOf { State.value.currentTrack } }
	val Queue by remember { derivedStateOf { State.value.queue } }
	val Position by remember { derivedStateOf { Player.currentQueuePosition(State.value) } }
	val Current = Track ?: return

	Column(Modifier.width(300.dp).fillMaxHeight().clip(AppShape(20.dp)).background(DarkSurface.copy(alpha = .62f)).padding(12.dp)) {

		BoxWithConstraints(Modifier.fillMaxWidth()) {
			Cover(Current.effectiveCoverUrl(), maxWidth, 16.dp)
		}
		Column(Modifier.fillMaxWidth().padding(top = 12.dp).HoverRow { Current.id?.let { Host.navigate(Screen.TrackDetail(it)) } }.padding(6.dp)) {

			Text(Current.name, color = LightText, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Text(Current.artists.joinToString(", ") { it.name }, color = SecondaryText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

		}

		Text(stringResource(Res.string.shell_up_next), color = SecondaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 6.dp))

		val Upcoming = Queue.drop(Position + 1).take(100)
		if (Upcoming.isEmpty()) {
			Text(stringResource(Res.string.shell_queue_empty), color = SecondaryText.copy(alpha = .8f), fontSize = 13.sp, modifier = Modifier.padding(6.dp))
			return@Column
		}

		LazyColumn(Modifier.weight(1f)) {
			itemsIndexed(Upcoming) { Index, Song ->

				Row(
					Modifier.fillMaxWidth().height(52.dp).HoverRow { Song.id?.let { Player.playSpecificTrackInQueue(it, queueIndex = Position + 1 + Index) } }.padding(horizontal = 6.dp),
					horizontalArrangement = Arrangement.spacedBy(10.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {

					Cover(Song.effectiveCoverUrl(), 40.dp, 8.dp)
					Column(Modifier.weight(1f)) {

						Text(Song.name, color = LightText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
						Text(Song.artists.joinToString(", ") { it.name }, color = SecondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

					}
					IconButton({ Player.removeFromQueue(Position + 1 + Index) }, Modifier.size(28.dp)) {
						Icon(Icons.Rounded.Close, stringResource(Res.string.shell_remove), tint = SecondaryText, modifier = Modifier.size(16.dp))
					}

				}

			}
		}

	}

}

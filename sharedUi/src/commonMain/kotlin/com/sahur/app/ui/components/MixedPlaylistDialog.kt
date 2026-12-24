package com.sahur.app.ui.components

import com.sahur.app.ui.design.Press
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.sahur.app.ui.design.AlertDialog
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.toast
import org.jetbrains.compose.resources.stringResource

@Composable
fun MixedPlaylistDialog(Track: FullTrack, Repo: SpotifyRepository, OnDone: () -> Unit) {

	val Platform = LocalAppPlatform.current
	var Name by remember { mutableStateOf("") }

	fun Add(Id: String) {

		val IsAdded = Repo.AddToMixedPlaylist(Id, Track)
		Platform.toast(if (IsAdded) Res.string.local_playlist_added else Res.string.local_playlist_already_added)
		OnDone()

	}

	AlertDialog(
		onDismissRequest = OnDone,
		containerColor = DarkSurface,
		title = { Text(stringResource(Res.string.mixed_title), color = LightText, fontWeight = FontWeight.ExtraBold) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

				Text(stringResource(Res.string.mixed_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
				LazyColumn(Modifier.heightIn(max = 260.dp)) {
					items(Repo.localPlaylists, key = { it.id }) { Playlist ->
						Row(
							Modifier.fillMaxWidth().Press { Add(Playlist.id) }.padding(12.dp),
							horizontalArrangement = Arrangement.spacedBy(10.dp),
							verticalAlignment = Alignment.CenterVertically,
						) {

							Text(Playlist.name, color = LightText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
							Text(Playlist.trackIds.size.toString(), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)

						}
					}
				}
				OutlinedTextField(Name, { Name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(Res.string.local_playlist_name_hint)) })

			}
		},
		confirmButton = {
			TextButton({ Add(Repo.createLocalPlaylist(Name.trim()).id) }, enabled = Name.isNotBlank()) { Text(stringResource(Res.string.local_playlist_create)) }
		},
		dismissButton = { TextButton(OnDone) { Text(stringResource(Res.string.cancel)) } },
	)

}

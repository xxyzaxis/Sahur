package com.sahur.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun HomeOrganizer(modifier: Modifier = Modifier) {

	val Playlists = SpotifyRepository.instance?.localPlaylists.orEmpty()
	val Shown = Appearance.ShownSections.filter { Id -> !Id.startsWith("list:") || Playlists.any { "list:" + it.id == Id } }
	val Hidden = (Appearance.HomeSections + Playlists.map { "list:" + it.id }).filter { it !in Shown }

	@Composable
	fun NameOf(Id: String): String = when (Id) {
		"hero" -> stringResource(Res.string.home_continue_listening)
		"recent" -> stringResource(Res.string.home_recent)
		"playlists" -> stringResource(Res.string.shell_your_playlists)
		"artists" -> stringResource(Res.string.home_your_artists)
		"albums" -> stringResource(Res.string.home_on_device)
		"rediscover" -> stringResource(Res.string.home_listen_again)
		"releases" -> stringResource(Res.string.home_new_releases)
		"liked" -> stringResource(Res.string.library_tab_liked_tracks)
		"discover" -> stringResource(Res.string.look_home_discover)
		else -> Playlists.firstOrNull { "list:" + it.id == Id }?.name.orEmpty()
	}

	Column(modifier.fillMaxWidth().widthIn(max = 620.dp), Arrangement.spacedBy(6.dp)) {

		Text(stringResource(Res.string.organize_hint), color = SecondaryText, style = Type.Meta, modifier = Modifier.padding(bottom = 6.dp))
		ReorderableColumn(Shown, { From, To -> Appearance.SetShownSections(Shown.toMutableList().apply { add(To, removeAt(From)) }) }, verticalArrangement = Arrangement.spacedBy(6.dp)) { _, Id, IsHeld ->
			key(Id) {
				ReorderableItem {
					Row(
						Modifier.draggableHandle().fillMaxWidth().height(48.dp).background(if (IsHeld) DarkSurfaceVariant else DarkSurfaceHigh, Corner.Control).padding(start = 14.dp, end = 8.dp),
						Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
					) {

						Icon(Glyphs.DragHandle, null, tint = FaintText, modifier = Modifier.size(18.dp))
						Text(NameOf(Id), color = LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
						IconAction(Glyphs.Visibility, stringResource(Res.string.organize_hide), Side = 34.dp, Glyph = 17.dp) { Appearance.SetShownSections(Shown - Id) }

					}
				}
			}
		}

		if (Hidden.isNotEmpty()) Text(stringResource(Res.string.organize_hidden), color = LightText, style = Type.Heading, modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
		Hidden.forEach { Id ->
			key(Id) {
				Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 14.dp, end = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					Icon(if (Id.startsWith("list:")) Glyphs.QueueMusic else Glyphs.VisibilityOff, null, tint = FaintText, modifier = Modifier.size(18.dp))
					Text(NameOf(Id), color = SecondaryText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
					IconAction(Glyphs.Add, stringResource(Res.string.organize_show), Side = 34.dp, Glyph = 17.dp) { Appearance.SetShownSections(Shown + Id) }

				}
			}
		}

		if (Appearance.ShownSections != Appearance.HomeSections - "liked") ActionButton(stringResource(Res.string.organize_reset), Modifier.padding(top = 14.dp)) { Appearance.SetShownSections(Appearance.HomeSections - "liked") }

	}

}

package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sahur.app.Screen
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.util.foldForSort
import org.jetbrains.compose.resources.stringResource

private class PaletteEntry(val Symbol: ImageVector, val Title: String, val Detail: String, val Run: () -> Unit)

@Composable
fun CommandPalette(Host: ShellHost, OnRoot: (Screen) -> Unit, OnLibrary: (LibraryTab) -> Unit) {

	var Query by remember { mutableStateOf("") }
	var Selected by remember { mutableIntStateOf(0) }
	val Focus = remember { FocusRequester() }
	val ListState = rememberLazyListState()

	val OnlineLabel = stringResource(Res.string.shell_search_online, Query)
	val Pages = listOf(
		PaletteEntry(Icons.Rounded.Home, stringResource(Res.string.nav_home), "") { OnRoot(Screen.Home) },
		PaletteEntry(Icons.Rounded.AllInclusive, stringResource(Res.string.library_tab_all), "") { OnLibrary(LibraryTab.ALL) },
		PaletteEntry(Icons.Rounded.Favorite, stringResource(Res.string.library_tab_liked_tracks), "") { OnLibrary(LibraryTab.TRACKS) },
		PaletteEntry(Icons.Rounded.Computer, stringResource(Res.string.library_tab_local_music), "") { OnLibrary(LibraryTab.LOCAL) },
		PaletteEntry(Icons.Rounded.AutoAwesome, stringResource(Res.string.home_dj), "") { Host.navigate(Screen.Dj) },
		PaletteEntry(Icons.Rounded.BarChart, stringResource(Res.string.home_metrics), "") { Host.navigate(Screen.Metrics) },
		PaletteEntry(Icons.Rounded.Download, stringResource(Res.string.home_downloads), "") { Host.navigate(Screen.Downloads) },
		PaletteEntry(Icons.Rounded.Palette, stringResource(Res.string.settings_cat_appearance), stringResource(Res.string.home_settings)) {
			Host.onSettingsCategory("appearance")
			Host.navigate(Screen.Settings)
		},
		PaletteEntry(Icons.Rounded.Tune, stringResource(Res.string.settings_cat_playback), stringResource(Res.string.home_settings)) {
			Host.onSettingsCategory("playback")
			Host.navigate(Screen.Settings)
		},
		PaletteEntry(Icons.Rounded.Settings, stringResource(Res.string.home_settings), "") {
			Host.onSettingsCategory(null)
			Host.navigate(Screen.Settings)
		},
	)

	val Songs = remember {
		(Host.spotifyRepo.localTracks + Host.spotifyRepo.likedTracks).map { it to (it.name + " " + it.artists.joinToString(" ") { Artist -> Artist.name }).foldForSort() }
	}
	val Entries = remember(Query, OnlineLabel) {

		val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
		if (Words.isEmpty()) return@remember Pages

		val Found = Songs.asSequence()
			.filter { (_, Text) -> Words.all { it in Text } }
			.distinctBy { (_, Text) -> Text }
			.take(12)
			.map { (Song, _) -> PaletteEntry(Icons.Rounded.MusicNote, Song.name, Song.artists.joinToString(", ") { it.name }) { Host.player.loadAndPlay(Song) } }
			.toList()
		val Online = PaletteEntry(Icons.Rounded.Search, OnlineLabel, "") {
			ShellState.PendingQuery = Query
			OnRoot(Screen.Search)
		}

		Pages.filter { Page -> Words.all { it in Page.Title.foldForSort() } } + Found + Online

	}

	fun Run(Entry: PaletteEntry) {

		ShellState.IsPaletteOpen = false
		Entry.Run()

	}

	LaunchedEffect(Unit) { Focus.requestFocus() }
	LaunchedEffect(Query) { Selected = 0 }
	LaunchedEffect(Selected) { ListState.scrollToItem((Selected - 5).coerceAtLeast(0)) }

	Dialog({ ShellState.IsPaletteOpen = false }, DialogProperties(usePlatformDefaultWidth = false)) {

		Column(
			Modifier.widthIn(max = 620.dp).fillMaxWidth().clip(AppShape(22.dp)).background(DarkSurface).padding(12.dp).onPreviewKeyEvent { Event ->

				if (Event.type != KeyEventType.KeyDown || Entries.isEmpty()) return@onPreviewKeyEvent false
				when (Event.key) {
					Key.DirectionDown -> Selected = (Selected + 1) % Entries.size
					Key.DirectionUp -> Selected = (Selected - 1 + Entries.size) % Entries.size
					Key.Enter, Key.NumPadEnter -> Entries.getOrNull(Selected)?.let { Run(it) }
					else -> return@onPreviewKeyEvent false
				}
				true

			}
		) {

			Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {

				Icon(Icons.Rounded.Search, null, tint = Accent, modifier = Modifier.size(22.dp))
				BasicTextField(
					Query, { Query = it }, Modifier.weight(1f).focusRequester(Focus),
					textStyle = TextStyle(color = LightText, fontSize = 18.sp, fontWeight = FontWeight.Medium),
					cursorBrush = SolidColor(Accent), singleLine = true,
					decorationBox = { Field ->
						if (Query.isEmpty()) Text(stringResource(Res.string.shell_palette_hint), color = SecondaryText, fontSize = 18.sp)
						Field()
					},
				)

			}

			LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 6.dp), ListState) {
				itemsIndexed(Entries) { Index, Entry ->

					Row(
						Modifier.fillMaxWidth().height(46.dp).HoverRow(Index == Selected) { Run(Entry) }.padding(horizontal = 12.dp),
						horizontalArrangement = Arrangement.spacedBy(14.dp),
						verticalAlignment = Alignment.CenterVertically,
					) {

						Icon(Entry.Symbol, null, tint = if (Index == Selected) Accent else SecondaryText, modifier = Modifier.size(20.dp))
						Text(Entry.Title, color = LightText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
						if (Entry.Detail.isNotBlank()) Text(Entry.Detail, color = SecondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

					}

				}
			}

		}

	}

}

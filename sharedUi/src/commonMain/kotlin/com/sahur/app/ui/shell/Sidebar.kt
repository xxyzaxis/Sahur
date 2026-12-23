package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.Screen
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

@Composable
fun Sidebar(
	Host: ShellHost,
	CurrentScreen: Screen,
	CurrentTab: LibraryTab,
	OnRoot: (Screen) -> Unit,
	OnLibrary: (LibraryTab) -> Unit,
) {

	val IsCompact = Appearance.IsSidebarCompact
	val IsLibrary = CurrentScreen == Screen.Library

	@Composable
	fun Entry(Symbol: ImageVector, Label: String, IsSelected: Boolean, OnClick: () -> Unit) {

		Row(
			Modifier.fillMaxWidth().height(40.dp).HoverRow(IsSelected, OnClick = OnClick).padding(horizontal = 12.dp),
			horizontalArrangement = if (IsCompact) Arrangement.Center else Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {

			Icon(Symbol, Label, tint = if (IsSelected) Accent else SecondaryText, modifier = Modifier.size(20.dp))
			if (IsCompact) return@Row
			Text(
				Label, color = if (IsSelected) LightText else LightText.copy(alpha = .82f), fontSize = 14.sp,
				fontWeight = if (IsSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
			)

		}

	}

	@Composable
	fun Heading(Label: String) {

		if (IsCompact) return
		Text(Label, color = SecondaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp))

	}

	Column(
		Modifier.width(if (IsCompact) 68.dp else 236.dp).fillMaxHeight().clip(AppShape(20.dp)).background(DarkSurface.copy(alpha = .62f)).padding(10.dp),
		verticalArrangement = Arrangement.spacedBy(2.dp),
	) {

		Row(
			Modifier.fillMaxWidth().padding(start = if (IsCompact) 8.dp else 10.dp, top = 4.dp, bottom = 10.dp),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {

			SunMark(30.dp)
			if (!IsCompact) Text(stringResource(Res.string.app_name), color = LightText, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)

		}

		Row(
			Modifier.fillMaxWidth().height(40.dp).clip(AppShape(12.dp)).background(DarkSurfaceHigh).HoverRow { ShellState.IsPaletteOpen = true }.padding(horizontal = 12.dp),
			horizontalArrangement = if (IsCompact) Arrangement.Center else Arrangement.spacedBy(10.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {

			Icon(Icons.Rounded.Search, stringResource(Res.string.shell_find), tint = SecondaryText, modifier = Modifier.size(18.dp))
			if (IsCompact) return@Row
			Text(stringResource(Res.string.shell_find), color = SecondaryText, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
			Text("Ctrl K", color = SecondaryText.copy(alpha = .7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)

		}

		LazyColumn(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {

			item { Entry(Icons.Rounded.Home, stringResource(Res.string.nav_home), CurrentScreen == Screen.Home) { OnRoot(Screen.Home) } }
			item { Entry(Icons.Rounded.Search, stringResource(Res.string.nav_search), CurrentScreen == Screen.Search) { OnRoot(Screen.Search) } }

			item { Heading(stringResource(Res.string.nav_library)) }
			item { Entry(Icons.Rounded.AllInclusive, stringResource(Res.string.library_tab_all), IsLibrary && CurrentTab == LibraryTab.ALL) { OnLibrary(LibraryTab.ALL) } }
			item { Entry(Icons.Rounded.Favorite, stringResource(Res.string.library_tab_liked_tracks), IsLibrary && CurrentTab == LibraryTab.TRACKS) { OnLibrary(LibraryTab.TRACKS) } }
			item { Entry(Icons.Rounded.Computer, stringResource(Res.string.library_tab_local_music), IsLibrary && CurrentTab == LibraryTab.LOCAL) { OnLibrary(LibraryTab.LOCAL) } }
			item { Entry(Icons.Rounded.Album, stringResource(Res.string.library_tab_albums), IsLibrary && CurrentTab == LibraryTab.ALBUMS) { OnLibrary(LibraryTab.ALBUMS) } }
			item { Entry(Icons.Rounded.Person, stringResource(Res.string.library_tab_artists), IsLibrary && CurrentTab == LibraryTab.ARTISTS) { OnLibrary(LibraryTab.ARTISTS) } }
			item { Entry(Icons.Rounded.PlayCircle, stringResource(Res.string.ytm_title), IsLibrary && CurrentTab == LibraryTab.YTMUSIC) { OnLibrary(LibraryTab.YTMUSIC) } }
			item { Entry(Icons.Rounded.QueueMusic, stringResource(Res.string.library_tab_playlists), IsLibrary && CurrentTab == LibraryTab.PLAYLISTS) { OnLibrary(LibraryTab.PLAYLISTS) } }

			val Playlists = Host.spotifyRepo.localPlaylists.map { Screen.PlaylistDetail(it.id, it.name, emptyList()) } +
				Host.spotifyRepo.savedPlaylists.map { Screen.PlaylistDetail(it.id, it.name, it.images) }
			if (Playlists.isEmpty()) return@LazyColumn

			item { Heading(stringResource(Res.string.shell_your_playlists)) }
			items(Playlists, key = { "playlist_" + it.id }) { Playlist ->

				val IsSelected = (CurrentScreen as? Screen.PlaylistDetail)?.id == Playlist.id
				Row(
					Modifier.fillMaxWidth().height(44.dp).HoverRow(IsSelected) { Host.navigate(Playlist) }.padding(horizontal = 8.dp),
					horizontalArrangement = if (IsCompact) Arrangement.Center else Arrangement.spacedBy(10.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {

					Cover(Playlist.images.lastOrNull()?.url, 32.dp, 8.dp)
					if (!IsCompact) Text(Playlist.name, color = LightText.copy(alpha = .88f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)

				}

			}

		}

		Entry(Icons.Rounded.AutoAwesome, stringResource(Res.string.home_dj), CurrentScreen == Screen.Dj) { Host.navigate(Screen.Dj) }
		Entry(Icons.Rounded.BarChart, stringResource(Res.string.home_metrics), CurrentScreen == Screen.Metrics) { Host.navigate(Screen.Metrics) }
		Entry(Icons.Rounded.Download, stringResource(Res.string.home_downloads), CurrentScreen == Screen.Downloads) { Host.navigate(Screen.Downloads) }
		Entry(Icons.Rounded.Settings, stringResource(Res.string.home_settings), CurrentScreen == Screen.Settings) {

			Host.onSettingsCategory(null)
			if (CurrentScreen != Screen.Settings) Host.navigate(Screen.Settings)

		}
		Entry(
			if (IsCompact) Icons.Rounded.KeyboardDoubleArrowRight else Icons.Rounded.KeyboardDoubleArrowLeft,
			stringResource(if (IsCompact) Res.string.shell_expand else Res.string.shell_collapse), false,
		) { Appearance.SetSidebarCompact(!IsCompact) }

	}

}

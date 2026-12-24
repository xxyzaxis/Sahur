package com.sahur.app.ui.shell

import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.Line
import com.sahur.app.ui.design.MenuButton
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Tip
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowHeightDp
import com.sahur.app.ui.windowWidthDp
import org.jetbrains.compose.resources.stringResource

@Composable
fun SunMark(Side: Dp, Tint: Color = Accent, modifier: Modifier = Modifier) {

	Canvas(modifier.size(Side)) {

		val Unit = size.minDimension
		val Horizon = Unit * .5f
		val Radius = Unit * .32f

		drawArc(Tint, 180f, 180f, true, Offset(Unit / 2 - Radius, Horizon - Radius), Size(Radius * 2, Radius * 2))
		listOf(.92f, .6f, .28f).forEachIndexed { Index, Width ->

			val Tall = Unit * .09f
			drawRoundRect(Tint, Offset(Unit * (1 - Width) / 2, Horizon + Unit * (.07f + Index * .155f)), Size(Unit * Width, Tall), CornerRadius(Tall / 2))

		}

	}

}

@Composable
fun Sidebar(
	Host: ShellHost,
	CurrentScreen: Screen,
	CurrentTab: LibraryTab,
	OnRoot: (Screen) -> Unit,
	OnLibrary: (LibraryTab) -> Unit,
) {

	val IsNarrow = windowWidthDp() < 960
	val IsCompact = Appearance.IsSidebarCompact || IsNarrow
	val Width by animateDpAsState(if (IsCompact) 64.dp else 232.dp, Motion.Normal())
	val IsLibrary = CurrentScreen == Screen.Library
	val Downloads by LocalAppServices.current.activeDownloadCount.collectAsState()
	var IsMixedNaming by remember { mutableStateOf(false) }

	@Composable
	fun Entry(Symbol: ImageVector, Label: String, IsSelected: Boolean, Count: Int = 0, OnClick: () -> Unit) {

		@Composable
		fun Body() = Row(
			Modifier.fillMaxWidth().height(36.dp).Press(IsSelected = IsSelected, OnClick = OnClick).padding(horizontal = 12.dp),
			Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
		) {

			Icon(Symbol, Label, tint = if (IsSelected) Accent else SecondaryText, modifier = Modifier.size(18.dp))
			if (Width > 120.dp) {
				Text(Label, color = if (IsSelected) LightText else SecondaryText, style = if (IsSelected) Type.Strong else Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
				if (Count > 0) Text("$Count", color = Accent, style = Type.Micro)
			}

		}

		if (IsCompact) Tip(Label) { Body() } else Body()

	}

	if (IsMixedNaming) NameDialog(stringResource(Res.string.local_playlist_create), "", { IsMixedNaming = false }) { Name ->

		val Created = Host.spotifyRepo.createLocalPlaylist(Name)
		Host.navigate(Screen.PlaylistDetail(Created.id, Created.name, emptyList()))

	}

	Column(Modifier.width(Width).fillMaxHeight().clipToBounds().padding(start = 10.dp, end = 10.dp, top = if (ShellState.Window == null) 14.dp else 0.dp, bottom = 8.dp)) {

		if (ShellState.Window == null) Row(Modifier.fillMaxWidth().height(36.dp).padding(start = 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

			Image(painterResource(Res.drawable.logo), null, Modifier.size(24.dp))
			if (Width > 120.dp) {

				Text(stringResource(Res.string.app_name), color = LightText, style = Type.Title, maxLines = 1, modifier = Modifier.weight(1f))
				IconAction(Glyphs.PanelLeft, stringResource(Res.string.shell_collapse), Side = 30.dp, Glyph = 18.dp) { Appearance.SetSidebarCompact(true) }

			}

		}

		val Scroll = androidx.compose.foundation.lazy.rememberLazyListState()
		val Fading = Modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {

			drawContent()
			val Tall = 28.dp.toPx()
			if (Scroll.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - Tall, size.height), Offset(0f, size.height - Tall), Size(size.width, Tall), blendMode = BlendMode.DstIn)
			if (Scroll.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, Tall), Offset.Zero, Size(size.width, Tall), blendMode = BlendMode.DstIn)

		}

		LazyColumn(Modifier.weight(1f).padding(top = if (ShellState.Window == null) 14.dp else 0.dp).then(Fading), Scroll, verticalArrangement = Arrangement.spacedBy(1.dp)) {

			item { Entry(Glyphs.Home, stringResource(Res.string.nav_home), CurrentScreen == Screen.Home) { OnRoot(Screen.Home) } }
			item { Entry(Glyphs.Search, stringResource(Res.string.nav_search), CurrentScreen == Screen.Search) { OnRoot(Screen.Search) } }

			val Links = listOf(
				Link("all", Glyphs.LibraryMusic, Res.string.library_tab_all, LibraryTab.ALL),
				Link("liked", Glyphs.FavoriteBorder, Res.string.library_tab_liked_tracks, LibraryTab.TRACKS),
				Link("playlists", Glyphs.QueueMusic, Res.string.library_tab_playlists, LibraryTab.PLAYLISTS),
				Link("albums", Glyphs.Album, Res.string.library_tab_albums, LibraryTab.ALBUMS),
				Link("artists", Glyphs.Mic, Res.string.library_tab_artists, LibraryTab.ARTISTS),
				Link("local", Glyphs.Computer, Res.string.library_tab_local_music, LibraryTab.LOCAL),
				Link("ytm", Glyphs.PlayCircle, Res.string.ytm_title, LibraryTab.YTMUSIC),
			)

			item(key = "library") {
				Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp).height(30.dp), verticalAlignment = Alignment.CenterVertically) {

					if (Width <= 120.dp) {
						Line(Modifier.padding(end = 12.dp))
						return@Row
					}
					Text(stringResource(Res.string.nav_library), color = FaintText, style = Type.Micro, modifier = Modifier.weight(1f))
					MenuButton(Glyphs.Tune, stringResource(Res.string.shell_choose_links), Links.map { Item ->

						val IsShown = Item.Id !in Appearance.HiddenLinks
						MenuEntry(stringResource(Item.Label), Item.Symbol, IsShown) { Appearance.SetLinkShown(Item.Id, !IsShown) }

					}, Side = 28.dp)

				}
			}
			items(Links.filter { it.Id !in Appearance.HiddenLinks }, key = { it.Id }) { Item ->
				Box(Modifier.animateItem()) { Entry(Item.Symbol, stringResource(Item.Label), IsLibrary && CurrentTab == Item.Tab) { OnLibrary(Item.Tab) } }
			}

			val Playlists = Host.spotifyRepo.localPlaylists.map { Screen.PlaylistDetail(it.id, it.name, emptyList()) } +
				Host.spotifyRepo.savedPlaylists.map { Screen.PlaylistDetail(it.id, it.name, it.images) }

			item(key = "playlists_heading") {
				Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp).height(30.dp), verticalAlignment = Alignment.CenterVertically) {

					if (Width <= 120.dp) {
						Line(Modifier.padding(end = 12.dp))
						return@Row
					}
					Text(stringResource(Res.string.shell_your_playlists), color = FaintText, style = Type.Micro, modifier = Modifier.weight(1f))
					IconAction(Glyphs.Add, stringResource(Res.string.local_playlist_create), Side = 28.dp, Glyph = IconSize.Small) { IsMixedNaming = true }

				}
			}
			items(Playlists, key = { "p_" + it.id }) { Item ->

				val IsSelected = (CurrentScreen as? Screen.PlaylistDetail)?.id == Item.id
				Row(
					Modifier.animateItem().fillMaxWidth().height(40.dp).Press(IsSelected = IsSelected) { Host.navigate(Item) }.padding(horizontal = 6.dp),
					Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
				) {

					Art(Item.images.lastOrNull()?.url, Modifier.size(30.dp), Fallback = Glyphs.QueueMusic)
					if (Width > 120.dp) Text(Item.name, color = if (IsSelected) LightText else SecondaryText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)

				}

			}

		}

		Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(1.dp)) {

			Entry(Glyphs.AutoAwesome, stringResource(Res.string.home_dj), CurrentScreen == Screen.Dj) { Host.navigate(Screen.Dj) }
			Entry(Glyphs.BarChart, stringResource(Res.string.shell_stats), CurrentScreen == Screen.Metrics) { Host.navigate(Screen.Metrics) }
			Entry(Glyphs.Download, stringResource(Res.string.home_downloads), CurrentScreen == Screen.Downloads, Downloads) { Host.navigate(Screen.Downloads) }
			Entry(Glyphs.Settings, stringResource(Res.string.home_settings), CurrentScreen == Screen.Settings) { if (CurrentScreen != Screen.Settings) Host.navigate(Screen.Settings) }
			if (IsCompact && !IsNarrow && ShellState.Window == null) Entry(Glyphs.PanelLeft, stringResource(Res.string.shell_expand), false) { Appearance.SetSidebarCompact(false) }

		}

	}

}

private class Link(val Id: String, val Symbol: ImageVector, val Label: org.jetbrains.compose.resources.StringResource, val Tab: LibraryTab)

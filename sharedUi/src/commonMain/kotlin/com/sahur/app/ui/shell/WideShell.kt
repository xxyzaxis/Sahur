package com.sahur.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.screens.LibraryTab
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.windowWidthDp

@Composable
fun WideShell(
	Host: ShellHost,
	CurrentScreen: Screen,
	CurrentTab: LibraryTab,
	OnRoot: (Screen) -> Unit,
	OnLibrary: (LibraryTab) -> Unit,
	Notices: @Composable () -> Unit,
	Content: @Composable () -> Unit,
) {

	val PlayerState = Host.player.state.collectAsState()
	val HasTrack by remember { derivedStateOf { PlayerState.value.currentTrack != null } }
	val Glow = Accent.copy(alpha = .20f)
	val IsPlayerPage = CurrentScreen is Screen.TrackDetail

	DisposableEffect(Host.player) {

		ShellState.Player = Host.player
		onDispose { ShellState.Player = null }

	}

	Column(
		Modifier.fillMaxSize().background(DarkBackground).drawBehind {

			if (!Appearance.IsAmbient) return@drawBehind
			drawRect(Brush.radialGradient(listOf(Glow, Color.Transparent), Offset(size.width * .12f, 0f), size.width * .55f))
			drawRect(Brush.radialGradient(listOf(Glow.copy(alpha = .12f), Color.Transparent), Offset(size.width, size.height), size.width * .5f))

		}.padding(10.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {

		Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {

			Sidebar(Host, CurrentScreen, CurrentTab, OnRoot, OnLibrary)

			Column(Modifier.weight(1f).fillMaxHeight().clip(AppShape(20.dp)).background(DarkSurface.copy(alpha = .62f))) {

				Notices()
				Box(Modifier.weight(1f).fillMaxWidth()) { Content() }

			}

			if (HasTrack && Appearance.IsPanelOpen && !IsPlayerPage && windowWidthDp() >= 1160) SidePanel(Host)

		}

		if (HasTrack && !IsPlayerPage) PlayerBar(Host)

	}

	if (ShellState.IsPaletteOpen) CommandPalette(Host, OnRoot, OnLibrary)

}

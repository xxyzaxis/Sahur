package com.sahur.app.ui.shell

import androidx.compose.ui.input.pointer.isSecondaryPressed
import com.sahur.app.ui.design.CopyRoot
import androidx.compose.foundation.border
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.sahur.app.ui.theme.LineColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.screens.LibraryTab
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

	val State = Host.player.state.collectAsState()
	val HasTrack by remember { derivedStateOf { State.value.currentTrack != null } }
	val IsStage = CurrentScreen is Screen.TrackDetail
	val Width = windowWidthDp()
	val IsOverlay = Width < 1120
	androidx.compose.runtime.SideEffect {

		ShellState.IsOverlay = IsOverlay
		ShellState.IsStageOpen = IsStage
		ShellState.GoHome = { OnRoot(Screen.Home) }
		ShellState.GoLiked = { OnLibrary(com.sahur.app.ui.screens.LibraryTab.TRACKS) }
		ShellState.IsHome = CurrentScreen == Screen.Home

	}
	androidx.compose.runtime.LaunchedEffect(IsOverlay, CurrentScreen) { ShellState.IsOverlayOpen = false }
	val PanelWidth = if (Width >= 1600) 380.dp else 324.dp
	val IsPanelShown = HasTrack && (if (IsOverlay) ShellState.IsOverlayOpen else Appearance.IsPanelOpen) && !IsStage
	val Reserved by animateDpAsState(if (IsPanelShown && !IsOverlay) PanelWidth else 8.dp, Motion.Normal())

	DisposableEffect(Host.player) {

		ShellState.Back = Host.back
		onDispose {

			ShellState.Back = null

		}

	}

	val IsFlipped = Appearance.IsSidebarRight
	val Edge = 0.dp

	@Composable
	fun Panel() {
		Box(Modifier.width(Reserved).fillMaxHeight().clipToBounds()) {
			if (Reserved > 60.dp) Box(Modifier.requiredWidth(PanelWidth).fillMaxHeight()) { SidePanel(Host) { ShellState.OpenMenu(it) } }
		}
	}

	@Composable
	fun Bar() {
		AnimatedVisibility(HasTrack && !IsStage, enter = expandVertically(Motion.Normal()) + fadeIn(Motion.Normal()), exit = shrinkVertically(Motion.Fast()) + fadeOut(Motion.Fast())) {
			PlayerBar(Host) { ShellState.OpenMenu(it) }
		}
	}

	var Origin by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
	val Finder = remember { com.sahur.app.ui.design.CopyFinder() }
	Column(Modifier.fillMaxSize().CopyRoot(Finder).onGloballyPositioned { Origin = it.positionInWindow() }.pointerInput(Unit) {
		awaitPointerEventScope {
			while (true) {

				val Event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
				if (Event.type != androidx.compose.ui.input.pointer.PointerEventType.Press) continue
				ShellState.IsKeyboardUsed = false
				Event.changes.firstOrNull()?.position?.let { ShellState.PressedAt = androidx.compose.ui.unit.IntOffset((it.x + Origin.x).toInt(), (it.y + Origin.y).toInt()) }

				ShellState.Copied = null
				if (!Event.buttons.isSecondaryPressed) continue
				val Spot = Finder.Find(androidx.compose.ui.geometry.Offset(ShellState.PressedAt.x.toFloat(), ShellState.PressedAt.y.toFloat()))
				ShellState.Copied = Spot
				val Handled = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
				if (!Spot.IsEmpty && Handled.changes.none { it.isConsumed }) ShellState.CopyMenu = Spot

			}
		}
	}.background(DarkBackground).windowInsetsPadding(WindowInsets.safeDrawing)) {

		if (Appearance.IsPlayerOnTop) Bar()
		Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {

			if (IsStage) Content() else Row(Modifier.fillMaxSize()) {

				if (!IsFlipped) Sidebar(Host, CurrentScreen, CurrentTab, OnRoot, OnLibrary)
				if (IsFlipped) Panel()
				Column(Modifier.weight(1f).fillMaxHeight().padding(top = if (ShellState.Window != null && !Appearance.IsPlayerOnTop) 0.dp else 8.dp, start = if (IsFlipped) 0.dp else Edge, end = if (IsFlipped) Edge else 0.dp).clip(AppShape(12.dp)).background(DarkSurface).then(if (DarkSurface == DarkBackground) Modifier.border(1.dp, LineColor, AppShape(12.dp)) else Modifier)) {

					Notices()
					Box(Modifier.weight(1f).fillMaxWidth()) { Content() }

				}
				if (!IsFlipped) Panel()
				if (IsFlipped) Sidebar(Host, CurrentScreen, CurrentTab, OnRoot, OnLibrary)

			}

			androidx.compose.animation.AnimatedVisibility(
				IsPanelShown && IsOverlay, Modifier.align(if (IsFlipped) Alignment.CenterStart else Alignment.CenterEnd),
				enter = fadeIn(Motion.Normal()) + slideInHorizontally(Motion.Normal()) { it / 4 }, exit = fadeOut(Motion.Fast()) + slideOutHorizontally(Motion.Fast()) { it / 4 },
			) {
				Box(Modifier.width(340.dp).fillMaxHeight().shadow(24.dp).background(DarkBackground)) { SidePanel(Host) { ShellState.OpenMenu(it) } }
			}

		}

		if (!Appearance.IsPlayerOnTop) Bar()
		if (!HasTrack && !IsStage) Box(Modifier.padding(top = 8.dp))

	}

	com.sahur.app.ui.design.CopyMenu()
	if (ShellState.IsPaletteOpen) CommandPalette(Host, OnRoot, OnLibrary)

}

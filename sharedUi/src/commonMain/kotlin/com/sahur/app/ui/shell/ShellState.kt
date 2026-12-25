package com.sahur.app.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.sahur.app.bridge.FullTrack
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.theme.Appearance

class WindowActions(
	val IsMaximized: () -> Boolean,
	val Minimize: () -> Unit,
	val ToggleSize: () -> Unit,
	val Close: () -> Unit,
	val Drag: () -> Unit,
	val ResizeTop: () -> Unit,
)

object ShellState {

	var Window by mutableStateOf<WindowActions?>(null)
	var IsTyping: () -> Boolean = { false }
	var IsTaskbarWheelOn by mutableStateOf(true)
	var CanUseTaskbar by mutableStateOf(false)
	val Scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
	var LoadingTile by mutableStateOf<String?>(null)
	var GoHome by mutableStateOf<(() -> Unit)?>(null)
	var GoLiked: (() -> Unit)? = null
	var IsHome by mutableStateOf(false)
	var CanFloat by mutableStateOf(false)
	var IsFloating by mutableStateOf(false)
	var IsPaletteOpen by mutableStateOf(false)
	var IsKeyboardUsed by mutableStateOf(false)
	var PressedAt = androidx.compose.ui.unit.IntOffset.Zero
	var Copied: com.sahur.app.ui.design.CopySpot? = null
	var CopyMenu by mutableStateOf<com.sahur.app.ui.design.CopySpot?>(null)
	var PanelView by mutableStateOf("now")
	var StageView by mutableStateOf("none")
	var PendingQuery by mutableStateOf<String?>(null)
	var MenuSong by mutableStateOf<FullTrack?>(null)
		private set
	var MenuRemove: (() -> Unit)? = null
		private set
	var Player: PlayerController? = null

	fun OpenMenu(Song: FullTrack, OnRemove: (() -> Unit)? = null) {

		MenuRemove = OnRemove
		MenuSong = Song

	}

	fun CloseMenu() {

		MenuSong = null
		MenuRemove = null

	}

	var IsSettingsAsked by mutableStateOf(false)

	var IsOverlay by mutableStateOf(false)
	var IsOverlayOpen by mutableStateOf(false)
	val IsPanelShown get() = if (IsOverlay) IsOverlayOpen else Appearance.IsPanelOpen

	fun ShowPanel(IsShown: Boolean) {

		if (IsOverlay) IsOverlayOpen = IsShown else Appearance.SetPanelOpen(IsShown)

	}

	fun TogglePanel(View: String) {

		if (IsPanelShown && PanelView == View) return ShowPanel(false)
		PanelView = View
		ShowPanel(true)

	}

	var Back: (() -> Unit)? = null
	var IsStageOpen = false

	private var _loud_level = 1f

	fun ToggleMute() {

		val Now = Player ?: return
		val Level = Now.Volume?.value ?: return
		if (Level > 0f) _loud_level = Level
		Now.SetVolume(if (Level > 0f) 0f else _loud_level)

	}

	fun HandleUnusedKey(Event: KeyEvent): Boolean {

		if (Event.type != KeyEventType.KeyDown) return false

		if (!Event.isCtrlPressed && !Event.isAltPressed && !Event.isMetaPressed && !IsTyping()) when (Event.key) {
			Key.Spacebar -> {
				Player?.togglePlayPause()
				return true
			}
			Key.M -> {
				ToggleMute()
				return true
			}
		}

		if (Event.key == Key.Escape && IsOverlay && IsOverlayOpen) {
			IsOverlayOpen = false
			return true
		}
		if (Event.key == Key.Escape && IsStageOpen || Event.key == Key.DirectionLeft && Event.isAltPressed) {
			Back?.invoke()
			return true
		}

		return false

	}

	private var _is_space_held = false

	fun HandleKey(Event: KeyEvent): Boolean {

		val IsPlainSpace = Event.key == Key.Spacebar && !Event.isCtrlPressed && !Event.isAltPressed && !Event.isMetaPressed

		if (IsPlainSpace && Event.type == KeyEventType.KeyUp && _is_space_held) {
			_is_space_held = false
			return true
		}
		if (Event.type != KeyEventType.KeyDown) return false
		if (IsPlainSpace && !IsTyping() && !IsKeyboardUsed) {

			if (!_is_space_held) Player?.togglePlayPause()
			_is_space_held = true
			return true

		}
		if (Event.key == Key.Tab && !Event.isAltPressed && !Event.isCtrlPressed) IsKeyboardUsed = true
		if (!Event.isCtrlPressed && !Event.isMetaPressed) return false

		when (Event.key) {
			Key.K -> IsPaletteOpen = !IsPaletteOpen
			Key.Spacebar -> Player?.togglePlayPause()
			Key.DirectionRight -> Player?.skipToNext()
			Key.DirectionLeft -> Player?.skipToPrevious()
			Key.DirectionUp -> Player?.let { it.SetVolume(((it.Volume?.value ?: 1f) + .05f).coerceAtMost(1f)) }
			Key.DirectionDown -> Player?.let { it.SetVolume(((it.Volume?.value ?: 1f) - .05f).coerceAtLeast(0f)) }
			Key.B -> Appearance.SetSidebarCompact(!Appearance.IsSidebarCompact)
			Key.M -> if (CanFloat) IsFloating = !IsFloating
			Key.J -> TogglePanel("queue")
			Key.L -> TogglePanel("lyrics")
			Key.Comma -> IsSettingsAsked = true
			else -> return false
		}

		return true

	}

}

package com.sahur.app.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.sahur.app.player.PlayerController

object ShellState {

	var IsPaletteOpen by mutableStateOf(false)
	var PendingQuery by mutableStateOf<String?>(null)
	var Player: PlayerController? = null

	fun HandleKey(Event: KeyEvent): Boolean {

		if (Event.type != KeyEventType.KeyDown) return false
		if (!Event.isCtrlPressed && !Event.isMetaPressed) return false

		when (Event.key) {
			Key.K -> IsPaletteOpen = !IsPaletteOpen
			Key.Spacebar -> Player?.togglePlayPause()
			Key.DirectionRight -> Player?.skipToNext()
			Key.DirectionLeft -> Player?.skipToPrevious()
			Key.DirectionUp -> Player?.let { it.SetVolume(((it.Volume?.value ?: 1f) + .05f).coerceAtMost(1f)) }
			Key.DirectionDown -> Player?.let { it.SetVolume(((it.Volume?.value ?: 1f) - .05f).coerceAtLeast(0f)) }
			else -> return false
		}

		return true

	}

}

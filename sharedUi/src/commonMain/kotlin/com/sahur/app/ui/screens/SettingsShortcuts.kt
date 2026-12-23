package com.sahur.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.Line
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShortcutsSection() {

	SettingsGroup(stringResource(Res.string.set_shortcuts_all)) {
		listOf(
			"Ctrl  K" to Res.string.key_palette, "Space" to Res.string.key_play, "M" to Res.string.key_mute, "Ctrl  M" to Res.string.shell_float, "Ctrl  →" to Res.string.shell_next, "Ctrl  ←" to Res.string.shell_previous,
			"Ctrl  ↑" to Res.string.key_louder, "Ctrl  ↓" to Res.string.key_quieter, "Alt  ←" to Res.string.settings_back, "Ctrl  B" to Res.string.key_sidebar, "Ctrl  J" to Res.string.panel_queue, "Ctrl  L" to Res.string.panel_lyrics, "Ctrl  ," to Res.string.home_settings,
		).forEachIndexed { Index, (Keys, Label) ->

			if (Index > 0) Line()
			Row(Modifier.fillMaxWidth().height(30.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

				Text(stringResource(Label), color = LightText, style = Type.Body, modifier = Modifier.weight(1f))
				Keys.split("  ").forEach { Text(it, color = SecondaryText, style = Type.Micro, modifier = Modifier.background(DarkSurfaceHigh, Corner.Control).padding(horizontal = 8.dp, vertical = 4.dp)) }

			}

		}
	}

}

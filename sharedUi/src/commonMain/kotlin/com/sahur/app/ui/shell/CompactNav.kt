package com.sahur.app.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sahur.app.Screen
import com.sahur.app.ui.design.Fade
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.Motion
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.FaintText
import org.jetbrains.compose.resources.stringResource

@Composable
fun CompactNav(Current: Screen, OnOpen: (Screen) -> Unit) {

	Row(Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp)) {
		listOf(
			Triple(Screen.Home, Glyphs.Home, Res.string.nav_home), Triple(Screen.Search, Glyphs.Search, Res.string.nav_search),
			Triple(Screen.Library, Glyphs.LibraryMusic, Res.string.nav_library), Triple(Screen.Settings, Glyphs.Settings, Res.string.home_settings),
		).forEach { (Target, Symbol, Label) ->

			val Ink by animateColorAsState(if (Current == Target) LightText else FaintText, Motion.Fast())
			Column(Modifier.weight(1f).fillMaxHeight().Fade { OnOpen(Target) }, Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {

				Icon(Symbol, null, tint = Ink, modifier = Modifier.size(21.dp))
				Text(stringResource(Label), color = Ink, style = Type.Micro, maxLines = 1)

			}

		}
	}

}

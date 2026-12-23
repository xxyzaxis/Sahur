package com.sahur.app.ui.screens

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.OnAccent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.design.Track
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsGroup(Title: String, Content: @Composable ColumnScope.() -> Unit) {

	Column(Modifier.fillMaxWidth().padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

		Text(Title, color = LightText, style = Type.Title)
		Content()

	}

}

@Composable
private fun SliderRow(Title: String, Shown: String, Value: Float, OnChange: (Float) -> Unit) {

	Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {

		Text(Title, color = LightText, style = Type.Body, modifier = Modifier.weight(1f))
		Track(Value, Modifier.width(200.dp), OnCommit = OnChange)
		Text(Shown, color = SecondaryText, style = Type.Meta, modifier = Modifier.width(48.dp))

	}

}

@Composable
private fun Preview(Look: com.sahur.app.ui.theme.Palette, modifier: Modifier = Modifier) {

	val Main = Appearance.AccentColor

	Row(modifier.height(132.dp).clip(Corner.Menu).background(Look.Background).border(1.dp, Look.Line, Corner.Menu)) {

		Column(Modifier.width(if (Appearance.IsSidebarCompact) 26.dp else 64.dp).padding(10.dp), Arrangement.spacedBy(7.dp)) {

			com.sahur.app.ui.shell.SunMark(12.dp, Main)
			repeat(4) { Box(Modifier.fillMaxWidth(if (it == 0) .9f else .7f).height(5.dp).background(if (it == 0) Main else Look.TextFaint.copy(alpha = .5f), Corner.Round)) }

		}
		Column(Modifier.weight(1f).padding(top = 6.dp)) {

			Column(Modifier.weight(1f).fillMaxWidth().clip(AppShape(8.dp)).background(Look.Surface).padding(10.dp), Arrangement.spacedBy(8.dp)) {

				Box(Modifier.size(70.dp, 8.dp).background(Look.Text, Corner.Round))
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(5) { Box(Modifier.size((Appearance.CardSize / 5).dp).background(if (it == 1) Main else Look.SurfaceHighest, Corner.Art)) } }

			}
			Box(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(2.dp).background(Look.SurfaceHighest)) { Box(Modifier.fillMaxWidth(.4f).height(2.dp).background(Main)) }
			Row(Modifier.fillMaxWidth().height(20.dp).padding(bottom = 6.dp), Arrangement.Center, Alignment.CenterVertically) { Box(Modifier.size(13.dp).background(Look.Text, Corner.Round)) }

		}
		if (Appearance.IsPanelOpen) Column(Modifier.width(68.dp).padding(10.dp), Arrangement.spacedBy(6.dp)) {

			Box(Modifier.size(48.dp).background(Look.SurfaceHighest, Corner.Art))
			Box(Modifier.size(40.dp, 5.dp).background(Look.Text, Corner.Round))
			Box(Modifier.size(28.dp, 5.dp).background(Look.TextFaint, Corner.Round))

		}

	}

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSection() {

	Preview(Appearance.CurrentPalette, Modifier.fillMaxWidth().padding(top = 20.dp).height(150.dp))

	SettingsGroup(stringResource(Res.string.look_theme)) {
		com.sahur.app.ui.design.Segments(
			listOf("system" to stringResource(Res.string.theme_system), "light" to stringResource(Res.string.theme_light), "dark" to stringResource(Res.string.theme_dark), "graphite" to stringResource(Res.string.look_graphite), "black" to stringResource(Res.string.look_black)),
			Appearance.PaletteId,
		) { Appearance.SetPalette(it) }
	}

	SettingsGroup(stringResource(Res.string.look_accent)) {

		SettingSwitchRow(stringResource(Res.string.look_accent_cover), stringResource(Res.string.look_accent_cover_desc), Appearance.IsAccentFromCover) { Appearance.SetAccentFromCover(it) }
		FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Appearance.Accents.forEach { Value ->
				Box(Modifier.size(36.dp).clip(CircleShape).background(Value).clickable { Appearance.SetAccent(Value) }, contentAlignment = Alignment.Center) {
					if (Value == Appearance.ChosenAccent && !Appearance.IsAccentFromCover) Icon(Glyphs.Check, null, tint = OnAccent)
				}
			}
		}

	}

	SettingsGroup(stringResource(Res.string.look_layout)) {

		SliderRow(stringResource(Res.string.look_scale), "${(Appearance.InterfaceScale * 100).roundToInt()}%", (Appearance.InterfaceScale - .8f) / .6f) { Appearance.SetInterfaceScale(((.8f + it * .6f) * 20).roundToInt() / 20f) }
		SliderRow(stringResource(Res.string.look_corners), "${(Appearance.CornerScale * 100).roundToInt()}%", Appearance.CornerScale / 2f) { Appearance.SetCornerScale((it * 20).roundToInt() / 10f) }
		SliderRow(stringResource(Res.string.look_cards), "${Appearance.CardSize}", (Appearance.CardSize - 120) / 120f) { Appearance.SetCardSize(120 + (it * 12).roundToInt() * 10) }

		SettingSwitchRow(stringResource(Res.string.look_ambient), stringResource(Res.string.look_ambient_desc), Appearance.IsAmbient) { Appearance.SetAmbient(it) }
		SettingSwitchRow(stringResource(Res.string.look_motion), stringResource(Res.string.look_motion_desc), Appearance.IsAnimated) { Appearance.SetAnimated(it) }
		SettingSwitchRow(stringResource(Res.string.look_compact), "", Appearance.IsSidebarCompact) { Appearance.SetSidebarCompact(it) }
		SettingSwitchRow(stringResource(Res.string.look_panel), "", Appearance.IsPanelOpen) { Appearance.SetPanelOpen(it) }

	}

	SettingsGroup(stringResource(Res.string.look_home)) {

		val Ordered = Appearance.ShownSections + Appearance.HomeSections.filter { it !in Appearance.ShownSections }
		Ordered.forEach { Id ->

			val Index = Appearance.ShownSections.indexOf(Id)
			val IsShown = Index >= 0

			fun Move(Step: Int) {

				val Changed = Appearance.ShownSections.toMutableList()
				if (Index + Step !in Changed.indices) return
				Changed[Index] = Changed[Index + Step].also { Changed[Index + Step] = Changed[Index] }
				Appearance.SetShownSections(Changed)

			}

			Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

				Box(Modifier.weight(1f)) {
					SettingSwitchRow(
						stringResource(
							when (Id) {
								"hero" -> Res.string.home_continue_listening
								"albums" -> Res.string.home_on_device
								"recent" -> Res.string.home_recent
								"playlists" -> Res.string.shell_your_playlists
								"artists" -> Res.string.home_your_artists
								"rediscover" -> Res.string.home_listen_again
								"releases" -> Res.string.home_new_releases
								else -> Res.string.look_home_discover
							}
						),
						"", IsShown,
					) { Appearance.SetShownSections(if (it) Appearance.ShownSections + Id else Appearance.ShownSections - Id) }
				}
				com.sahur.app.ui.design.IconAction(Glyphs.KeyboardArrowUp, stringResource(Res.string.look_up), Side = 30.dp, IsEnabled = Index > 0) { Move(-1) }
				com.sahur.app.ui.design.IconAction(Glyphs.KeyboardArrowDown, stringResource(Res.string.look_down), Side = 30.dp, IsEnabled = IsShown && Index < Appearance.ShownSections.lastIndex) { Move(1) }

			}

		}

	}

	Box(Modifier.padding(vertical = 28.dp)) { com.sahur.app.ui.design.ActionButton(stringResource(Res.string.look_reset)) { Appearance.Reset() } }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSection() {

	val Store = LocalAppPlatform.current.prefs()
	var IsLocalPreferred by remember { mutableStateOf(Store.getBoolean("settings_match_local_first", true)) }
	var Tap by remember { mutableStateOf(Store.getString("playback_tap") ?: "list") }

	SettingsGroup(stringResource(Res.string.play_source)) {

		Text(stringResource(Res.string.play_source_desc), color = SecondaryText, style = Type.Meta)
		com.sahur.app.ui.design.Segments(listOf(true to stringResource(Res.string.play_source_local), false to stringResource(Res.string.play_source_online)), IsLocalPreferred) {

			IsLocalPreferred = it
			Store.putBoolean("settings_match_local_first", it)

		}

	}

	SettingsGroup(stringResource(Res.string.play_tap)) {
		com.sahur.app.ui.design.Segments(listOf("list" to stringResource(Res.string.play_tap_list), "single" to stringResource(Res.string.play_tap_single), "queue" to stringResource(Res.string.play_tap_queue)), Tap) {

			Tap = it
			Store.putString("playback_tap", it)

		}
	}

}

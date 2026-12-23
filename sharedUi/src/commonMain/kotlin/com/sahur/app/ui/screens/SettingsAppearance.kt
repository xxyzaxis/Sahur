package com.sahur.app.ui.screens

import com.sahur.app.ui.toast
import com.sahur.app.ui.design.Press
import androidx.compose.ui.graphics.luminance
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

	val Platform = LocalAppPlatform.current
	var IsNaming by remember { mutableStateOf(false) }
	var OpenColor by remember { mutableStateOf<String?>(null) }
	if (IsNaming) com.sahur.app.ui.shell.NameDialog(stringResource(Res.string.look_save), "", { IsNaming = false }) { Appearance.SaveLook(Appearance.CurrentLook().copy(Name = it)) }

	@Composable
	fun ThemeCard(Name: String, Colors: com.sahur.app.ui.theme.Palette, Main: androidx.compose.ui.graphics.Color, IsChosen: Boolean, OnRemove: (() -> Unit)? = null, OnClick: () -> Unit) {
		Column(Modifier.width(132.dp), Arrangement.spacedBy(6.dp)) {

			Box(Modifier.fillMaxWidth().height(84.dp).clip(Corner.Menu).background(Colors.Background).border(if (IsChosen) 2.dp else 1.dp, if (IsChosen) com.sahur.app.ui.theme.Accent else com.sahur.app.ui.theme.LineColor, Corner.Menu).clickable(onClick = OnClick)) {

				Column(Modifier.fillMaxWidth().height(64.dp).padding(start = 30.dp, top = 10.dp, end = 10.dp).clip(AppShape(6.dp)).background(Colors.Surface).border(1.dp, Colors.Line, AppShape(6.dp)).padding(8.dp), Arrangement.spacedBy(5.dp)) {

					Box(Modifier.size(38.dp, 6.dp).background(Colors.Text, Corner.Round))
					Box(Modifier.size(56.dp, 4.dp).background(Colors.TextMuted, Corner.Round))
					Box(Modifier.size(26.dp, 4.dp).background(Main, Corner.Round))

				}
				Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp).size(10.dp).background(Colors.Text, Corner.Round))

			}
			Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

				Text(Name, color = if (IsChosen) LightText else SecondaryText, style = Type.Strong, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
				if (OnRemove != null) com.sahur.app.ui.design.IconAction(Glyphs.Close, stringResource(Res.string.shell_remove), Side = 22.dp, Glyph = 12.dp, OnClick = OnRemove)

			}

		}
	}

	SettingsGroup(stringResource(Res.string.look_theme)) {

		FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

			listOf("dark" to Res.string.theme_dark, "light" to Res.string.theme_light, "black" to Res.string.look_black, "graphite" to Res.string.look_graphite).forEach { (Id, Label) ->
				ThemeCard(stringResource(Label), Appearance.Palettes.first { it.Id == Id }, Appearance.ChosenAccent, Appearance.PaletteId == Id) { Appearance.SetPalette(Id) }
			}
			Appearance.SavedLooks.forEach { Saved ->
				ThemeCard(Saved.Name, Saved.ToPalette(), Saved.Accent, Appearance.PaletteId == "custom" && Appearance.Custom.Code == Saved.Code, { Appearance.RemoveLook(Saved) }) { Appearance.Customize(Saved) }
			}
			if (Appearance.PaletteId == "custom" && Appearance.SavedLooks.none { it.Code == Appearance.Custom.Code }) ThemeCard(stringResource(Res.string.look_custom), Appearance.CurrentPalette, Appearance.ChosenAccent, true) {}

		}
		SettingSwitchRow(stringResource(Res.string.theme_system), stringResource(Res.string.look_system_desc), Appearance.PaletteId == "system") { Appearance.SetPalette(if (it) "system" else Appearance.CurrentPalette.Id) }

	}

	SettingsGroup(stringResource(Res.string.look_colors)) {

		val Now = Appearance.CurrentLook()
		Text(stringResource(Res.string.look_colors_desc), color = SecondaryText, style = Type.Meta)

		listOf(
			Triple("background", Res.string.look_color_background, Now.Background), Triple("surface", Res.string.look_color_surface, Now.Surface),
			Triple("text", Res.string.look_color_text, Now.Text), Triple("accent", Res.string.look_accent, Now.Accent),
		).forEach { (Id, Label, Value) ->

			Row(Modifier.fillMaxWidth().height(40.dp).Press(IsSelected = OpenColor == Id) { OpenColor = if (OpenColor == Id) null else Id }.padding(horizontal = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

				Box(Modifier.size(24.dp).background(Value, Corner.Round).border(1.dp, com.sahur.app.ui.theme.LineColor, Corner.Round))
				Text(stringResource(Label), color = LightText, style = Type.Body, modifier = Modifier.weight(1f))
				Text("#" + com.sahur.app.ui.theme.HexOf(Value), color = SecondaryText, style = Type.Meta)

			}
			if (OpenColor == Id) com.sahur.app.ui.design.ColorPicker(Value, Modifier.padding(start = 10.dp, bottom = 8.dp)) { Picked, IsKept ->

				val Before = Appearance.CurrentLook()
				Appearance.Customize(
					when (Id) {
						"background" -> Before.copy(Background = Picked)
						"surface" -> Before.copy(Surface = Picked)
						"text" -> Before.copy(Text = Picked)
						else -> Before.copy(Accent = Picked)
					},
					IsKept,
				)

			}

		}

		val Levels = listOf(Now.Text.luminance(), Now.Surface.luminance()).sorted()
		if ((Levels[1] + .05f) / (Levels[0] + .05f) < 4.5f) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {

			Text(stringResource(Res.string.look_unreadable), color = LightText, style = Type.Meta, modifier = Modifier.weight(1f))
			com.sahur.app.ui.design.ActionButton(stringResource(Res.string.look_fix)) { Appearance.Customize(Appearance.CurrentLook().run { copy(Text = if (Surface.luminance() > .3f) Appearance.Light.Text else Appearance.Dark.Text) }) }

		}

		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

			com.sahur.app.ui.design.ActionButton(stringResource(Res.string.look_save), IsPrimary = true) { IsNaming = true }
			com.sahur.app.ui.design.ActionButton(stringResource(Res.string.look_copy)) {

				Platform.copyToClipboard("theme", Appearance.CurrentLook().Code)
				Platform.toast(Res.string.share_copied)

			}
			com.sahur.app.ui.design.ActionButton(stringResource(Res.string.look_paste)) {

				val Pasted = com.sahur.app.ui.theme.LookOf("", Platform.readClipboard().orEmpty())
				if (Pasted != null) Appearance.Customize(Pasted) else Platform.toast(Res.string.look_paste_bad)

			}

		}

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

	SettingsGroup(stringResource(Res.string.look_font)) {
		com.sahur.app.ui.design.Segments(listOf("sofia" to "Sofia Sans", "system" to stringResource(Res.string.look_font_system), "serif" to stringResource(Res.string.look_font_serif), "mono" to stringResource(Res.string.look_font_mono)), Appearance.FontChoice) { Appearance.SetFont(it) }
	}

	SettingsGroup(stringResource(Res.string.look_layout)) {

		SliderRow(stringResource(Res.string.look_scale), "${(Appearance.InterfaceScale * 100).roundToInt()}%", (Appearance.InterfaceScale - .8f) / .6f) { Appearance.SetInterfaceScale(((.8f + it * .6f) * 20).roundToInt() / 20f) }
		SliderRow(stringResource(Res.string.look_corners), "${(Appearance.CornerScale * 100).roundToInt()}%", Appearance.CornerScale / 2f) { Appearance.SetCornerScale((it * 20).roundToInt() / 10f) }
		SliderRow(stringResource(Res.string.look_rows), "${Appearance.RowHeight}", (Appearance.RowHeight - 40) / 32f) { Appearance.SetRowHeight(40 + (it * 16).roundToInt() * 2) }
		SliderRow(stringResource(Res.string.look_cards), "${Appearance.CardSize}", (Appearance.CardSize - 120) / 120f) { Appearance.SetCardSize(120 + (it * 12).roundToInt() * 10) }

		SettingSwitchRow(stringResource(Res.string.look_ambient), stringResource(Res.string.look_ambient_desc), Appearance.IsAmbient) { Appearance.SetAmbient(it) }
		SettingSwitchRow(stringResource(Res.string.look_motion), stringResource(Res.string.look_motion_desc), Appearance.IsAnimated) { Appearance.SetAnimated(it) }
		SettingSwitchRow(stringResource(Res.string.look_sidebar_right), "", Appearance.IsSidebarRight) { Appearance.SetSidebarRight(it) }
		SettingSwitchRow(stringResource(Res.string.look_player_top), "", Appearance.IsPlayerOnTop) { Appearance.SetPlayerOnTop(it) }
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

	if (com.sahur.app.ui.shell.ShellState.CanUseTaskbar) SettingsGroup(stringResource(Res.string.shell_volume)) {
		SettingSwitchRow(stringResource(Res.string.taskbar_wheel), stringResource(Res.string.taskbar_wheel_desc), com.sahur.app.ui.shell.ShellState.IsTaskbarWheelOn) {

			com.sahur.app.ui.shell.ShellState.IsTaskbarWheelOn = it
			Store.putBoolean("taskbar_wheel", it)

		}
	}

}

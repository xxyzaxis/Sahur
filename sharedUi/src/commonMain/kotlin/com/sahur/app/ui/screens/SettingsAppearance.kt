package com.sahur.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import com.sahur.app.ui.shell.Pill
import com.sahur.app.ui.shell.TrackSlider
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsGroup(Title: String, Content: @Composable ColumnScope.() -> Unit) {

	Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {

		Text(Title, color = LightText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
		Column(Modifier.fillMaxWidth().clip(AppShape(16.dp)).background(DarkSurface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = Content)

	}

}

@Composable
private fun SliderRow(Title: String, Shown: String, Value: Float, OnChange: (Float) -> Unit) {

	Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {

		Text(Title, color = LightText, fontSize = 14.sp, modifier = Modifier.weight(1f))
		TrackSlider(Value, Modifier.width(200.dp), OnCommit = OnChange)
		Text(Shown, color = SecondaryText, fontSize = 13.sp, modifier = Modifier.width(52.dp))

	}

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSection() {

	SettingsGroup(stringResource(Res.string.look_theme)) {

		FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
			Appearance.Palettes.forEach { Palette ->

				val IsSelected = Palette == Appearance.CurrentPalette
				Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {

					Row(
						Modifier.size(104.dp, 66.dp).clip(AppShape(14.dp)).background(Palette.Background)
							.border(2.dp, if (IsSelected) Appearance.AccentColor else Palette.SurfaceHighest, AppShape(14.dp))
							.clickable { Appearance.SetPalette(Palette) }.padding(9.dp),
						horizontalArrangement = Arrangement.spacedBy(6.dp),
					) {

						Box(Modifier.size(22.dp, 48.dp).clip(AppShape(6.dp)).background(Palette.SurfaceHigh))
						Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {

							Box(Modifier.size(52.dp, 28.dp).clip(AppShape(6.dp)).background(Palette.SurfaceHighest))
							Box(Modifier.size(34.dp, 12.dp).clip(AppShape(6.dp)).background(Appearance.AccentColor))

						}

					}
					Text(
						stringResource(
							when (Palette.Id) {
								"black" -> Res.string.look_black
								"ocean" -> Res.string.look_ocean
								"forest" -> Res.string.look_forest
								"plum" -> Res.string.look_plum
								"ember" -> Res.string.look_ember
								else -> Res.string.look_graphite
							}
						),
						color = if (IsSelected) LightText else SecondaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
					)

				}

			}
		}

	}

	SettingsGroup(stringResource(Res.string.look_accent)) {

		SettingSwitchRow(stringResource(Res.string.look_accent_cover), stringResource(Res.string.look_accent_cover_desc), Appearance.IsAccentFromCover) { Appearance.SetAccentFromCover(it) }
		FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Appearance.Accents.forEach { Value ->
				Box(Modifier.size(36.dp).clip(CircleShape).background(Value).clickable { Appearance.SetAccent(Value) }, contentAlignment = Alignment.Center) {
					if (Value == Appearance.ChosenAccent && !Appearance.IsAccentFromCover) Icon(Icons.Rounded.Check, null, tint = Color(0xFF101216))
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
								"hero" -> Res.string.look_home_hero
								"albums" -> Res.string.merged_filter_local
								"shortcuts" -> Res.string.look_home_shortcuts
								"continue" -> Res.string.home_continue_listening
								"again" -> Res.string.home_listen_again
								else -> Res.string.look_home_discover
							}
						),
						"", IsShown,
					) { Appearance.SetShownSections(if (it) Appearance.ShownSections + Id else Appearance.ShownSections - Id) }
				}
				IconButton({ Move(-1) }, enabled = Index > 0) { Icon(Icons.Rounded.KeyboardArrowUp, stringResource(Res.string.look_up), tint = if (Index > 0) LightText else SecondaryText.copy(alpha = .3f)) }
				IconButton({ Move(1) }, enabled = IsShown && Index < Appearance.ShownSections.lastIndex) {
					Icon(Icons.Rounded.KeyboardArrowDown, stringResource(Res.string.look_down), tint = if (IsShown && Index < Appearance.ShownSections.lastIndex) LightText else SecondaryText.copy(alpha = .3f))
				}

			}

		}

	}

	Box(Modifier.padding(vertical = 24.dp)) { Pill(stringResource(Res.string.look_reset), false) { Appearance.Reset() } }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSection() {

	val Store = LocalAppPlatform.current.prefs()
	var IsLocalPreferred by remember { mutableStateOf(Store.getBoolean("settings_match_local_first", true)) }
	var Tap by remember { mutableStateOf(Store.getString("playback_tap") ?: "list") }

	SettingsGroup(stringResource(Res.string.play_source)) {

		Text(stringResource(Res.string.play_source_desc), color = SecondaryText, fontSize = 13.sp)
		FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			listOf(true to Res.string.play_source_local, false to Res.string.play_source_online).forEach { (Value, Label) ->
				Pill(stringResource(Label), IsLocalPreferred == Value) {

					IsLocalPreferred = Value
					Store.putBoolean("settings_match_local_first", Value)

				}
			}
		}

	}

	SettingsGroup(stringResource(Res.string.play_tap)) {
		FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			listOf("list" to Res.string.play_tap_list, "single" to Res.string.play_tap_single, "queue" to Res.string.play_tap_queue).forEach { (Value, Label) ->
				Pill(stringResource(Label), Tap == Value) {

					Tap = Value
					Store.putString("playback_tap", Value)

				}
			}
		}
	}

}

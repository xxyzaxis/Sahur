package com.sahur.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.FullTrack
import com.sahur.app.player.Blocklist
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.SheetRow
import com.sahur.app.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
private fun Times(): List<Pair<Int?, String>> = listOf(
	15 to stringResource(Res.string.ignore_quarter), 60 to stringResource(Res.string.ignore_hour),
	1440 to stringResource(Res.string.ignore_day), null to stringResource(Res.string.ignore_forever),
)

@Composable
fun TimeLeft(Item: Blocklist.Entry): String {

	if (Item.Until == 0L) return stringResource(Res.string.ignore_forever)
	val Minutes = ((Item.Until - com.sahur.app.platform.currentTimeMillis() + 59_999) / 60_000).coerceAtLeast(1).toInt()
	return if (Minutes < 60) stringResource(Res.string.ignore_left_minutes, Minutes) else stringResource(Res.string.ignore_left_hours, (Minutes + 59) / 60)

}

@Composable
fun IgnoreEntries(Song: FullTrack): List<MenuEntry> {

	val Store = LocalAppPlatform.current.prefs()
	val Lists by Blocklist.lists.collectAsState()
	LaunchedEffect(Unit) { Blocklist.current(Store) }

	if (Lists.blocksTrack(Song.id)) return listOf(MenuEntry(stringResource(Res.string.ignore_stop), Glyphs.Check) { Blocklist.toggleTrack(Store, Song) })
	return Times().map { (Minutes, Label) -> MenuEntry(Label, if (Minutes == null) Glyphs.Block else Glyphs.Schedule) { Blocklist.Ignore(Store, Song, Minutes) } }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IgnoreRow(Label: String, Item: Blocklist.Entry?, OnStop: () -> Unit, OnIgnore: (Int?) -> Unit) {

	var IsOpen by remember { mutableStateOf(false) }
	val Current = Item?.takeIf { it.IsActive() }

	Column {

		SheetRow(if (Current == null) Glyphs.Block else Glyphs.Check, if (Current == null) Label else stringResource(Res.string.ignore_stop), Current?.let { "$Label  ·  ${TimeLeft(it)}" }) { if (Current != null) OnStop() else IsOpen = !IsOpen }
		AnimatedVisibility(IsOpen && Current == null) {
			FlowRow(Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
				Times().forEach { (Minutes, Name) ->
					ActionButton(Name) {

						IsOpen = false
						OnIgnore(Minutes)

					}
				}
			}
		}

	}

}

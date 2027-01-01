// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsLyricsSection.kt
package com.sahur.app.ui.screens

import com.sahur.app.ui.resources.lyrics_try_all_desc
import com.sahur.app.ui.resources.lyrics_third_party
import com.sahur.app.ui.resources.lyrics_try_all
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.Switch
import androidx.compose.material3.SwitchDefaults
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.LyricsSettings
import com.sahur.app.bridge.lyricsProviderNameRes
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.settings_lyrics_providers
import com.sahur.app.ui.resources.settings_lyrics_providers_hint
import org.jetbrains.compose.resources.stringResource

// Audio's lyrics providers: their order and which are on, over the process's LyricsChain, so what is
// set here is what the lyrics tab asks next (docs serie-4.x/27, phase E).
@Composable
fun LyricsProvidersSection() {
    val chain = LocalAppServices.current.lyrics
    var entries by remember { mutableStateOf(chain.settings()) }
    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.settings_lyrics_providers))
    FlatCard(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
			var IsThorough by remember { mutableStateOf(chain.IsThorough) }
			SettingSwitchRow(stringResource(com.sahur.app.ui.resources.Res.string.lyrics_try_all), stringResource(com.sahur.app.ui.resources.Res.string.lyrics_try_all_desc), IsThorough) {

				IsThorough = it
				chain.IsThorough = it

			}
			Spacer(Modifier.height(10.dp))
            ReorderableLyricsList(entries) { newOrder ->
                entries = newOrder
                chain.saveSettings(newOrder)
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(Res.string.settings_lyrics_providers_hint), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
        }
    }
}

@Composable
private fun ReorderableLyricsList(
    entries: List<LyricsSettings.ProviderEntry>,
    onOrderChanged: (List<LyricsSettings.ProviderEntry>) -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 56.dp.toPx() }
    var order by remember(entries) { mutableStateOf(entries) }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    Column {
        order.forEachIndexed { index, entry ->
            key(entry.id) {
                val currentIndex by rememberUpdatedState(index)
                val currentOrder by rememberUpdatedState(order)
                val isDragging = draggingIndex == currentIndex
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                        .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                        .background(if (isDragging) DarkSurfaceHigh else Color.Transparent)
                        .pointerInput(entry.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { draggingIndex = currentIndex; dragOffset = 0f },
                                onDragEnd = { if (draggingIndex != null) onOrderChanged(order); draggingIndex = null; dragOffset = 0f },
                                onDragCancel = { draggingIndex = null; dragOffset = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume(); dragOffset += dragAmount.y
                                    val moved = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                    val targetDelta = (dragOffset / rowHeightPx).toInt()
                                    if (targetDelta != 0) {
                                        val target = (moved + targetDelta).coerceIn(0, currentOrder.lastIndex)
                                        if (target != moved) {
                                            val mutable = currentOrder.toMutableList(); mutable.add(target, mutable.removeAt(moved))
                                            order = mutable; dragOffset -= (target - moved) * rowHeightPx; draggingIndex = target; onOrderChanged(order)
                                        }
                                    }
                                }
                            )
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Glyphs.DragHandle, contentDescription = null, tint = SecondaryText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    val nameRes = lyricsProviderNameRes(entry.id)
                    Text(
                        if (nameRes != null) stringResource(nameRes) else entry.id,
                        color = LightText, style = com.sahur.app.ui.design.Type.Body, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)
)
					if (com.sahur.app.ui.design.IsThirdPartyLyrics(entry.id)) Text(stringResource(Res.string.lyrics_third_party), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.padding(end = 12.dp))
                    Switch(checked = entry.enabled, onCheckedChange = { checked ->
                        val mutable = order.toMutableList(); mutable[currentIndex] = entry.copy(enabled = checked); order = mutable; onOrderChanged(order)
                    }, colors = null)
                }
            }
        }
    }
}

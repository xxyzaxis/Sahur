package com.sahur.app.ui.components

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.sahur.app.ui.design.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.resources.*
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.TrackCredits

/**
 * Who wrote, played and produced a track (4.6) — the official clients' "Show credits". The groups
 * and their order are Spotify's; a contributor with an artist page opens it.
 */
@Composable
fun TrackCreditsDialog(
    trackId: String,
    spotifyRepo: SpotifyRepository,
    onArtistClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var credits by remember(trackId) { mutableStateOf<TrackCredits?>(null) }
    var failed by remember(trackId) { mutableStateOf(false) }
    LaunchedEffect(trackId) {
        credits = runCatching { spotifyRepo.getTrackCredits(trackId) }.getOrNull()
        failed = credits == null
    }
    val green = Accent
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = { Text(stringResource(Res.string.track_menu_credits), color = LightText) },
        text = {
            val c = credits
            when {
                c != null && c.groups.isNotEmpty() -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    c.groups.forEach { group ->
                        item {
                            Text(
                                group.name, color = green, style = com.sahur.app.ui.design.Type.Strong,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
)
                        }
                        items(group.people) { p ->
                            val id = p.artistId
                            Box(
                                Modifier.fillMaxWidth()
                                    .then(if (id != null) Modifier.clickable { onArtistClick(id) } else Modifier)
                                    .padding(vertical = 6.dp)
                            ) {
                                androidx.compose.foundation.layout.Column {
                                    Text(p.name, color = if (id != null) LightText else SecondaryText, style = com.sahur.app.ui.design.Type.Body)
                                    if (p.role.isNotEmpty()) Text(p.role, color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                                }
                            }
                        }
                    }
                    if (c.sources.isNotEmpty()) item {
                        Text(
                            stringResource(Res.string.track_credits_source, c.sources.joinToString(", ")),
                            color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.padding(top = 16.dp)
)
                    }
                }
                failed || c != null -> Text(stringResource(Res.string.track_credits_none), color = SecondaryText)
                else -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = green)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.settings_close), color = LightText) } }
    )
}

package com.sahur.app.ui.components

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.AppShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.design.AsyncImage
import com.sahur.app.bridge.FullTrack

/**
 * 2x2 mosaic (up to 4 covers) for local playlists, deduplicated by album to avoid
 * identical tiles.
 *
 * Marked `internal` so it can be reused across screens.
 */
@Composable
fun LocalPlaylistCover(
    tracks: List<FullTrack>,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = AppShape(4.dp),
    placeholderFontSize: TextUnit = 22.sp
) {
    val covers = remember(tracks) {
        tracks.asSequence()
            .mapNotNull { t ->
                val imgUrl = t.album?.images?.firstOrNull()?.url?.takeIf { it.isNotBlank() }
                    ?: t.externalUri.takeIf { it.isNotBlank() }
                val key = t.album?.name?.takeIf { it.isNotBlank() } ?: imgUrl ?: t.id
                if (imgUrl != null) key to imgUrl else null
            }
            .distinctBy { it.first }
            .take(4)
            .map { it.second }
            .toList()
    }
    Surface(
        modifier = modifier.clip(shape),
        color = DarkSurfaceVariant
    ) {
        when (covers.size) {
            0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("♪", color = LightText, fontSize = placeholderFontSize)
            }
            1 -> AsyncImage(
                model = covers[0],
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            else -> Column(Modifier.fillMaxSize()) {
                val rows = covers.chunked(2)
                rows.forEach { rowItems ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        rowItems.forEach { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

package com.sahur.app.ui.components

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.resources.*
import com.sahur.app.bridge.ArtistAbout
import com.sahur.app.ui.formatCount
import com.sahur.app.ui.formatIsoDateMedium

/**
 * An artist page's "About" (4.7): monthly listeners and world rank, the biography (four lines,
 * tap for the rest), the cities that listen most, and upcoming concerts.
 */
@Composable
fun ArtistAboutSection(about: ArtistAbout) {
    val green = Accent
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            stringResource(Res.string.artist_about),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = LightText,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        Column(
            Modifier.fillMaxWidth().clip(AppShape(12.dp)).background(DarkSurface).padding(16.dp)
        ) {
            about.monthlyListeners?.let {
                Text(
                    stringResource(Res.string.artist_monthly_listeners, formatCount(it)),
                    color = LightText, style = com.sahur.app.ui.design.Type.Heading)
            }
            about.worldRank?.let {
                Text(stringResource(Res.string.artist_world_rank, it), color = green, style = com.sahur.app.ui.design.Type.Meta)
            }
            if (about.biography.isNotBlank()) {
                var expanded by remember { mutableStateOf(false) }
                Spacer(Modifier.height(10.dp))
                Text(
                    about.biography,
                    color = SecondaryText,
                    style = com.sahur.app.ui.design.Type.Body,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.animateContentSize().clickable { expanded = !expanded }
)
            }
            if (about.topCities.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                about.topCities.take(5).forEach { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${c.city}, ${c.country}", color = LightText, style = com.sahur.app.ui.design.Type.Body, modifier = Modifier.weight(1f))
                        Text(
                            stringResource(Res.string.artist_city_listeners, formatCount(c.listeners)),
                            color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                    }
                }
            }
        }
        if (about.concerts.isNotEmpty()) {
            Text(
                stringResource(Res.string.artist_on_tour),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = LightText,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )
            about.concerts.take(10).forEach { c ->
                val date = formatIsoDateMedium(c.startsAt) ?: c.startsAt
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Start) {
                    Text(date, color = green, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.width(110.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.title, color = LightText, style = com.sahur.app.ui.design.Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(c.city, c.venue).filter { it.isNotBlank() }.joinToString(" · "),
                            color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis
)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

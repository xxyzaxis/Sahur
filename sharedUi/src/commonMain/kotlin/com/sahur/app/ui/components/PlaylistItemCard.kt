package com.sahur.app.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.ui.design.ArtTile
import com.sahur.app.ui.theme.Appearance

@Composable
fun PlaylistItemCard(title: String, subtitle: String?, images: List<SpotifyImage>?, isCircle: Boolean = false, onClick: () -> Unit) {

	ArtTile(title, subtitle.orEmpty(), images?.maxByOrNull { it.width ?: 0 }?.url, Modifier.width(Appearance.CardSize.dp), IsRound = isCircle, OnClick = onClick)

}

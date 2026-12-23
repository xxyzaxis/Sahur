package com.sahur.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun SpotifyLikeButton(isLiked: Boolean, onClick: () -> Unit) {

	IconAction(if (isLiked) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 44.dp, Glyph = 22.dp, IsActive = isLiked, OnClick = onClick)

}

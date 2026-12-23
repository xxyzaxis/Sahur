package com.sahur.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.design.Art
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.IconSize
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

@Composable
fun SearchResultRow(
	title: String,
	subtitle: String,
	imageUrl: String?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	isCircle: Boolean = false,
	isLiked: Boolean = false,
	isCurrentTrack: Boolean = false,
	onLikeToggle: (() -> Unit)? = null,
	onMoreClick: (() -> Unit)? = null,
) {

	Row(modifier.fillMaxWidth().padding(horizontal = com.sahur.app.ui.design.Space.Page - 10.dp).height(62.dp).Press(OnClick = onClick).padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {

		Art(imageUrl, Modifier.size(48.dp), isCircle, if (isCircle) Glyphs.Person else Glyphs.Album)
		Column(Modifier.weight(1f)) {

			Text(title, color = if (isCurrentTrack) Accent else LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
			if (subtitle.isNotBlank()) Text(subtitle, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

		}
		if (onLikeToggle != null) IconAction(if (isLiked) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 32.dp, Glyph = IconSize.Small, IsActive = isLiked, OnClick = onLikeToggle)
		if (onMoreClick != null) IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = 32.dp, Glyph = IconSize.Small, OnClick = onMoreClick)

	}

}

package com.sahur.app.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText

fun Modifier.HoverRow(IsSelected: Boolean = false, Corner: Dp = 12.dp, OnClick: () -> Unit): Modifier = composed {

	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val Fill = when {
		IsSelected -> Accent.copy(alpha = .16f)
		IsHovered -> DarkSurfaceHigh
		else -> Color.Transparent
	}

	clip(AppShape(Corner)).background(Fill).clickable(Source, androidx.compose.foundation.LocalIndication.current, onClick = OnClick)

}

@Composable
fun Cover(Url: String?, Side: Dp, Corner: Dp = 10.dp, modifier: Modifier = Modifier) {

	Box(modifier.size(Side).clip(AppShape(Corner)).background(DarkSurfaceVariant), contentAlignment = Alignment.Center) {

		Icon(Icons.Rounded.MusicNote, null, tint = SecondaryText, modifier = Modifier.size(Side * .4f))
		if (!Url.isNullOrBlank()) AsyncImage(Url, null, Modifier.size(Side), contentScale = ContentScale.Crop)

	}

}

@Composable
fun SunMark(Side: Dp, Tint: Color = Accent, modifier: Modifier = Modifier) {

	Canvas(modifier.size(Side)) {

		val Unit = size.minDimension
		val Horizon = Unit * .5f
		val Radius = Unit * .3f

		drawArc(Tint, 180f, 180f, true, Offset(Unit / 2 - Radius, Horizon - Radius), Size(Radius * 2, Radius * 2))
		listOf(.86f, .56f, .28f).forEachIndexed { Index, Width ->

			val Height = Unit * .08f
			val Top = Horizon + Unit * (.06f + Index * .14f)
			drawRoundRect(Tint, Offset(Unit * (1 - Width) / 2, Top), Size(Unit * Width, Height), CornerRadius(Height / 2))

		}

	}

}

@Composable
fun Pill(Label: String, IsSelected: Boolean, Icon: ImageVector? = null, OnClick: () -> Unit) {

	val Fill by animateColorAsState(if (IsSelected) Accent else DarkSurfaceHigh)
	val Tint = if (IsSelected) Color(0xFF101216) else LightText

	Row(
		Modifier.clip(AppShape(20.dp)).background(Fill).clickable(onClick = OnClick).padding(horizontal = 14.dp, vertical = 8.dp),
		horizontalArrangement = Arrangement.spacedBy(6.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {

		if (Icon != null) Icon(Icon, null, tint = Tint, modifier = Modifier.size(16.dp))
		Text(Label, color = Tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)

	}

}

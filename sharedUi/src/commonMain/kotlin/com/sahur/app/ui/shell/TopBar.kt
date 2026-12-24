package com.sahur.app.ui.shell

import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.design.IconAction
import com.sahur.app.ui.design.Press
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import org.jetbrains.compose.resources.stringResource

@Composable
fun TopBar(Window: WindowActions) {

	val IsWide = IsWideWindow()

	@Composable
	fun WindowButton(Kind: Int, Label: String, OnClick: () -> Unit) {

		val Source = remember { MutableInteractionSource() }
		val IsHovered by Source.collectIsHoveredAsState()
		val Ink = if (Kind == 2 && IsHovered) Color.White else if (IsHovered) LightText else SecondaryText

		Box(
			Modifier.width(46.dp).fillMaxHeight().background(if (!IsHovered) Color.Transparent else if (Kind == 2) Color(0xFFC42B1C) else LightText.copy(alpha = .08f))
				.hoverable(Source).focusProperties { canFocus = false }.clickable(Source, null, role = Role.Button, onClick = OnClick).semantics { contentDescription = Label },
			contentAlignment = Alignment.Center,
		) {
			Canvas(Modifier.size(10.dp)) {

				val Line = Stroke(1.dp.toPx())
				val Side = size.width
				when (Kind) {
					0 -> drawLine(Ink, Offset(0f, Side / 2), Offset(Side, Side / 2), Line.width)
					1 -> if (!Window.IsMaximized()) drawRect(Ink, style = Line) else {

						val Back = Side * .22f
						drawRect(Ink, Offset(0f, Back), Size(Side - Back, Side - Back), style = Line)
						drawLine(Ink, Offset(Back, 0f), Offset(Side, 0f), Line.width)
						drawLine(Ink, Offset(Side, 0f), Offset(Side, Side - Back), Line.width)

					}
					else -> {

						drawLine(Ink, Offset.Zero, Offset(Side, Side), Line.width)
						drawLine(Ink, Offset(Side, 0f), Offset(0f, Side), Line.width)

					}
				}

			}
		}

	}

	Box(Modifier.fillMaxWidth().height(44.dp).background(DarkBackground)) {

		Box(
			Modifier.fillMaxSize()
				.pointerInput(Window) { detectTapGestures(onDoubleTap = { Window.ToggleSize() }) }
				.pointerInput(Window) { detectDragGestures(onDragStart = { Window.Drag() }) { _, _ -> } }
		)

		Row(Modifier.align(Alignment.CenterStart).padding(start = 18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {

			Image(painterResource(Res.drawable.logo), null, Modifier.size(24.dp))
			Text(stringResource(Res.string.app_name), color = LightText, style = Type.Heading, maxLines = 1)
			if (IsWide && windowWidthDp() >= 960) IconAction(Glyphs.PanelLeft, stringResource(if (Appearance.IsSidebarCompact) Res.string.shell_expand else Res.string.shell_collapse), Side = 30.dp, Glyph = 17.dp) { Appearance.SetSidebarCompact(!Appearance.IsSidebarCompact) }

		}

		if (IsWide) Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

			val Home = ShellState.GoHome
			if (Home != null) Box(Modifier.size(32.dp).Press(Corner.Round, IsSelected = ShellState.IsHome, Rest = DarkSurfaceHigh, OnClick = Home), Alignment.Center) {
				Icon(Glyphs.Home, stringResource(Res.string.nav_home), tint = if (ShellState.IsHome) LightText else SecondaryText, modifier = Modifier.size(17.dp))
			}
			Row(
				Modifier.width(if (windowWidthDp() >= 1100) 400.dp else 260.dp).height(32.dp).background(DarkSurfaceHigh, Corner.Control).Press { ShellState.IsPaletteOpen = true }.padding(horizontal = 12.dp),
				Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
			) {

				Icon(Glyphs.Search, null, tint = SecondaryText, modifier = Modifier.size(15.dp))
				Text(stringResource(Res.string.shell_palette_hint), color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
				Text("Ctrl K", color = FaintText, style = Type.Micro, maxLines = 1)

			}

		}

		Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight()) {

			WindowButton(0, stringResource(Res.string.window_minimize), Window.Minimize)
			WindowButton(1, stringResource(Res.string.window_maximize), Window.ToggleSize)
			WindowButton(2, stringResource(Res.string.shell_close), Window.Close)

		}

		if (!Window.IsMaximized()) Box(Modifier.fillMaxWidth().padding(end = 138.dp).height(5.dp).pointerInput(Window) { detectDragGestures(onDragStart = { Window.ResizeTop() }) { _, _ -> } })

	}

}

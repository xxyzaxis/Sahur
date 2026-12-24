package com.sahur.app.ui.design

import com.sahur.app.ui.theme.DarkSurfaceVariant
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.CardColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SheetState
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.LineColor
import com.sahur.app.ui.theme.SecondaryText
import kotlin.math.roundToInt

@Composable
fun Button(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	shape: Shape? = null,
	colors: ButtonColors? = null,
	elevation: ButtonElevation? = null,
	border: BorderStroke? = null,
	contentPadding: PaddingValues? = null,
	interactionSource: MutableInteractionSource? = null,
	content: @Composable RowScope.() -> Unit,
) {

	Row(
		modifier.then(if (IsWideWindow()) Modifier.wrapContentWidth(Alignment.Start) else Modifier).heightIn(min = 36.dp).graphicsLayer { alpha = if (enabled) 1f else .4f }.clip(Corner.Control).background(DarkSurfaceHigh).Press(IsEnabled = enabled, Rest = DarkSurfaceHigh, OnClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
		Arrangement.Center, Alignment.CenterVertically,
	) {
		CompositionLocalProvider(LocalContentColor provides LightText) { ProvideTextStyle(Type.Strong) { content() } }
	}

}

@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, thumbContent: (@Composable () -> Unit)? = null, enabled: Boolean = true, colors: SwitchColors? = null) {

	Box(modifier.graphicsLayer { alpha = if (enabled) 1f else .4f }) { Toggle(checked, "") { if (enabled) onCheckedChange?.invoke(it) } }

}

@Composable
fun OutlinedButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	shape: Shape? = null,
	colors: ButtonColors? = null,
	border: BorderStroke? = null,
	contentPadding: PaddingValues? = null,
	content: @Composable RowScope.() -> Unit,
) = Button(onClick, modifier, enabled, content = content)

@Composable
fun TopAppBar(
	title: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	navigationIcon: @Composable () -> Unit = {},
	actions: @Composable RowScope.() -> Unit = {},
	windowInsets: WindowInsets = WindowInsets(0, 0, 0, 0),
	colors: TopAppBarColors? = null,
) {

	Row(modifier.fillMaxWidth().windowInsetsPadding(windowInsets).padding(start = Space.Page - 12.dp, end = Space.Page - 8.dp, top = 8.dp, bottom = 4.dp).height(48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

		navigationIcon()
		Box(Modifier.weight(1f)) { ProvideTextStyle(Type.Display) { title() } }
		CompositionLocalProvider(LocalContentColor provides LightText) { actions() }

	}

}

@Composable
fun FilterChip(
	selected: Boolean,
	onClick: () -> Unit,
	label: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	leadingIcon: (@Composable () -> Unit)? = null,
	trailingIcon: (@Composable () -> Unit)? = null,
	shape: Shape? = null,
	colors: SelectableChipColors? = null,
	border: BorderStroke? = null,
) {

	Row(modifier.height(34.dp).graphicsLayer { alpha = if (enabled) 1f else .4f }.Press(IsEnabled = enabled, IsSelected = selected, OnClick = onClick).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
		CompositionLocalProvider(LocalContentColor provides if (selected) LightText else SecondaryText) {

			leadingIcon?.invoke()
			ProvideTextStyle(Type.Strong) { label() }
			trailingIcon?.invoke()

		}
	}

}

@Composable
fun Slider(
	value: Float,
	onValueChange: (Float) -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
	steps: Int = 0,
	onValueChangeFinished: (() -> Unit)? = null,
	colors: SliderColors? = null,
) {

	val Span = valueRange.endInclusive - valueRange.start
	fun Map(Level: Float): Float {

		val Snapped = if (steps > 0) (Level * (steps + 1)).roundToInt() / (steps + 1f) else Level
		return valueRange.start + Snapped * Span

	}

	Track(
		(value - valueRange.start) / Span, modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else .4f },
		OnPreview = { if (enabled && it >= 0f) onValueChange(Map(it)) },
	) {

		if (!enabled) return@Track
		onValueChange(Map(it))
		onValueChangeFinished?.invoke()

	}

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
	onDismissRequest: () -> Unit,
	modifier: Modifier = Modifier,
	sheetState: SheetState = rememberModalBottomSheetState(),
	containerColor: Color = DarkSurface,
	contentColor: Color = LightText,
	content: @Composable ColumnScope.() -> Unit,
) {

	if (!IsWideWindow()) {
		androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState, containerColor = containerColor, contentColor = contentColor, content = content)
		return
	}

	val Spot = remember { ShellState.PressedAt }
	val Place = remember {
		object : PopupPositionProvider {
			override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {

				val Left = if (Spot.x + popupContentSize.width > windowSize.width - 8) Spot.x - popupContentSize.width else Spot.x
				return IntOffset(
					Left.coerceIn(8, (windowSize.width - popupContentSize.width - 8).coerceAtLeast(8)),
					Spot.y.coerceIn(8, (windowSize.height - popupContentSize.height - 8).coerceAtLeast(8)),
				)

			}
		}
	}

	Popup(Place, onDismissRequest, PopupProperties(focusable = true)) {

		val Level = remember { Animatable(if (Appearance.IsMoving) 0f else 1f) }
		LaunchedEffect(Unit) { Level.animateTo(1f, Motion.Fast()) }
		CompositionLocalProvider(LocalContentColor provides contentColor) {
			Column(
				modifier.graphicsLayer {

					alpha = Level.value
					translationY = (1f - Level.value) * -6.dp.toPx()

				}.padding(8.dp).shadow(20.dp, Corner.Menu).width(300.dp).heightIn(max = 620.dp).clip(Corner.Menu).background(DarkSurfaceHigh).border(1.dp, LineColor, Corner.Menu),
				content = content,
			)
		}

	}

}

@Composable
fun SheetRow(Symbol: ImageVector, Label: String, Detail: String? = null, Tint: Color = SecondaryText, Ink: Color = LightText, IsEnabled: Boolean = true, OnClick: () -> Unit) {

	val IsWide = IsWideWindow()
	Row(
		Modifier.fillMaxWidth().heightIn(min = if (IsWide) 36.dp else 50.dp).graphicsLayer { alpha = if (IsEnabled) 1f else .45f }.Press(IsEnabled = IsEnabled, OnClick = OnClick).padding(horizontal = if (IsWide) 10.dp else 8.dp, vertical = 6.dp),
		Arrangement.spacedBy(if (IsWide) 12.dp else 16.dp), Alignment.CenterVertically,
	) {

		Icon(Symbol, null, tint = Tint, modifier = Modifier.size(if (IsWide) 17.dp else 22.dp))
		Column(Modifier.weight(1f)) {

			Text(Label, color = Ink, style = Type.Body)
			if (Detail != null) Text(Detail, color = SecondaryText, style = Type.Micro)

		}

	}

}

@Composable
fun FlatCard(modifier: Modifier = Modifier, shape: Shape? = null, colors: CardColors? = null, border: BorderStroke? = null, content: @Composable ColumnScope.() -> Unit) {

	Column(
		modifier.layout { Item, Limits ->

			val Inset = 16.dp.roundToPx()
			val Placed = Item.measure(Limits.copy(minWidth = if (Limits.hasBoundedWidth) Limits.maxWidth + Inset * 2 else 0, maxWidth = if (Limits.hasBoundedWidth) Limits.maxWidth + Inset * 2 else Limits.maxWidth))
			layout(if (Limits.hasBoundedWidth) Limits.maxWidth else Placed.width, (Placed.height - Inset).coerceAtLeast(0)) { Placed.place(-Inset, -Inset / 2) }

		},
		content = content,
	)

}

@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape? = null, colors: ButtonColors? = null, contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit) {

	val Rest = if (LocalIsConfirm.current) DarkSurfaceVariant else Color.Transparent
	Row(modifier.heightIn(min = 36.dp).graphicsLayer { alpha = if (enabled) 1f else .4f }.Press(IsEnabled = enabled, Rest = Rest, OnClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.Center, Alignment.CenterVertically) {
		CompositionLocalProvider(LocalContentColor provides LightText) { ProvideTextStyle(Type.Strong) { content() } }
	}

}

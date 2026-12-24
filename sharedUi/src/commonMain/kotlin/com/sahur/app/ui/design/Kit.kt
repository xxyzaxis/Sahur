package com.sahur.app.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.LineColor
import com.sahur.app.ui.theme.SecondaryText

val LocalIsConfirm = staticCompositionLocalOf { false }

@Composable
fun SectionHeading(Label: String) = Text(Label, color = LightText, style = Type.Title, modifier = Modifier.padding(top = 28.dp, bottom = 10.dp))

@Composable
fun OutlinedTextField(
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	readOnly: Boolean = false,
	textStyle: TextStyle? = null,
	label: (@Composable () -> Unit)? = null,
	placeholder: (@Composable () -> Unit)? = null,
	leadingIcon: (@Composable () -> Unit)? = null,
	trailingIcon: (@Composable () -> Unit)? = null,
	supportingText: (@Composable () -> Unit)? = null,
	isError: Boolean = false,
	visualTransformation: VisualTransformation = VisualTransformation.None,
	keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
	keyboardActions: KeyboardActions = KeyboardActions.Default,
	singleLine: Boolean = false,
	maxLines: Int = if (singleLine) 1 else 6,
	shape: Shape? = null,
	colors: TextFieldColors? = null,
) {

	val Source = remember { MutableInteractionSource() }
	val IsFocused by Source.collectIsFocusedAsState()
	val Edge by animateColorAsState(if (isError) Accent else if (IsFocused) LightText.copy(alpha = .45f) else Color.Transparent, Motion.Fast())

	Column(modifier.padding(vertical = 4.dp).graphicsLayer { alpha = if (enabled) 1f else .45f }, Arrangement.spacedBy(6.dp)) {

		if (label != null) CompositionLocalProvider(LocalContentColor provides SecondaryText) { ProvideTextStyle(Type.Meta) { label() } }
		Row(
			Modifier.fillMaxWidth().heightIn(min = 40.dp).background(DarkSurfaceHigh, shape ?: Corner.Control).border(1.dp, Edge, shape ?: Corner.Control).padding(start = 12.dp, end = if (trailingIcon == null) 12.dp else 4.dp),
			Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
		) {

			CompositionLocalProvider(LocalContentColor provides SecondaryText) { leadingIcon?.invoke() }
			BasicTextField(
				value, onValueChange, Modifier.weight(1f).padding(vertical = 9.dp), enabled, readOnly, (textStyle ?: Type.Body).copy(color = LightText), keyboardOptions, keyboardActions,
				singleLine, maxLines, visualTransformation = visualTransformation, interactionSource = Source, cursorBrush = SolidColor(Accent),
				decorationBox = { Inner ->
					Box(contentAlignment = Alignment.CenterStart) {

						if (value.isEmpty() && placeholder != null) CompositionLocalProvider(LocalContentColor provides FaintText) { ProvideTextStyle(Type.Body) { placeholder() } }
						Inner()

					}
				},
			)
			CompositionLocalProvider(LocalContentColor provides SecondaryText) { trailingIcon?.invoke() }

		}
		if (supportingText != null) CompositionLocalProvider(LocalContentColor provides SecondaryText) { ProvideTextStyle(Type.Micro) { supportingText() } }

	}

}

@Composable
fun AlertDialog(
	onDismissRequest: () -> Unit,
	confirmButton: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	dismissButton: (@Composable () -> Unit)? = null,
	icon: (@Composable () -> Unit)? = null,
	title: (@Composable () -> Unit)? = null,
	text: (@Composable () -> Unit)? = null,
	shape: Shape? = null,
	containerColor: Color = DarkSurface,
	titleContentColor: Color = LightText,
	textContentColor: Color = SecondaryText,
) {

	Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
		Column(
			modifier.padding(24.dp).widthIn(min = 320.dp, max = 460.dp).fillMaxWidth().shadow(24.dp, Corner.Menu).background(DarkSurface, Corner.Menu).border(1.dp, LineColor, Corner.Menu).padding(22.dp),
			Arrangement.spacedBy(14.dp),
		) {

			CompositionLocalProvider(LocalContentColor provides LightText) {

				icon?.invoke()
				if (title != null) ProvideTextStyle(Type.Title) { title() }

			}
			if (text != null) CompositionLocalProvider(LocalContentColor provides SecondaryText) { ProvideTextStyle(Type.Body) { Box(Modifier.weight(1f, fill = false)) { text() } } }
			Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {

				dismissButton?.invoke()
				CompositionLocalProvider(LocalIsConfirm provides true) { confirmButton() }

			}

		}
	}

}

@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, offset: DpOffset = DpOffset(0.dp, 4.dp), containerColor: Color = DarkSurfaceHigh, content: @Composable ColumnScope.() -> Unit) =
	androidx.compose.material3.DropdownMenu(expanded, onDismissRequest, modifier.widthIn(min = 200.dp).padding(horizontal = 6.dp), offset, shape = Corner.Menu, containerColor = DarkSurfaceHigh, shadowElevation = 16.dp, border = androidx.compose.foundation.BorderStroke(1.dp, LineColor), content = content)

@Composable
fun DropdownMenuItem(
	text: @Composable () -> Unit,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	leadingIcon: (@Composable () -> Unit)? = null,
	trailingIcon: (@Composable () -> Unit)? = null,
	enabled: Boolean = true,
	colors: MenuItemColors? = null,
	contentPadding: PaddingValues? = null,
) {

	Row(modifier.fillMaxWidth().heightIn(min = 36.dp).graphicsLayer { alpha = if (enabled) 1f else .45f }.Press(IsEnabled = enabled, OnClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

		CompositionLocalProvider(LocalContentColor provides SecondaryText) { leadingIcon?.invoke() }
		CompositionLocalProvider(LocalContentColor provides LightText) { ProvideTextStyle(Type.Body) { Box(Modifier.weight(1f)) { text() } } }
		CompositionLocalProvider(LocalContentColor provides SecondaryText) { trailingIcon?.invoke() }

	}

}

@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true, colors: RadioButtonColors? = null) {

	val Edge by animateColorAsState(if (selected) Accent else SecondaryText.copy(alpha = .6f), Motion.Fast())

	Box(
		modifier.size(18.dp).graphicsLayer { alpha = if (enabled) 1f else .45f }.then(if (onClick != null) Modifier.Press(Corner.Round, IsEnabled = enabled, OnClick = onClick) else Modifier).border(if (selected) 5.dp else 1.5.dp, Edge, Corner.Round),
	)

}

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: IconButtonColors? = null, Side: Dp = 36.dp, content: @Composable () -> Unit) {

	Box(modifier.size(Side).graphicsLayer { alpha = if (enabled) 1f else .4f }.Press(IsEnabled = enabled, OnClick = onClick), Alignment.Center) {
		CompositionLocalProvider(LocalContentColor provides SecondaryText) { Box(Modifier.size(20.dp), Alignment.Center) { content() } }
	}

}

@Composable
fun HorizontalDivider(modifier: Modifier = Modifier, thickness: Dp = 1.dp, color: Color = LineColor) = Line(modifier)

@Composable
fun MenuGap() = Line(Modifier.padding(horizontal = 10.dp, vertical = 5.dp))

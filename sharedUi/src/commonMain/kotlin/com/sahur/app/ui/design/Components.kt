package com.sahur.app.ui.design

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import com.sahur.app.ui.design.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.design.AsyncImage
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.LineColor
import com.sahur.app.ui.theme.SecondaryText

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.Press(
	Shape: Shape? = null,
	IsSelected: Boolean = false,
	IsEnabled: Boolean = true,
	Rest: Color = Color.Transparent,
	OnSecondary: (() -> Unit)? = null,
	OnClick: () -> Unit,
): Modifier = composed {

	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val IsFocused by Source.collectIsFocusedAsState()
	val IsPressed by Source.collectIsPressedAsState()
	val Outline = Shape ?: Corner.Control

	val Target = when {
		!IsEnabled -> Rest
		IsPressed -> LightText.copy(alpha = .14f).compositeOver(Rest)
		IsSelected -> LightText.copy(alpha = if (IsHovered) .11f else .09f).compositeOver(Rest)
		IsHovered -> LightText.copy(alpha = .055f).compositeOver(Rest)
		else -> Rest
	}
	val Fill by animateColorAsState(Target, Motion.Fast())
	val Sink by animateFloatAsState(if (IsPressed && IsEnabled) 1f else 0f, Motion.Pop())

	graphicsLayer {

		val Scale = 1f - Sink * (5.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(.08f)
		scaleX = Scale
		scaleY = Scale

	}.clip(Outline)
		.background(Fill)
		.then(if (IsFocused && ShellState.IsKeyboardUsed) Modifier.border(1.5.dp, LightText.copy(alpha = .7f), Outline) else Modifier)
		.focusProperties { canFocus = ShellState.IsKeyboardUsed }
		.combinedClickable(Source, null, IsEnabled, role = Role.Button, onLongClick = OnSecondary, onClick = OnClick)
		.then(if (IsEnabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tip(Label: String, Content: @Composable () -> Unit) {

	TooltipBox(
		TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
		{ PlainTooltip(containerColor = DarkSurfaceVariant, contentColor = LightText, shape = Corner.Control) { Text(Label, style = Type.Micro) } },
		rememberTooltipState(), content = Content,
	)

}

@Composable
fun IconAction(
	Symbol: ImageVector,
	Label: String,
	modifier: Modifier = Modifier,
	Side: Dp = 36.dp,
	Glyph: Dp = IconSize.Normal,
	Tint: Color = SecondaryText,
	IsActive: Boolean = false,
	IsEnabled: Boolean = true,
	OnClick: () -> Unit,
) {

	Tip(Label) {
		Box(modifier.size(Side).graphicsLayer { alpha = if (IsEnabled) 1f else .35f }.Press(IsEnabled = IsEnabled, OnClick = OnClick), contentAlignment = Alignment.Center) {

			val Shade by animateColorAsState(if (IsActive) Accent else Tint, Motion.Fast())
			val Pop = PopOnChange(IsActive)
			Icon(Symbol, Label, tint = Shade, modifier = Modifier.size(Glyph).graphicsLayer {

				scaleX = Pop()
				scaleY = Pop()

			})

		}
	}

}

@Composable
fun ActionButton(Label: String, modifier: Modifier = Modifier, Symbol: ImageVector? = null, IsPrimary: Boolean = false, IsEnabled: Boolean = true, OnClick: () -> Unit) {

	val Ink = if (IsPrimary) DarkBackground else LightText

	Row(
		modifier.height(38.dp).graphicsLayer { alpha = if (IsEnabled) 1f else .4f }.clip(Corner.Control)
			.background(if (IsPrimary) LightText else DarkSurfaceHigh)
			.then(if (IsPrimary) Modifier.Fade(IsEnabled, OnClick) else Modifier.Press(IsEnabled = IsEnabled, Rest = DarkSurfaceHigh, OnClick = OnClick))
			.padding(horizontal = 16.dp),
		Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
	) {

		if (Symbol != null) Icon(Symbol, null, tint = Ink, modifier = Modifier.size(IconSize.Small))
		Text(Label, color = Ink, style = Type.Strong, maxLines = 1)

	}

}

fun Modifier.Fade(IsEnabled: Boolean = true, OnClick: () -> Unit): Modifier = composed {

	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val IsFocused by Source.collectIsFocusedAsState()
	val Level by animateFloatAsState(if (IsHovered) .86f else 1f, Motion.Fast())

	graphicsLayer { alpha = Level }
		.then(if (IsFocused && ShellState.IsKeyboardUsed) Modifier.border(1.5.dp, Accent, Corner.Control) else Modifier)
		.focusProperties { canFocus = ShellState.IsKeyboardUsed }
		.clickable(Source, null, IsEnabled, role = Role.Button, onClick = OnClick)
		.pointerHoverIcon(PointerIcon.Hand)

}

@Composable
fun PopOnChange(Value: Boolean): () -> Float {

	val Level = remember { androidx.compose.animation.core.Animatable(1f) }
	val Before = remember { mutableStateOf(Value) }

	androidx.compose.runtime.LaunchedEffect(Value) {

		if (Before.value == Value) return@LaunchedEffect
		Before.value = Value
		if (!Appearance.IsMoving) return@LaunchedEffect
		Level.snapTo(.55f)
		Level.animateTo(1f, androidx.compose.animation.core.spring(.42f, 480f))

	}
	return { Level.value }

}

@Composable
fun PlayButton(IsPlaying: Boolean, Label: String, Side: Dp = 48.dp, IsBusy: Boolean = false, OnClick: () -> Unit) {

	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val IsPressed by Source.collectIsPressedAsState()
	val IsFocused by Source.collectIsFocusedAsState()
	val Swell by animateFloatAsState(if (IsPressed) .92f else if (IsHovered) 1.07f else 1f, Motion.Pop())

	Box(
		Modifier.size(Side).graphicsLayer {

			scaleX = Swell
			scaleY = Swell

		}.clip(Corner.Round).background(LightText).then(if (IsFocused && ShellState.IsKeyboardUsed) Modifier.border(2.dp, Accent, Corner.Round) else Modifier)
			.focusProperties { canFocus = ShellState.IsKeyboardUsed }.clickable(Source, null, role = Role.Button, onClick = OnClick).pointerHoverIcon(PointerIcon.Hand).semantics { contentDescription = Label },
		contentAlignment = Alignment.Center,
	) {
		if (IsBusy) {
			Pulse(Side)
			return@Box
		}
		Crossfade(IsPlaying, animationSpec = Motion.Fast()) { Playing ->
			Icon(if (Playing) Glyphs.Pause else Glyphs.PlayArrow, null, tint = DarkBackground, modifier = Modifier.size(Side * .42f).padding(start = if (Playing) 0.dp else Side * .03f))
		}
	}

}

@Composable
private fun Pulse(Side: Dp) {

	val Level = if (Appearance.IsMoving) rememberInfiniteTransition().animateFloat(.25f, 1f, infiniteRepeatable(tween(620), RepeatMode.Reverse)).value else .6f
	Box(Modifier.size(Side * .22f).graphicsLayer { alpha = Level }.background(DarkBackground, Corner.Round))

}

@Composable
fun Art(Url: String?, modifier: Modifier = Modifier, IsRound: Boolean = false, Fallback: ImageVector = Glyphs.MusicNote) {

	Box(modifier.clip(if (IsRound) Corner.Round else Corner.Art).background(DarkSurfaceVariant), contentAlignment = Alignment.Center) {

		var IsLoaded by remember(Url) { mutableStateOf(false) }
		if (!IsLoaded) Icon(Fallback, null, tint = FaintText, modifier = Modifier.fillMaxSize(.32f))
		if (Url.isNullOrBlank()) return@Box

		val Level by animateFloatAsState(if (IsLoaded) 1f else 0f, Motion.Normal())
		AsyncImage(Url, null, Modifier.fillMaxSize().graphicsLayer { alpha = Level }, contentScale = ContentScale.Crop, onSuccess = { IsLoaded = true })

	}

}

@Composable
fun Skeleton(modifier: Modifier, Shape: Shape = Corner.Art) {

	val Level = if (Appearance.IsMoving) rememberInfiniteTransition().animateFloat(.45f, .9f, infiniteRepeatable(tween(800), RepeatMode.Reverse)).value else .7f
	Box(modifier.graphicsLayer { alpha = Level }.background(DarkSurfaceHigh, Shape))

}

@Composable
fun SectionHeader(Title: String, modifier: Modifier = Modifier, Actions: @Composable RowScope.() -> Unit = {}) {

	Row(modifier.fillMaxWidth().height(36.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {

		Text(Title, color = LightText, style = Type.Title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
		Actions()

	}

}

@Composable
fun <T> Segments(Options: List<Pair<T, String>>, Chosen: T, modifier: Modifier = Modifier, OnChoose: (T) -> Unit) {

	Row(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
		Options.forEach { (Value, Label) ->

			val IsChosen = Value == Chosen
			val Ink by animateColorAsState(if (IsChosen) LightText else SecondaryText, Motion.Fast())
			Box(Modifier.height(32.dp).Press(IsSelected = IsChosen) { OnChoose(Value) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
				Text(Label, color = Ink, style = Type.Strong, maxLines = 1)
			}

		}
	}

}

@Composable
fun Field(
	Value: String,
	Hint: String,
	modifier: Modifier = Modifier,
	Symbol: ImageVector? = Glyphs.Search,
	Focus: FocusRequester? = null,
	Tall: Dp = 40.dp,
	OnSubmit: () -> Unit = {},
	Trailing: @Composable () -> Unit = {},
	OnChange: (String) -> Unit,
) {

	val Source = remember { MutableInteractionSource() }
	val IsFocused by Source.collectIsFocusedAsState()
	val Edge by animateColorAsState(if (IsFocused) LightText.copy(alpha = .45f) else Color.Transparent, Motion.Fast())

	Row(
		modifier.height(Tall).background(DarkSurfaceHigh, Corner.Control).border(1.dp, Edge, Corner.Control).padding(start = 12.dp, end = 4.dp),
		Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
	) {

		if (Symbol != null) Icon(Symbol, null, tint = if (IsFocused) LightText else SecondaryText, modifier = Modifier.size(18.dp))
		BasicTextField(
			Value, OnChange, Modifier.weight(1f).then(if (Focus != null) Modifier.focusRequester(Focus) else Modifier),
			textStyle = Type.Body.copy(color = LightText), cursorBrush = SolidColor(Accent), singleLine = true, interactionSource = Source,
			keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { OnSubmit() },
			decorationBox = { Inner ->
				Box(contentAlignment = Alignment.CenterStart) {
					if (Value.isEmpty()) Text(Hint, color = FaintText, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
					Inner()
				}
			},
		)
		if (Value.isNotEmpty()) IconAction(Glyphs.Close, "×", Side = 28.dp, Glyph = IconSize.Small) { OnChange("") }
		Trailing()

	}

}

@Composable
fun Track(Value: Float, modifier: Modifier = Modifier, Tint: Color = Accent, OnPreview: ((Float) -> Unit)? = null, OnCommit: (Float) -> Unit) {

	var Dragged by remember { mutableStateOf<Float?>(null) }
	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val IsFocused by Source.collectIsFocusedAsState()
	val Latest by rememberUpdatedState(Value)
	val IsLive = IsHovered || IsFocused && ShellState.IsKeyboardUsed || Dragged != null
	val Commit by rememberUpdatedState(OnCommit)
	val Preview by rememberUpdatedState(OnPreview)

	val Thick by animateFloatAsState(if (IsLive) 6f else 3f, Motion.Fast())
	val Knob by animateFloatAsState(if (IsLive) 6f else 0f, Motion.Fast())
	val Fill by animateColorAsState(if (IsLive) Tint else LightText, Motion.Fast())
	val Rail = LightText.copy(alpha = .16f)
	val Ink = LightText
	val Shown = (Dragged ?: Value).coerceIn(0f, 1f)

	Box(
		modifier.height(20.dp).hoverable(Source)
			.onKeyEvent {

				if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
				val Step = when (it.key) {
					Key.DirectionRight -> .05f
					Key.DirectionLeft -> -.05f
					else -> return@onKeyEvent false
				}
				Commit((Latest + Step).coerceIn(0f, 1f))
				true

			}
			.focusable(interactionSource = Source)
			.semantics {

				progressBarRangeInfo = ProgressBarRangeInfo(Shown, 0f..1f)
				setProgress {

					Commit(it.coerceIn(0f, 1f))
					true

				}

			}
			.pointerHoverIcon(PointerIcon.Hand)
			.pointerInput(Unit) { detectTapGestures { Commit((it.x / size.width).coerceIn(0f, 1f)) } }
			.pointerInput(Unit) {
				detectHorizontalDragGestures(
					onDragStart = { Dragged = (it.x / size.width).coerceIn(0f, 1f) },
					onDragEnd = {
						Dragged?.let { Commit(it) }
						Dragged = null
						Preview?.invoke(-1f)
					},
					onDragCancel = {
						Dragged = null
						Preview?.invoke(-1f)
					},
				) { Change, _ -> Dragged = (Change.position.x / size.width).coerceIn(0f, 1f).also { Preview?.invoke(it) } }
			}
			.drawBehind {

				val Tall = Thick.dp.toPx()
				val Top = (size.height - Tall) / 2
				val Round = CornerRadius(Tall / 2)

				drawRoundRect(Rail, Offset(0f, Top), Size(size.width, Tall), Round)
				drawRoundRect(Fill, Offset(0f, Top), Size(size.width * Shown, Tall), Round)
				if (Knob > .5f) drawCircle(Ink, Knob.dp.toPx(), Offset(size.width * Shown, size.height / 2))

			}
	)

}

class MenuEntry(val Label: String, val Symbol: ImageVector? = null, val IsChosen: Boolean = false, val IsDivided: Boolean = false, val Run: () -> Unit)

@Composable
fun Menu(IsOpen: Boolean, Entries: List<MenuEntry>, OnClose: () -> Unit) {

	DropdownMenu(IsOpen, OnClose, Modifier.widthIn(min = 200.dp), shape = Corner.Menu, containerColor = DarkSurfaceHigh, border = androidx.compose.foundation.BorderStroke(1.dp, LineColor), shadowElevation = 16.dp) {
		Entries.forEach { Entry ->

			if (Entry.IsDivided) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(LineColor))
			DropdownMenuItem(
				text = { Text(Entry.Label, color = if (Entry.IsChosen) Accent else LightText, style = Type.Body) },
				leadingIcon = Entry.Symbol?.let { { Icon(it, null, tint = if (Entry.IsChosen) Accent else SecondaryText, modifier = Modifier.size(18.dp)) } },
				trailingIcon = if (Entry.IsChosen) ({ Icon(Glyphs.Check, null, tint = Accent, modifier = Modifier.size(IconSize.Small)) }) else null,
				onClick = {

					OnClose()
					Entry.Run()

				},
				modifier = Modifier.height(38.dp),
			)

		}
	}

}

@Composable
fun MenuButton(Symbol: ImageVector, Label: String, Entries: List<MenuEntry>, IsActive: Boolean = false, Side: Dp = 36.dp) {

	var IsOpen by remember { mutableStateOf(false) }
	Box {

		IconAction(Symbol, Label, Side = Side, IsActive = IsActive) { IsOpen = true }
		Menu(IsOpen, Entries) { IsOpen = false }

	}

}

@Composable
fun Line(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(LineColor))

@Composable
fun EmptyNote(Title: String, Detail: String, modifier: Modifier = Modifier, Symbol: ImageVector = Glyphs.MusicNote, Actions: @Composable () -> Unit = {}) {

	Column(modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {

		Icon(Symbol, null, tint = FaintText, modifier = Modifier.size(28.dp))
		Text(Title, color = LightText, style = Type.Heading)
		if (Detail.isNotBlank()) Text(Detail, color = SecondaryText, style = Type.Meta, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
		Box(Modifier.padding(top = 8.dp)) { Actions() }

	}

}

@Composable
fun Toggle(IsOn: Boolean, Label: String, OnChange: (Boolean) -> Unit) {

	val Fill by animateColorAsState(if (IsOn) Accent else DarkSurfaceVariant, Motion.Fast())
	val Shift by animateFloatAsState(if (IsOn) 1f else 0f, Motion.Normal())

	val Knob by animateColorAsState(if (IsOn && Accent.luminance() > .5f) com.sahur.app.ui.theme.OnAccent else Color.White, Motion.Fast())

	Box(Modifier.size(38.dp, 22.dp).clip(Corner.Round).background(Fill).Fade { OnChange(!IsOn) }.semantics { contentDescription = Label }) {
		Box(Modifier.padding(start = 3.dp + 16.dp * Shift, top = 3.dp).size(16.dp).background(Knob, Corner.Round))
	}

}

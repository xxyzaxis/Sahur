package com.sahur.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sahur.app.ui.theme.ColorOf
import com.sahur.app.ui.theme.HexOf

@Composable
fun ColorPicker(Value: Color, modifier: Modifier = Modifier, OnChange: (Color, Boolean) -> Unit) {

	var Hue by remember { mutableStateOf(0f) }
	var Depth by remember { mutableStateOf(0f) }
	var Level by remember { mutableStateOf(0f) }
	var Hex by remember { mutableStateOf("") }
	val Change by rememberUpdatedState(OnChange)

	LaunchedEffect(Value) {

		if (HexOf(Value) != Hex) Hex = HexOf(Value)
		if (HexOf(Color.hsv(Hue, Depth, Level)) == HexOf(Value)) return@LaunchedEffect

		val Top = maxOf(Value.red, Value.green, Value.blue)
		val Span = Top - minOf(Value.red, Value.green, Value.blue)
		Level = Top
		Depth = if (Top == 0f) 0f else Span / Top
		if (Span > 0f) Hue = when (Top) {
			Value.red -> 60f * (((Value.green - Value.blue) / Span) + 6f).mod(6f)
			Value.green -> 60f * ((Value.blue - Value.red) / Span + 2f)
			else -> 60f * ((Value.red - Value.green) / Span + 4f)
		}.coerceIn(0f, 360f)

	}

	fun Modifier.Slide(OnMove: (Float, Float) -> Unit) = pointerInput(Unit) {
		awaitEachGesture {

			fun Apply(Spot: Offset, IsKept: Boolean) {

				OnMove((Spot.x / size.width).coerceIn(0f, 1f), (Spot.y / size.height).coerceIn(0f, 1f))
				Change(Color.hsv(Hue, Depth, Level), IsKept)

			}

			var Last = awaitFirstDown().also { it.consume() }.position
			Apply(Last, false)
			drag(currentEvent.changes.first().id) {

				it.consume()
				Last = it.position
				Apply(Last, false)

			}
			Apply(Last, true)

		}
	}

	Column(modifier.width(280.dp), Arrangement.spacedBy(12.dp)) {

		Canvas(Modifier.fillMaxWidth().height(150.dp).clip(Corner.Control).Slide { X, Y ->

			Depth = X
			Level = 1f - Y

		}) {

			drawRect(Color.hsv(Hue, 1f, 1f))
			drawRect(Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
			drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))

			val Spot = Offset(Depth * size.width, (1f - Level) * size.height)
			drawCircle(Color.Black.copy(alpha = .5f), 8.dp.toPx(), Spot, style = Stroke(1.dp.toPx()))
			drawCircle(Color.White, 7.dp.toPx(), Spot, style = Stroke(2.dp.toPx()))

		}

		Canvas(Modifier.fillMaxWidth().height(16.dp).clip(Corner.Round).Slide { X, _ -> Hue = X * 360f }) {

			drawRect(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f % 360f, 1f, 1f) }))
			drawCircle(Color.White, 6.dp.toPx(), Offset((Hue / 360f * size.width).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx()), size.height / 2), style = Stroke(3.dp.toPx()))

		}

		Field(Hex, "RRGGBB", Modifier.width(130.dp), Symbol = null, Tall = 34.dp) { Typed ->

			Hex = Typed.trim().removePrefix("#").take(6).uppercase()
			ColorOf(Hex)?.let { Change(it, true) }

		}

	}

}

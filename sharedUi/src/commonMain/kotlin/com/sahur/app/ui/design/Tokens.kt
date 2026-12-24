package com.sahur.app.ui.design

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.windowWidthDp

val LocalFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

object Type {

	val Hero: TextStyle @Composable get() = Style(34, 38, FontWeight.Bold, -.02f)
	val Display: TextStyle @Composable get() = Style(26, 32, FontWeight.Bold, -.015f)
	val Title: TextStyle @Composable get() = Style(19, 24, FontWeight.Bold, -.005f)
	val Heading: TextStyle @Composable get() = Style(16, 22, FontWeight.Bold, 0f)
	val Strong: TextStyle @Composable get() = Style(14, 20, FontWeight.Bold, 0f)
	val Body: TextStyle @Composable get() = Style(14, 20, FontWeight.Medium, 0f)
	val Meta: TextStyle @Composable get() = Style(13, 18, FontWeight.Normal, .005f)
	val Micro: TextStyle @Composable get() = Style(12, 16, FontWeight.Medium, .01f)

	@Composable
	private fun Style(Size: Int, Line: Int, Weight: FontWeight, Tracking: Float): TextStyle = TextStyle(
		fontFamily = LocalFamily.current, fontSize = Size.sp, lineHeight = Line.sp, fontWeight = Weight, letterSpacing = Tracking.em,
	)

}

object Space {

	val Xs = 4.dp
	val Sm = 8.dp
	val Md = 12.dp
	val Lg = 16.dp
	val Xl = 24.dp
	val Xxl = 40.dp

	val Page: Dp @Composable get() = when {
		!IsWideWindow() -> 16.dp
		windowWidthDp() < 1100 -> 24.dp
		else -> 32.dp
	}

}

object Corner {

	val Art: Shape get() = AppShape(6.dp)
	val Control: Shape get() = AppShape(8.dp)
	val Menu: Shape get() = AppShape(12.dp)
	val Round: Shape get() = CircleShape

}

object IconSize {

	val Small = 16.dp
	val Normal = 20.dp
	val Large = 24.dp

}

object Motion {

	fun <T> Fast(): FiniteAnimationSpec<T> = Of(120)
	fun <T> Normal(): FiniteAnimationSpec<T> = Of(220)
	fun <T> Slow(): FiniteAnimationSpec<T> = Of(380)

	fun <T> Pop(): FiniteAnimationSpec<T> = if (Appearance.IsMoving) spring(.58f, 520f) else snap()

	private fun <T> Of(Millis: Int): FiniteAnimationSpec<T> = if (Appearance.IsMoving) tween(Millis, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)) else snap()

}

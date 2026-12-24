package com.sahur.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.request.ImageRequest
import com.sahur.app.platform.Log
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException

fun AccentOf(Pixels: List<Color>): Color? {

	val Weights = FloatArray(24)
	val Lightness = FloatArray(24)

	for (Pixel in Pixels) {

		val High = max(Pixel.red, max(Pixel.green, Pixel.blue))
		val Low = min(Pixel.red, min(Pixel.green, Pixel.blue))
		val Range = High - Low
		if (Range < .16f || High < .2f) continue

		val Hue = when (High) {
			Pixel.red -> (Pixel.green - Pixel.blue) / Range
			Pixel.green -> 2 + (Pixel.blue - Pixel.red) / Range
			else -> 4 + (Pixel.red - Pixel.green) / Range
		} * 60f
		val Bucket = ((Hue + 360f) % 360f / 15f).toInt().coerceIn(0, 23)
		val Weight = Range * Range * High

		Weights[Bucket] += Weight
		Lightness[Bucket] += Weight * (High + Low) / 2

	}

	val Best = Weights.indices.maxByOrNull { Weights[it] } ?: return null
	if (Weights[Best] < Pixels.size * .006f) return null

	return Color.hsl(Best * 15f + 7.5f, .82f, (Lightness[Best] / Weights[Best]).coerceIn(.64f, .74f))

}

expect fun ImageRequest.Builder.Readable(): ImageRequest.Builder

@Composable
fun FollowCoverColor(Url: String?) {

	val Context = LocalPlatformContext.current

	LaunchedEffect(Url) {

		if (Url.isNullOrBlank()) {
			Appearance.CoverAccent = null
			return@LaunchedEffect
		}

		try {

			val Image = SingletonImageLoader.get(Context).execute(ImageRequest.Builder(Context).data(Url).size(48).Readable().build()).image ?: return@LaunchedEffect
			val Bitmap = ImageBitmap(24, 24)
			CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(Bitmap), Size(24f, 24f)) {
				with(Image.asPainter(Context)) { draw(Size(24f, 24f)) }
			}

			val Map = Bitmap.toPixelMap()
			Appearance.CoverAccent = AccentOf((0 until 576).map { Map[it % 24, it / 24] })

		} catch (Error: CancellationException) {
			throw Error
		} catch (Error: Exception) {
			Log.w("CoverColor", "[CoverColor] could not read the cover: ${Error.message}")
			Appearance.CoverAccent = null
		}

	}

}

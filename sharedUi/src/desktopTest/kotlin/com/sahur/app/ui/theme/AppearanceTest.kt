package com.sahur.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sahur.app.platform.MemoryStore
import com.sahur.app.util.foldForSort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppearanceTest {

	@Test
	fun ChoicesAreKept() {

		val Store = MemoryStore()
		Appearance.Load(Store)
		Appearance.SetPalette("light")
		Appearance.SetAccent(Appearance.Accents[4])
		Appearance.SetShownSections(listOf("discover", "hero"))
		Appearance.SetCornerScale(.5f)

		Appearance.Load(MemoryStore())
		assertEquals("dark", Appearance.CurrentPalette.Id)

		Appearance.Load(Store)
		assertEquals("light", Appearance.CurrentPalette.Id)
		assertEquals(Appearance.Accents[4], Appearance.ChosenAccent)
		assertEquals(listOf("discover", "hero"), Appearance.ShownSections)
		assertEquals(.5f, Appearance.CornerScale)

		Appearance.Reset()
		assertEquals("dark", Appearance.CurrentPalette.Id)

	}

	@Test
	fun RemovedPalettesFallBack() {

		val Store = MemoryStore()
		Store.putString("appearance_theme", "ocean")
		Appearance.Load(Store)
		assertEquals("dark", Appearance.CurrentPalette.Id)

	}

	@Test
	fun EveryLookIsReadable() {

		fun Contrast(A: Color, B: Color): Float {

			val Levels = listOf(A.luminance(), B.luminance()).sorted()
			return (Levels[1] + .05f) / (Levels[0] + .05f)

		}

		Appearance.Load(MemoryStore())
		for (Look in Appearance.Palettes) {

			for (Sheet in listOf(Look.Background, Look.Surface, Look.SurfaceHigh)) {

				assertTrue(Contrast(Look.Text, Sheet) >= 7f, "${Look.Id} text")
				assertTrue(Contrast(Look.TextMuted, Sheet) >= 4.5f, "${Look.Id} muted ${Contrast(Look.TextMuted, Sheet)}")
				assertTrue(Contrast(Look.TextFaint, Sheet) >= 3f, "${Look.Id} faint ${Contrast(Look.TextFaint, Sheet)}")

			}

			Appearance.SetPalette(Look.Id)
			for (Tone in Appearance.Accents) {

				Appearance.SetAccent(Tone)
				assertTrue(Contrast(Appearance.AccentColor, Look.Surface) >= 3f, "${Look.Id} accent $Tone ${Contrast(Appearance.AccentColor, Look.Surface)}")
				assertTrue(Contrast(Appearance.OnAccentColor, Appearance.AccentColor) >= 3f, "${Look.Id} on accent $Tone")

			}

		}
		Appearance.Reset()

	}

	@Test
	fun GrayCoversKeepTheChosenAccent() {

		assertNull(AccentOf(List(100) { Color.Gray }))
		val Blue = AccentOf(List(60) { Color(0xFF1030C0) } + List(40) { Color.Black })!!
		assertTrue(Blue.blue > Blue.red && Blue.blue > .6f)

	}

	@Test
	fun AccentsAreFolded() = assertEquals("zilina cervena bjork", "Žilina Červená Björk".foldForSort())

}

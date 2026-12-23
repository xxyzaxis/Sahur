package com.sahur.app.ui.theme

import androidx.compose.ui.graphics.Color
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
		Appearance.SetPalette(Appearance.Palettes[2])
		Appearance.SetAccent(Appearance.Accents[4])
		Appearance.SetShownSections(listOf("discover", "hero"))
		Appearance.SetCornerScale(.5f)

		Appearance.Load(MemoryStore())
		assertEquals("graphite", Appearance.CurrentPalette.Id)

		Appearance.Load(Store)
		assertEquals("ocean", Appearance.CurrentPalette.Id)
		assertEquals(Appearance.Accents[4], Appearance.AccentColor)
		assertEquals(listOf("discover", "hero"), Appearance.ShownSections)
		assertEquals(.5f, Appearance.CornerScale)

		Appearance.Reset()
		assertEquals("graphite", Appearance.CurrentPalette.Id)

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

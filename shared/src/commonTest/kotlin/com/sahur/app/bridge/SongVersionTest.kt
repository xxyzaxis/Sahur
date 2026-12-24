package com.sahur.app.bridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongVersionTest {

	@Test
	fun tempoTagsAreCutAndRealTitlesAreNot() {

		assertEquals("After Dark", SongVersion.OriginalTitle("After Dark - Slowed"))
		assertEquals("After Dark", SongVersion.OriginalTitle("After Dark (Super Slowed + Reverb)"))
		assertEquals("After Dark", SongVersion.OriginalTitle("After Dark [sped up]"))
		assertEquals("After Dark", SongVersion.OriginalTitle("After Dark slowed & reverb"))
		assertEquals("целоваться", SongVersion.OriginalTitle("целоваться (замедленная версия)"))
		assertNull(SongVersion.OriginalTitle("Slowed"))
		assertNull(SongVersion.OriginalTitle("Speed Up"))
		assertNull(SongVersion.OriginalTitle("Take It Slow"))
		assertNull(SongVersion.OriginalTitle("Reverb of Love"))

	}

	@Test
	fun timingFollowsTheSpeed() {

		val Original = LyricsResult(listOf(LyricLine(10_000, "a"), LyricLine(100_000, "b")), null, "lrclib", 200)
		assertEquals(listOf(12_500L, 125_000L), SongVersion.Retime(Original, 250).synced.map { it.timeMs })
		assertTrue(SongVersion.Retime(Original.copy(SourceSec = 0), 250).synced.isEmpty())
		assertEquals("a\nb", SongVersion.Retime(Original, 900).plain)

	}

}

// sharedUi/src/desktopTest/kotlin/com/sahur/app/dj/HeuristicDjProviderTest.kt
package com.sahur.app.dj

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class HeuristicDjProviderTest {
    private val playing = DjContext(emptyList(), emptyList(), nowPlaying = "Rick Astley — Never Gonna Give You Up", queuePreview = emptyList(), language = "en")

    private suspend fun seeds(request: String) = HeuristicDjProvider().plan(playing, request).seeds

    @Test
    fun whatItDoesNotRecogniseIsStillWhatWasAskedFor() = runBlocking {
        assertEquals(listOf(DjSeed(DjSeed.Type.QUERY, "Sunset drive")), seeds(" Sunset drive "))
    }

    @Test
    fun aMoodAnArtistAndNothingAreWhatTheyWere() = runBlocking {
        assertEquals(listOf(DjSeed(DjSeed.Type.MOOD, "chill")), seeds("something chill"))
        assertEquals(listOf(DjSeed(DjSeed.Type.ARTIST, "radiohead")), seeds("more like Radiohead"))
        assertEquals(listOf(DjSeed(DjSeed.Type.TRACK, playing.nowPlaying!!)), seeds(""))
    }

	@Test
	fun russianIsUnderstoodAndAnswered() = runBlocking {

		assertEquals(listOf(DjSeed(DjSeed.Type.MOOD, "chill")), seeds("Что-нибудь спокойное"))
		assertEquals(listOf(DjSeed(DjSeed.Type.ARTIST, "кино")), seeds("похоже на Кино"))
		assertEquals("Сбавляем темп.", HeuristicDjProvider().plan(playing.copy(language = "ru"), "расслабиться").intro)

	}

}

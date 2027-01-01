package com.sahur.app.bridge

import com.sahur.app.platform.MemoryStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LyricsSettingsTest {

	@Test
	fun YouTubeJoinsAnOrderSavedBeforeItExisted() {

		val Store = MemoryStore()
		Store.putString("lyrics_provider_order", "genius:1,spotify:0,lrclib:1")
		val Entries = LyricsSettings.load(Store)

		assertEquals(listOf("genius", "spotify", "lrclib"), Entries.take(3).map { it.id })
		assertTrue(Entries.single { it.id == YouTubeLyricsProvider.id }.enabled)

	}

	@Test
	fun EveryProviderIsListedOnce() {
		assertEquals(LyricsProviders.ALL.map { it.id }.toSet(), LyricsSettings.load(MemoryStore()).map { it.id }.toSet())
	}

}

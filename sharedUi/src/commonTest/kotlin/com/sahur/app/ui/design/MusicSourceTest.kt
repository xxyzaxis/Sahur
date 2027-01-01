package com.sahur.app.ui.design

import com.sahur.app.bridge.LyricsChain
import com.sahur.app.bridge.LyricsProviders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MusicSourceTest {

	@Test
	fun ATrackSaysWhereItIsFrom() {
		assertEquals(listOf(MusicSource.Spotify, MusicSource.YouTubeMusic, null, null), listOf("4uLU6hMCjMI75M1A2tKUQC", "ytm:dQw4w9WgXcQ", "local:file:///a.mp3", null).map { MusicSource.OfTrack(it) })
	}

	@Test
	fun OnlySpotifyAndYouTubeLyricsAreNotThirdParty() {

		assertEquals(listOf("lrclib", "musixmatch", "genius", "petitlyrics"), LyricsProviders.ALL.map { it.id }.filter { IsThirdPartyLyrics(it) })
		assertFalse(IsThirdPartyLyrics(LyricsChain.LOCAL))

	}

}

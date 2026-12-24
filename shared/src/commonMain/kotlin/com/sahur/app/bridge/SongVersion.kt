package com.sahur.app.bridge

object SongVersion {

	private val _tags = setOf(
		"slowed", "sped", "spedup", "nightcore", "reverb", "reverbed", "boosted", "8d", "замедленная", "замедленный", "замедлено", "ускоренная", "ускоренный", "ускорено", "ревёрб", "реверб",
	)
	private val _fillers = setOf(
		"slow", "down", "speed", "up", "super", "ultra", "extra", "extremely", "slightly", "perfectly", "very", "tiktok", "bass", "audio", "version", "ver", "edit", "and", "n", "x", "to", "perfection", "версия", "и",
	)

	fun OriginalTitle(Title: String): String? {

		val Words = Title.trim().split(Regex("\\s+"))
		var End = Words.size
		var IsTagged = false

		while (End > 0) {

			val Parts = Words[End - 1].lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
			if (Parts.any { it !in _tags && it !in _fillers }) break
			if (Parts.any { it in _tags }) IsTagged = true
			End--

		}

		val Base = Words.take(End).joinToString(" ").trim(' ', '-', '–', '—', '(', '[', '|', ',', '+', '/')
		return Base.takeIf { IsTagged && it.isNotBlank() }

	}

	fun Retime(Found: LyricsResult, DurationSec: Int): LyricsResult {

		val AsText = Found.copy(synced = emptyList(), plain = Found.plain ?: Found.synced.joinToString("\n") { it.text }.ifBlank { null })
		if (Found.synced.isEmpty() || Found.SourceSec <= 0 || DurationSec <= 0) return AsText

		val Rate = DurationSec.toDouble() / Found.SourceSec
		if (Rate !in .55..1.9) return AsText
		return Found.copy(synced = Found.synced.map { it.copy(timeMs = (it.timeMs * Rate).toLong()) }, SourceSec = DurationSec)

	}

}

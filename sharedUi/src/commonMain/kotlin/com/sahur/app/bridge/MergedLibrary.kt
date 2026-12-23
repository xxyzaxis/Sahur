package com.sahur.app.bridge

import com.sahur.app.util.foldForSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MergedTrack(
	val Local: FullTrack?,
	val Online: FullTrack?,
	val AddedOrder: Int,
	IsLocalPreferred: Boolean,
) {

	val Track: FullTrack = (if (IsLocalPreferred) Local ?: Online else Online ?: Local)!!
	val CoverUrl: String? = Online?.effectiveCoverUrl() ?: Local?.externalUri?.takeIf { it.isNotBlank() }
	val SearchText: String = (listOf(Track.name, Track.album?.name.orEmpty()) + Track.artists.map { it.name }).joinToString(" ").foldForSort()

}

object MergedLibrary {

	suspend fun Build(Local: List<FullTrack>, Online: List<FullTrack>, IsLocalPreferred: Boolean): List<MergedTrack> = withContext(Dispatchers.Default) {

		LocalMatcher.ensureRegistered("repo", Local)

		val Songs = Online.distinctBy { it.id }
		val Matches = if (Local.isEmpty()) Songs.map { null } else LocalMatcher.MatchIds(Songs)
		val LocalById = Local.associateBy { it.id }
		val Used = HashSet<String>()

		val Merged = Songs.mapIndexed { Index, Song ->

			val File = Matches[Index]?.let { LocalById[it] }
			File?.id?.let { Used.add(it) }
			MergedTrack(File, Song, Index, IsLocalPreferred)

		}
		val Alone = Local.filter { it.id !in Used }.mapIndexed { Index, File -> MergedTrack(File, null, Songs.size + Index, IsLocalPreferred) }

		Merged.distinctBy { it.Local?.id ?: it.Online?.id } + Alone

	}

}

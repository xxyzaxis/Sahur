package com.sahur.app.player

import com.sahur.app.platform.currentTimeMillis
import com.sahur.app.platform.KeyValueStore
import com.sahur.app.bridge.FullTrack
import kotlinx.coroutines.flow.MutableStateFlow
import com.sahur.app.util.Lock
import com.sahur.app.util.locked
import com.sahur.app.util.optObject
import com.sahur.app.util.optString
import com.sahur.app.util.optStringOrNull
import com.sahur.app.util.parseArray
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlin.concurrent.Volatile

/**
 * Songs and artists the user never wants to hear (`23` §2; Spotube 6 calls it the blacklist).
 *
 * A blocked one is never added by the radio, and the queue steps over it when it moves on by
 * itself or with next/previous. Choosing it by hand still plays it: the user asked for that one
 * song, and a tap that does nothing would look like a bug.
 *
 * Kept with the name beside the id, so the list in Settings can say what it holds without a
 * request per row.
 */
object Blocklist {
    private const val KEY_TRACKS = "blocklist_tracks"
    private const val KEY_ARTISTS = "blocklist_artists"

    data class Entry(val id: String, val name: String, val detail: String = "", val Until: Long = 0) {
		fun IsActive(Now: Long = currentTimeMillis()): Boolean = Until == 0L || Now < Until
	}

    data class Lists(val tracks: List<Entry> = emptyList(), val artists: List<Entry> = emptyList()) {
        private val trackIds = tracks.associateBy { it.id }
        private val artistIds = artists.associateBy { it.id }

        fun blocksTrack(id: String?) = trackIds[id]?.IsActive() == true
        fun blocksArtist(id: String?) = artistIds[id]?.IsActive() == true

        /** Blocked itself, or by any of its artists. */
        fun blocks(trackId: String?, artistIds: List<String>): Boolean =
            blocksTrack(trackId) || artistIds.any { blocksArtist(it) }

        fun blocks(track: FullTrack): Boolean = blocks(track.id, track.artists.map { it.id })
    }

    private val _lists = MutableStateFlow(Lists())
    val lists: StateFlow<Lists> = _lists

    @Volatile private var loaded = false
    private val lock = Lock()

    fun current(prefs: KeyValueStore): Lists {
        if (!loaded) lock.locked {
            if (!loaded) {
                _lists.value = Lists(decode(prefs.getString(KEY_TRACKS)), decode(prefs.getString(KEY_ARTISTS)))
                loaded = true
            }
        }
        return _lists.value
    }

	fun Ignore(Store: KeyValueStore, Song: FullTrack, Minutes: Int?) {

		val Id = Song.id ?: return
		val Now = current(Store)
		save(Store, Now.copy(tracks = Now.tracks.filterNot { it.id == Id } + Entry(Id, Song.name, Song.artists.joinToString(", ") { it.name }, UntilOf(Minutes))))

	}

	fun IgnoreArtist(Store: KeyValueStore, Id: String, Name: String, Minutes: Int?) {

		if (Id.isBlank()) return
		val Now = current(Store)
		save(Store, Now.copy(artists = Now.artists.filterNot { it.id == Id } + Entry(Id, Name, Until = UntilOf(Minutes))))

	}

	private fun UntilOf(Minutes: Int?): Long = if (Minutes == null) 0 else currentTimeMillis() + Minutes * 60_000L

    fun toggleTrack(prefs: KeyValueStore, track: FullTrack) {
        val id = track.id ?: return
        val l = current(prefs)
        val tracks = if (l.blocksTrack(id)) l.tracks.filterNot { it.id == id }
            else l.tracks + Entry(id, track.name, track.artists.joinToString(", ") { it.name })
        save(prefs, l.copy(tracks = tracks))
    }

    fun toggleArtist(prefs: KeyValueStore, id: String, name: String) {
        if (id.isBlank()) return
        val l = current(prefs)
        val artists = if (l.blocksArtist(id)) l.artists.filterNot { it.id == id } else l.artists + Entry(id, name)
        save(prefs, l.copy(artists = artists))
    }

    private fun save(prefs: KeyValueStore, All: Lists) {
        val l = Lists(All.tracks.filter { it.IsActive() }, All.artists.filter { it.IsActive() })
        _lists.value = l
        prefs.putString(KEY_TRACKS, encode(l.tracks))
        prefs.putString(KEY_ARTISTS, encode(l.artists))
    }

    /**
     * The first index from [start] on, stepping by [step], whose track is allowed; null when the
     * rest of the queue in that direction is all blocked.
     */
    fun firstAllowed(size: Int, start: Int, step: Int, blocked: (Int) -> Boolean): Int? {
        var i = start
        while (i in 0 until size) {
            if (!blocked(i)) return i
            i += step
        }
        return null
    }

    fun encode(entries: List<Entry>): String = buildJsonArray {
        entries.forEach { addJsonObject { put("id", it.id); put("name", it.name); put("detail", it.detail); if (it.Until > 0) put("until", it.Until) } }
    }.toString()

    // An entry without an id is not one: org.json's getString threw, and the whole list read as empty.
    fun decode(raw: String?): List<Entry> = runCatching {
        val a = parseArray(raw ?: return emptyList())
        a.map { it.optObject() ?: error("not an object") }.map { o ->
            Entry(o["id"].optStringOrNull() ?: error("no id"), o["name"].optString(), o["detail"].optString(), o["until"].optString().toLongOrNull() ?: 0)
        }
    }.getOrDefault(emptyList())
}

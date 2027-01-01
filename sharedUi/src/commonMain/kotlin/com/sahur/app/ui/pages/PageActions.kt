package com.sahur.app.ui.pages

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.sahur.app.ui.toast
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.resources.play_cover_failed
import com.sahur.app.ui.resources.Res
import com.sahur.app.platform.Log
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.bridge.PlaylistRef
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.sahur.app.Screen
import com.sahur.app.bridge.BrowseSectionItem
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SpotifyImage
import com.sahur.app.player.PlaybackContext
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.screens.LibraryTab

class PageActions(
	val Host: ShellHost,
	val Play: (List<FullTrack>, Int, PlaybackContext?) -> Unit,
	val OpenLibrary: (LibraryTab) -> Unit,
) {

	fun Shuffle(Songs: List<FullTrack>, Context: PlaybackContext? = null) {

		if (Songs.isNotEmpty()) Host.player.shufflePlay(Songs, Context)

	}

	fun OpenAlbum(Id: String, Name: String, Images: List<SpotifyImage> = emptyList()) {

		if (Id.isNotBlank()) Host.navigate(Screen.AlbumDetail(Id, Name, Images))

	}

	fun OpenArtist(Id: String) {

		if (Id.isNotBlank()) Host.navigate(Screen.ArtistDetail(Id))

	}

	fun Peek(Kind: String, Id: String) = Host.spotifyRepo.Peek(Kind, Id)

	private fun PlayLoaded(Id: String, Context: PlaybackContext?, Load: suspend () -> List<FullTrack>) {

		if (ShellState.LoadingTile == Id) return
		ShellState.LoadingTile = Id
		ShellState.Scope.launch {

			val Songs = runCatching { Load() }.onFailure { Log.w("[PageActions]", "$Id could not be loaded: ${it.message}") }.getOrDefault(emptyList())
			if (ShellState.LoadingTile != Id) return@launch
			ShellState.LoadingTile = null
			if (Songs.isEmpty()) Host.spotifyRepo.platform.toast(Res.string.play_cover_failed) else Host.player.loadPlaylist(Songs, 0, context = Context)

		}

	}

	fun PlayAlbum(Id: String, Name: String, Cover: String? = null) = PlayLoaded(Id, PlaybackContext("album:$Id", Name, imageUrl = Cover.orEmpty())) {

		val Repo = Host.spotifyRepo
		SpotifyRepository.albumTracksCache[Id]?.takeIf { it.isNotEmpty() } ?: Repo.localTracks.filter { it.album?.id == Id }.ifEmpty { Repo.AlbumStart(Id).await().takeIf { it.size in 1..49 } ?: Repo.getAllAlbumTracks(Id) }

	}

	fun PlayPlaylist(Id: String, Name: String, Cover: String? = null) = PlayLoaded(Id, PlaybackContext("playlist:$Id", Name, imageUrl = Cover.orEmpty())) {

		val Repo = Host.spotifyRepo
		if (PlaylistRef.isLocal(Id)) return@PlayLoaded Repo.localPlaylistTracks(Id)

		val Songs = Repo.playlistTracksLive(Id)
		Repo.loadFullPlaylist(Id)
		withTimeoutOrNull(if (Songs.isEmpty()) 12_000 else 3_000) { snapshotFlow { !Repo.isPlaylistLoading(Id) }.first { it } }
		Songs.toList()

	}

	fun PlayArtist(Id: String, Name: String, Cover: String? = null) = PlayLoaded(Id, PlaybackContext("artist:$Id", Name, imageUrl = Cover.orEmpty())) {

		val Repo = Host.spotifyRepo
		if (Id.startsWith("local_artist:")) Repo.localTracks.filter { Song -> Song.artists.any { it.name == Id.removePrefix("local_artist:") } }
		else SpotifyRepository.artistTopTracksCache[Id]?.takeIf { it.isNotEmpty() } ?: Repo.getArtistTopTracks(Id, 10).items

	}

	fun PlayYtmAlbum(Id: String) = PlayLoaded(Id, null) { Host.ytmRepo.getAlbum(Id)?.tracks.orEmpty().map { it.toFullTrack() } }

	fun PlayYtmArtist(Id: String) = PlayLoaded(Id, null) { Host.ytmRepo.getArtist(Id)?.topTracks.orEmpty().map { it.toFullTrack() } }

	fun PlayYtmPlaylist(Id: String) = PlayLoaded(Id, null) { Host.ytmRepo.getPlaylist(Id)?.tracks.orEmpty().map { it.toFullTrack() } }

	fun Open(Item: BrowseSectionItem) = when (Item) {
		is BrowseSectionItem.PlaylistItem -> Host.navigate(Screen.PlaylistDetail(Item.playlist.id, Item.playlist.name, Item.playlist.images))
		is BrowseSectionItem.AlbumItem -> OpenAlbum(Item.album.id, Item.album.name, Item.album.images)
	}

}

class NowPlaying(val Id: String?, val IsPlaying: Boolean)

@Composable
fun RememberNow(Actions: PageActions): State<NowPlaying> {

	val State = Actions.Host.player.state.collectAsState()
	return remember { derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { State.value.currentTrack?.id to State.value.isPlaying } }.let { Pair ->
		remember { derivedStateOf { NowPlaying(Pair.value.first, Pair.value.second) } }
	}

}

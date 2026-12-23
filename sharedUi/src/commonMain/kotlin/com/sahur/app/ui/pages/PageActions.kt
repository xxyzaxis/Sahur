package com.sahur.app.ui.pages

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

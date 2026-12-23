package com.sahur.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sahur.app.Screen
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.components.MixedPlaylistDialog

@Composable
fun YouTubeLibrary(Host: ShellHost, Repo: YtMusicRepository, Query: String, CurrentTrackId: String?, OnPlay: (List<FullTrack>, Int) -> Unit, OnPasteLink: () -> Unit) {

	val Store = LocalAppPlatform.current.prefs()
	var Filter by remember { mutableStateOf("all") }
	var IsScraping by remember { mutableStateOf(Store.getString("ytm_search_mode") == "scraper") }
	var Pending by remember { mutableStateOf<FullTrack?>(null) }

	Pending?.let { Song -> MixedPlaylistDialog(Song, Host.spotifyRepo) { Pending = null } }

	YtMusicLibraryContent(
		repo = Repo, searchQuery = Query, onPasteLink = OnPasteLink, onTrackClick = OnPlay,
		onOpenAlbum = { Id, Title -> Host.navigate(Screen.YtmAlbumDetail(Id, Title)) }, onOpenArtist = { Id, Name -> Host.navigate(Screen.YtmArtistDetail(Id, Name)) },
		onOpenLocalPlaylist = { Host.navigate(Screen.YtmLocalPlaylistDetail(it)) }, onOpenPlaylist = { Id, Title -> Host.navigate(Screen.YtmPlaylistDetail(Id, Title)) },
		onAddToQueue = { Songs -> Host.player.enqueueAll(Songs) }, onGoToQueue = {}, onAddToPlaylist = { Pending = it.toFullTrack() },
		resultFilter = Filter, onFilterChanged = { Filter = it }, useScraper = IsScraping,
		onToggleScraper = {

			IsScraping = !IsScraping
			Store.putString("ytm_search_mode", if (IsScraping) "scraper" else "api")

		},
		currentTrackId = CurrentTrackId,
	)

}

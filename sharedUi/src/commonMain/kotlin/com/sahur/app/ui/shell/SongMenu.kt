package com.sahur.app.ui.shell

import androidx.compose.runtime.Composable
import com.sahur.app.Screen
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.components.TrackOptionsMenuBottomSheet
import com.sahur.app.ui.theme.Appearance

@Composable
fun SongMenu(Host: ShellHost) {

	val Song = ShellState.MenuSong ?: return
	val Remove = ShellState.MenuRemove
	val IsWide = IsWideWindow()

	TrackOptionsMenuBottomSheet(
		track = Song, spotifyRepo = Host.spotifyRepo, onDismiss = ShellState::CloseMenu,
		onAddToQueue = {

			Host.player.enqueue(Song)
			ShellState.CloseMenu()

		},
		onGoToQueue = {

			ShellState.CloseMenu()
			if (IsWide) {
				ShellState.PanelView = "queue"
				ShellState.ShowPanel(true)
			} else Host.player.state.value.currentTrack?.id?.let { Host.navigate(Screen.TrackDetail(it, openQueue = true)) }

		},
		onGoToAlbum = { Id, Name, Images ->

			ShellState.CloseMenu()
			Host.navigate(Screen.AlbumDetail(Id, Name, Images))

		},
		onGoToArtist = {

			ShellState.CloseMenu()
			Host.navigate(Screen.ArtistDetail(it))

		},
		onGoToRadio = {

			ShellState.CloseMenu()
			Host.navigate(Screen.RadioDetail(Song.id.orEmpty(), Song.name))

		},
		onRemoveFromPlaylist = Remove?.let {
			{
				it()
				ShellState.CloseMenu()
			}
		},
	)

}

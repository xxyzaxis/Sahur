package com.sahur.app.ui.shell

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.LyricsOffsetStore
import com.sahur.app.bridge.LyricsResult
import com.sahur.app.player.PlayerController
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.screens.LyricsProviderSwitcher
import com.sahur.app.ui.screens.LyricsView
import com.sahur.app.ui.theme.Appearance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LyricsHost(Player: PlayerController, Song: FullTrack, modifier: Modifier = Modifier) {

	val Services = LocalAppServices.current
	val Folder = LocalAppPlatform.current.filesDir
	val State = Player.state.collectAsState()
	val Version by LyricsOffsetStore.version.collectAsState()
	val Offset = remember(Song.id, Version) { LyricsOffsetStore.get(Folder, Song.id.orEmpty()) }
	val ListState = rememberLazyListState()

	var Result by remember(Song.id) { mutableStateOf<LyricsResult?>(null) }
	var IsLoading by remember(Song.id) { mutableStateOf(true) }
	var IsBrowsing by remember(Song.id) { mutableStateOf(false) }

	LaunchedEffect(Song.id) {

		val Id = Song.id
		if (Id != null && Player.preloadedLyricsTrackId == Id && Player.preloadedLyrics.value != null) Result = Player.preloadedLyrics.value
		else if (Id != null) try {
			Result = Services.lyrics.getLyrics(Id, Song.artists.firstOrNull()?.name.orEmpty(), Song.name, Song.durationMs / 1000)
		} catch (Error: CancellationException) {
			throw Error
		} catch (_: Exception) {
			Result = null
		}
		IsLoading = false

	}

	val Active by remember(Result, Offset) {
		derivedStateOf { Result?.synced?.takeIf { it.isNotEmpty() }?.indexOfLast { it.timeMs <= State.value.positionMs + Offset }?.coerceAtLeast(0) ?: -1 }
	}
	val Moment by remember(Result, Offset) { derivedStateOf { Result?.synced?.getOrNull(Active)?.timeMs ?: 0L } }

	LaunchedEffect(ListState) {
		ListState.interactionSource.interactions.collectLatest { Interaction ->

			if (Interaction !is DragInteraction) return@collectLatest
			IsBrowsing = true
			delay(4_000)
			IsBrowsing = false

		}
	}
	LaunchedEffect(Active, IsBrowsing) {

		if (Active < 0 || IsBrowsing) return@LaunchedEffect
		val Middle = -(ListState.layoutInfo.viewportSize.height * .32f).toInt()
		if (Appearance.IsMoving) ListState.animateScrollToItem(Active, Middle) else ListState.scrollToItem(Active, Middle)

	}

	Column(modifier) {
		LyricsProviderSwitcher(Song, Result, { Result = it }) {
			LyricsView(
				lyricsResult = Result, isLoading = IsLoading, currentPositionMs = Moment - Offset, offsetMs = Offset, listState = ListState,
				trackKey = Song.id?.let { "$it|${Result?.providerId}" }, Frame = Modifier.fillMaxSize(), OnSeek = { Player.seekTo((it - Offset).coerceAtLeast(0)) },
			)
		}
	}

}

package com.sahur.app.ui.screens

import com.sahur.app.ui.resources.dj_auto_detail
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import com.sahur.app.ui.design.OutlinedButton
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import com.sahur.app.ui.design.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.dj.DjAutoController
import com.sahur.app.dj.DjEngine
import com.sahur.app.dj.DjMode
import com.sahur.app.dj.DjSettings
import com.sahur.app.player.LocalPlayer
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.IsWideWindow
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.design.MenuButton
import com.sahur.app.ui.design.MenuEntry
import com.sahur.app.ui.design.Space
import com.sahur.app.ui.pages.PageActions
import com.sahur.app.ui.pages.RememberNow
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.util.foldForSort
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.resources.*
import kotlinx.coroutines.launch

/**
 * AI DJ screen. A text field for the natural-language request, a "Start DJ" (automix) button;
 * it shows the DJ's intro line and enqueues/plays the result.
 *
 * It does not modify the player: it uses the [onPlayTracks] (loadPlaylist) and [onEnqueueTracks]
 * (enqueueAll) lambdas that the caller wires to the player's public methods.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DjScreen(
	Actions: PageActions,
    spotifyRepo: SpotifyRepository,
    nowPlaying: FullTrack?,
    queue: List<FullTrack>,
    onPlayTracks: (List<FullTrack>) -> Unit,
    onEnqueueTracks: (List<FullTrack>) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val platform = LocalAppPlatform.current
    val services = LocalAppServices.current
    val player = LocalPlayer.current
    val scope = rememberCoroutineScope()
    val green = Accent

    var request by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf<String?>(null) }
    var resultTracks by remember { mutableStateOf<List<FullTrack>>(emptyList()) }
	var Query by remember { mutableStateOf("") }
	var Order by remember { mutableStateOf("own") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mode = remember { DjSettings.mode(platform) }
    val modeLabel = when (mode) {
        DjMode.HEURISTIC -> stringResource(Res.string.dj_mode_heuristic)
        DjMode.API -> stringResource(Res.string.dj_mode_api)
        DjMode.LOCAL -> stringResource(
            if (platform.kind == com.sahur.app.ui.AppPlatform.Kind.DESKTOP) Res.string.dj_mode_local_desktop else Res.string.dj_mode_local
        )
    }
    val emptyResultMsg = stringResource(Res.string.dj_no_results)

    // Your three most played artists of the last 30 days, for "more like …" shortcuts.
    var topArtists by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        // On-device DJ: load the model while the user is still choosing, so the first answer is
        // not the slow one (Gemini Nano: 12.5 s cold vs 6.9 s warm, measured on a POCO F8 Ultra).
        if (mode == DjMode.LOCAL) services.warmUpLocalDj()
        val now = com.sahur.app.platform.currentTimeMillis()
        topArtists = runCatching {
            com.sahur.app.metrics.ListeningTracker.stats(platform, now - 30L * 86_400_000L, now)
                .topArtists.map { it.name }.filter { it.isNotBlank() }.take(3)
        }.getOrDefault(emptyList())
    }

    fun startDj() {
        if (isLoading) return
        isLoading = true
        intro = null
        errorMsg = null
        resultTracks = emptyList()
        scope.launch {
            runCatching {
                val engine = DjEngine(platform, spotifyRepo) { services.localDjProvider() }
                engine.run(request = request, nowPlaying = nowPlaying, queue = queue)
            }.onSuccess { res ->
                intro = res.intro
                resultTracks = res.tracks
                if (res.tracks.isNotEmpty()) {
                    onPlayTracks(res.tracks)
                    services.djVoice.speak(res.intro)  // speak the intro (respects the voice toggle)
                } else {
                    errorMsg = emptyResultMsg
                }
            }.onFailure { e ->
                errorMsg = e.message ?: emptyResultMsg
            }
            isLoading = false
        }
    }

    // ── Autonomous DJ (Livi) with voice ──────────────────────────────────────────────
    val autoState by DjAutoController.state.collectAsState()
    val speech = services.rememberDjListener()
    val micUnavailableMsg = stringResource(Res.string.dj_mic_unavailable)
    val voiceLang = DjSettings.voiceLanguage(platform)

    // The user's liked songs; if not yet cached, they are fetched from the API.
    val favoritesProvider: suspend () -> List<FullTrack> = {
        spotifyRepo.likedTracks.toList().ifEmpty {
            runCatching { spotifyRepo.getSavedTracks(limit = 50).items }.getOrDefault(emptyList())
        }
    }

    fun listen() {
        speech.listen(
            languageTag = voiceLang,
            onResult = { text ->
                request = text
                val lower = text.lowercase()
                val wantsNext = listOf("siguiente", "cambia", "next", "change", "otro").any { lower.contains(it) }
                if (DjAutoController.isActive && wantsNext) DjAutoController.next() else startDj()
            },
            onError = {
                platform.toast(micUnavailableMsg)
            }
        )
    }

    // The listener asks for the microphone first where the platform needs it (Android's RECORD_AUDIO).
    fun onMicClick() {
        if (!speech.isAvailable()) {
            platform.toast(micUnavailableMsg)
            return
        }
        listen()
    }

    DisposableEffect(Unit) { onDispose { speech.stop() } }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                title = { Text(stringResource(Res.string.dj_title), color = LightText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Glyphs.ArrowBack, contentDescription = stringResource(Res.string.settings_back), tint = LightText)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
		val Auto = autoState
		val Songs = resultTracks.ifEmpty { if (Auto == null) emptyList() else queue }
		val Now by RememberNow(Actions)
		val View = Appearance.SongView
		val IsGrid = View == "grid" && Songs.isNotEmpty()
		val IsWide = IsWideWindow()
		val Edge = Space.Page
		val Side = if (IsGrid) Edge else Edge - 10.dp
		val Shown = remember(Songs, Query, Order) {

			val Words = Query.foldForSort().split(' ').filter { it.isNotBlank() }
			val Kept = Songs.filter { Song -> (Song.name + " " + Song.artists.joinToString(" ") { it.name } + " " + Song.album?.name.orEmpty()).foldForSort().let { Text -> Words.all { it in Text } } }
			when (Order) {
				"name" -> Kept.sortedBy { it.name.foldForSort() }
				"creator" -> Kept.sortedBy { it.artists.firstOrNull()?.name.orEmpty().foldForSort() }
				"length" -> Kept.sortedBy { it.durationMs }
				else -> Kept
			}

		}

		fun Start(Index: Int) {

			val At = queue.indexOf(Shown[Index])
			if (resultTracks.isEmpty() && At >= 0) player.playSpecificTrackInQueue(Shown[Index].id.orEmpty(), queueIndex = At) else Actions.Play(Shown, Index, null)

		}

		LazyVerticalGrid(
			if (IsGrid) GridCells.Adaptive((Appearance.CardSize * .82f).dp) else GridCells.Fixed(1), Modifier.fillMaxSize().padding(padding),
			contentPadding = PaddingValues(start = Side, end = Side, bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(if (IsGrid) 22.dp else 0.dp),
		) {

			item(key = "dj", span = { GridItemSpan(maxLineSpan) }) { Column(Modifier.padding(horizontal = Edge - Side).widthIn(max = 720.dp)) {

            Spacer(Modifier.height(8.dp))
            Text(stringResource(Res.string.dj_subtitle), color = SecondaryText, style = com.sahur.app.ui.design.Type.Body)
			Row(Modifier.clickable { onOpenSettings() }.padding(vertical = 6.dp), Arrangement.spacedBy(8.dp)) {

				Text(stringResource(Res.string.dj_current_mode, modeLabel), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
				Text(stringResource(Res.string.dj_change_in_settings), color = LightText, style = com.sahur.app.ui.design.Type.Meta)

			}

            Spacer(Modifier.height(16.dp))
			Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

				com.sahur.app.ui.design.Field(request, stringResource(Res.string.dj_request_hint), Modifier.weight(1f), Glyphs.AutoAwesome, Tall = 46.dp, OnSubmit = { if (!isLoading) startDj() }, Trailing = {
					com.sahur.app.ui.design.IconAction(Glyphs.Mic, stringResource(Res.string.dj_mic)) { onMicClick() }
				}) { request = it }
				com.sahur.app.ui.design.PlayButton(false, stringResource(Res.string.dj_start), 46.dp, isLoading) { if (!isLoading) startDj() }

			}
			androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {

				listOf(
					"chill" to Res.string.dj_chip_chill, "focus" to Res.string.dj_chip_focus, "party" to Res.string.dj_chip_party,
					"workout" to Res.string.dj_chip_workout, "happy" to Res.string.dj_chip_happy, "sad" to Res.string.dj_chip_sad,
				).forEach { (Query, Label) ->
					com.sahur.app.ui.design.ActionButton(stringResource(Label), IsEnabled = !isLoading) {

						request = Query
						startDj()

					}
				}
				topArtists.forEach { Name ->
					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_chip_more_like, Name), IsEnabled = !isLoading) {

						request = "more like $Name"
						startDj()

					}
				}

			}

			Row(Modifier.fillMaxWidth().padding(top = 36.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

				Column(Modifier.weight(1f)) {

					Text(stringResource(Res.string.dj_auto_start), color = LightText, style = com.sahur.app.ui.design.Type.Title)
					Text(
						if (Auto == null) stringResource(Res.string.dj_auto_detail) else if (Auto.preparing) stringResource(Res.string.dj_auto_preparing) else stringResource(Res.string.dj_auto_now, Auto.moodLabel),
						color = SecondaryText, style = com.sahur.app.ui.design.Type.Body,
					)

				}
				if (Auto == null) com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_start), Symbol = Glyphs.PlayArrow) {

					resultTracks = emptyList()
					DjAutoController.start(platform, player, services.djVoice, spotifyRepo, favoritesProvider)

				}
				else {
					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_auto_next), Symbol = Glyphs.SkipNext, IsEnabled = !Auto.preparing) { DjAutoController.next() }
					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_auto_stop), Symbol = Glyphs.Stop) { DjAutoController.stop() }
				}

			}

            // ── DJ intro ──
            intro?.let { line ->
                Spacer(Modifier.height(16.dp))
                FlatCard(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = AppShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Glyphs.AutoAwesome, null, tint = SecondaryText)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(Res.string.dj_intro_label), color = green, style = com.sahur.app.ui.design.Type.Micro)
                            Spacer(Modifier.height(3.dp))
                            Text(line, color = LightText, style = com.sahur.app.ui.design.Type.Body)
                        }
                    }
                }
            }

            errorMsg?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(msg, color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Body)
            }

			} }

			if (Songs.isNotEmpty()) item(key = "tools", span = { GridItemSpan(maxLineSpan) }) {
				Column(Modifier.fillMaxWidth().padding(horizontal = Edge - Side).padding(top = 32.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp)) {

					Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

						Text(stringResource(Res.string.dj_queue_built, Songs.size), color = LightText, style = com.sahur.app.ui.design.Type.Title, modifier = Modifier.weight(1f))
						if (resultTracks.isNotEmpty()) com.sahur.app.ui.design.IconAction(Glyphs.QueueMusic, stringResource(Res.string.dj_enqueue), Side = 40.dp, IsEnabled = !isLoading) { onEnqueueTracks(resultTracks) }
						com.sahur.app.ui.design.IconAction(Glyphs.Shuffle, stringResource(Res.string.merged_shuffle), Side = 40.dp) { Actions.Shuffle(Shown) }
						com.sahur.app.ui.design.PlayButton(false, stringResource(Res.string.shell_play), 44.dp) { if (Shown.isNotEmpty()) Start(0) }

					}
					Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

						com.sahur.app.ui.design.Field(Query, stringResource(Res.string.library_filter), if (IsWide) Modifier.width(260.dp) else Modifier.weight(1f), Tall = 36.dp) { Query = it }
						if (IsWide) Spacer(Modifier.weight(1f))
						MenuButton(Glyphs.Sort, stringResource(Res.string.page_order), listOf("own" to Res.string.order_own, "name" to Res.string.merged_order_title, "creator" to Res.string.merged_order_artist, "length" to Res.string.merged_order_length).map { (Key, Label) ->
							MenuEntry(stringResource(Label), null, Order == Key) { Order = Key }
						}, IsActive = Order != "own")

						val Views = listOf(Triple("grid", Glyphs.Grid, Res.string.view_grid), Triple("compact", Glyphs.ListCompact, Res.string.view_compact), Triple("detailed", Glyphs.Rows, Res.string.view_detailed))
						MenuButton(Views.firstOrNull { it.first == View }?.second ?: Glyphs.Rows, stringResource(Res.string.view_change), Views.map { (Key, Symbol, Label) ->
							MenuEntry(stringResource(Label), Symbol, View == Key) { Appearance.SetSongView(Key) }
						})

					}

				}
			}

			itemsIndexed(Shown, key = { Index, Song -> "$Index|${Song.id}" }) { Index, Song ->
				if (IsGrid) com.sahur.app.ui.design.SongTile(Song, Song.effectiveCoverUrl()) { Start(Index) }
				else com.sahur.app.ui.design.TrackRow(
					Song, null, Now.Id != null && Now.Id == Song.id, Now.IsPlaying, IsCompact = View == "compact", OnArtist = Actions::OpenArtist,
					OnAlbum = { Song.album?.let { Actions.OpenAlbum(it.id, it.name, it.images) } }, OnMenu = { ShellState.OpenMenu(Song) },
				) { Start(Index) }
			}

		}

	}

}

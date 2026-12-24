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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.sahur.app.ui.LocalAppPlatform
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = com.sahur.app.ui.design.Space.Page)
                .widthIn(max = 720.dp)
        ) {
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

			val Auto = autoState
			Row(Modifier.fillMaxWidth().padding(top = 36.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

				Column(Modifier.weight(1f)) {

					Text(stringResource(Res.string.dj_auto_start), color = LightText, style = com.sahur.app.ui.design.Type.Title)
					Text(
						if (Auto == null) stringResource(Res.string.dj_auto_detail) else if (Auto.preparing) stringResource(Res.string.dj_auto_preparing) else stringResource(Res.string.dj_auto_now, Auto.moodLabel),
						color = SecondaryText, style = com.sahur.app.ui.design.Type.Body,
					)

				}
				if (Auto == null) com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_start), Symbol = Glyphs.PlayArrow) { DjAutoController.start(platform, player, services.djVoice, spotifyRepo, favoritesProvider) }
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

            // ── Result: the generated queue, with the currently playing track highlighted ──
            if (resultTracks.isNotEmpty()) {
				Row(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {

					Text(stringResource(Res.string.dj_queue_built, resultTracks.size), color = LightText, style = com.sahur.app.ui.design.Type.Title, modifier = Modifier.weight(1f))
					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.dj_enqueue), Symbol = Glyphs.QueueMusic, IsEnabled = !isLoading) { onEnqueueTracks(resultTracks) }

				}
				resultTracks.take(50).forEach { Song ->

					val IsNow = nowPlaying?.id != null && Song.id == nowPlaying.id
					Row(Modifier.fillMaxWidth().height(54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

						com.sahur.app.ui.design.Art(Song.album?.images?.lastOrNull()?.url, Modifier.size(40.dp))
						Column(Modifier.weight(1f)) {

							Text(Song.name, color = if (IsNow) com.sahur.app.ui.theme.Accent else LightText, style = com.sahur.app.ui.design.Type.Strong, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
							Text(Song.artists.joinToString(", ") { it.name }, color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

						}

					}

				}
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

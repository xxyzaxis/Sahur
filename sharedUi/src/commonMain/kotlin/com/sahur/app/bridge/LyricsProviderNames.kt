// sharedUi/src/commonMain/kotlin/com/sahur/app/bridge/LyricsProviderNames.kt
package com.sahur.app.bridge

import androidx.compose.runtime.Composable
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.lyrics_provider_file
import com.sahur.app.ui.resources.lyrics_provider_genius
import com.sahur.app.ui.resources.lyrics_provider_lrclib
import com.sahur.app.ui.resources.lyrics_provider_musixmatch
import com.sahur.app.ui.resources.lyrics_provider_petitlyrics
import com.sahur.app.ui.resources.lyrics_provider_spotify
import com.sahur.app.ui.resources.ytm_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A lyrics provider's name as the app shows it, by its [LyricsChain] id; null for an unknown one. */
fun lyricsProviderNameRes(id: String): StringResource? = when (id) {
    SpotifyLyricsProvider.id -> Res.string.lyrics_provider_spotify
    YouTubeLyricsProvider.id -> Res.string.ytm_title
    LrcLibProvider.id -> Res.string.lyrics_provider_lrclib
    MusixmatchProvider.id -> Res.string.lyrics_provider_musixmatch
    GeniusProvider.id -> Res.string.lyrics_provider_genius
    PetitLyricsProvider.id -> Res.string.lyrics_provider_petitlyrics
    LyricsChain.LOCAL -> Res.string.lyrics_provider_file
    else -> null
}

/** Every provider's name, resolved in the app's language: id to name. */
@Composable
fun lyricsProviderNames(): Map<String, String> =
    listOf(
        SpotifyLyricsProvider.id, YouTubeLyricsProvider.id, LrcLibProvider.id, MusixmatchProvider.id, GeniusProvider.id,
        PetitLyricsProvider.id, LyricsChain.LOCAL,
    ).associateWith { id -> stringResource(checkNotNull(lyricsProviderNameRes(id))) }

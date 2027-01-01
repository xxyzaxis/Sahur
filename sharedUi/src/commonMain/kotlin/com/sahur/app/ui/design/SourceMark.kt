package com.sahur.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.LyricsChain
import com.sahur.app.bridge.LyricsResult
import com.sahur.app.bridge.SpotifyLyricsProvider
import com.sahur.app.bridge.TrackRef
import com.sahur.app.bridge.YouTubeLyricsProvider
import com.sahur.app.bridge.lyricsProviderNameRes
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.lyrics_credit
import com.sahur.app.ui.resources.lyrics_third_party
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import org.jetbrains.compose.resources.stringResource

enum class MusicSource(val Label: String, val Tint: Color, Shape: String) {

	Spotify("Spotify", Color(0xFF1ED760), "M12 0C5.4 0 0 5.4 0 12s5.4 12 12 12 12-5.4 12-12S18.66 0 12 0zm5.521 17.34c-.24.359-.66.48-1.021.24-2.82-1.74-6.36-2.101-10.561-1.141-.418.122-.779-.179-.899-.539-.12-.421.18-.78.54-.9 4.56-1.021 8.52-.6 11.64 1.32.42.18.479.659.301 1.02zm1.44-3.3c-.301.42-.841.6-1.262.3-3.239-1.98-8.159-2.58-11.939-1.38-.479.12-1.02-.12-1.14-.6-.12-.48.12-1.021.6-1.141C9.6 9.9 15 10.561 18.72 12.84c.361.181.54.78.241 1.2zm.12-3.36C15.24 8.4 8.82 8.16 5.16 9.301c-.6.179-1.2-.181-1.38-.721-.18-.601.18-1.2.72-1.381 4.26-1.26 11.28-1.02 15.721 1.621.539.3.719 1.02.419 1.56-.299.421-1.02.599-1.559.3z"),
	YouTubeMusic("YouTube Music", Color(0xFFFF0033), "M12 0C5.376 0 0 5.376 0 12s5.376 12 12 12 12-5.376 12-12S18.624 0 12 0zm0 19.104c-3.924 0-7.104-3.18-7.104-7.104S8.076 4.896 12 4.896s7.104 3.18 7.104 7.104-3.18 7.104-7.104 7.104zm0-13.332c-3.432 0-6.228 2.796-6.228 6.228S8.568 18.228 12 18.228s6.228-2.796 6.228-6.228S15.432 5.772 12 5.772zM9.684 15.54V8.46L15.816 12l-6.132 3.54z"),
	YouTube("YouTube", Color(0xFFFF0033), "M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z");

	val Logo: ImageVector by lazy {
		ImageVector.Builder(Label, 24.dp, 24.dp, 24f, 24f).addPath(PathParser().parsePathString(Shape).toNodes(), fill = SolidColor(Color.Black)).build()
	}

	companion object {

		fun OfTrack(Id: String?): MusicSource? = when {
			TrackRef.isSpotify(Id) -> Spotify
			TrackRef.isYtm(Id) -> YouTubeMusic
			else -> null
		}

		fun OfLyrics(ProviderId: String?): MusicSource? = when (ProviderId) {
			SpotifyLyricsProvider.id -> Spotify
			YouTubeLyricsProvider.id -> YouTubeMusic
			else -> null
		}

	}

}

fun IsThirdPartyLyrics(ProviderId: String): Boolean = ProviderId != LyricsChain.LOCAL && MusicSource.OfLyrics(ProviderId) == null

@Composable
fun SourceMark(Source: MusicSource, modifier: Modifier = Modifier, Side: Dp = 14.dp) = Icon(Source.Logo, Source.Label, tint = Source.Tint, modifier = modifier.size(Side))

@Composable
fun SourceBadge(Source: MusicSource, modifier: Modifier = Modifier) {
	Box(modifier.background(Color.Black.copy(alpha = .72f), Corner.Round).padding(5.dp)) { SourceMark(Source) }
}

@Composable
fun LyricsSourceMark(Result: LyricsResult, modifier: Modifier = Modifier) {

	val Id = Result.providerId
	if (Id != null) {

		val Source = MusicSource.OfLyrics(Id)
		val Name = lyricsProviderNameRes(Id)?.let { stringResource(it) } ?: Id
		val Credit = Result.Credit
		val Notes = listOfNotNull(
			if (Credit != null) stringResource(Res.string.lyrics_credit, Credit) else null,
			if (IsThirdPartyLyrics(Id)) stringResource(Res.string.lyrics_third_party) else null,
		)

		Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

			if (Source != null) SourceMark(Source, Side = 16.dp) else Text(Name, color = LightText, style = Type.Meta, maxLines = 1)
			if (Notes.isNotEmpty()) Text(Notes.joinToString("  ·  "), color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

		}

	}

}

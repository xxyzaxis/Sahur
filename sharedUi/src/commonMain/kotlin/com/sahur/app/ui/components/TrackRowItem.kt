package com.sahur.app.ui.components

import com.sahur.app.bridge.effectiveCoverUrl
import androidx.compose.runtime.collectAsState
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.sahur.app.ui.resources.*
import com.sahur.app.bridge.FullTrack

@Composable
fun TrackRowItem(
    index: Int,
    track: FullTrack,
    fallbackCoverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLiked: Boolean = false,
    isCurrentTrack: Boolean = false,
    /**
     * Heard all the way through, within this context — point I.
     *
     * Shown in place of the track number, which is the one slot on the row that is already a fixed
     * width and already about position. The number goes back the moment the track is the one
     * playing: "where am I" beats "have I heard this" when both want to say something.
     */
    isListened: Boolean = false,
    onLikeToggle: (() -> Unit)? = null,
    isScrollbarDragging: Boolean = false,
    onMoreClick: (() -> Unit)? = null
) {

	com.sahur.app.ui.design.TrackRow(
		track, index, isCurrentTrack, isCurrentTrack && com.sahur.app.player.LocalPlayer.current.state.collectAsState().value.isPlaying, modifier.padding(horizontal = com.sahur.app.ui.design.Space.Page - 10.dp),
		CoverUrl = fallbackCoverUrl ?: track.effectiveCoverUrl(), IsHeard = isListened, OnMenu = onMoreClick ?: {}, OnClick = onClick,
	)

}

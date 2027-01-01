package com.sahur.app.ui.design

import com.sahur.app.ui.toast
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.TrackRef
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.theme.Appearance
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.FaintText
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.windowWidthDp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

fun Modifier.OnSecondaryClick(Run: () -> Unit): Modifier = pointerInput(Run) {
	awaitPointerEventScope {
		while (true) {

			val Event = awaitPointerEvent()
			if (Event.type != PointerEventType.Press || !Event.buttons.isSecondaryPressed || Event.changes.any { it.isConsumed }) continue
			Event.changes.forEach { it.consume() }
			Run()

		}
	}
}

@Composable
fun PlayingBars(IsPlaying: Boolean, modifier: Modifier = Modifier) {

	val Tint = Accent
	val Phase = if (IsPlaying && Appearance.IsMoving) rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse)).value else .4f

	Box(modifier.size(14.dp).drawBehind {
		listOf(.35f + .6f * Phase, 1f - .7f * Phase, .5f + .4f * (1 - Phase)).forEachIndexed { Index, Tall ->

			val Wide = size.width / 5
			drawRoundRect(Tint, Offset(Index * Wide * 2, size.height * (1 - Tall)), Size(Wide, size.height * Tall), CornerRadius(Wide / 2))

		}
	})

}

@Composable
fun TrackRow(
	Song: FullTrack,
	Index: Int?,
	IsCurrent: Boolean,
	IsPlaying: Boolean,
	modifier: Modifier = Modifier,
	CoverUrl: String? = Song.effectiveCoverUrl(),
	HasCover: Boolean = true,
	HasAlbum: Boolean = true,
	HasArtist: Boolean = true,
	IsCompact: Boolean = false,
	Note: String? = null,
	IsOnDevice: Boolean = TrackRef.isLocal(Song.id),
	IsHeard: Boolean = false,
	Source: MusicSource? = null,
	OnArtist: ((String) -> Unit)? = null,
	OnAlbum: (() -> Unit)? = null,
	OnMenu: () -> Unit,
	OnClick: () -> Unit,
) {

	val Touched = remember { MutableInteractionSource() }
	val IsHovered by Touched.collectIsHoveredAsState()
	val Folder = LocalAppPlatform.current.filesDir
	val Scope = rememberCoroutineScope()
	val Width = windowWidthDp()
	val Ignored by com.sahur.app.player.Blocklist.lists.collectAsState()
	val IsIgnored = Ignored.blocksTrack(Song.id)
	LaunchedEffect(IsHovered, Song.id) {

		if (!IsHovered) return@LaunchedEffect
		kotlinx.coroutines.delay(120)
		com.sahur.app.ui.shell.ShellState.Player?.Prepare(Song)

	}
	var IsOpen by remember { mutableStateOf(false) }
	val Swipe = remember { androidx.compose.animation.core.Animatable(0f) }
	val Touch = androidx.compose.ui.platform.LocalHapticFeedback.current
	val Platform = LocalAppPlatform.current
	val Queueing = if (Width >= 700) Modifier else Modifier.drawBehind {
		if (Swipe.value > 0f) drawRect(com.sahur.app.ui.theme.Appearance.AccentColor.copy(alpha = (Swipe.value / 72.dp.toPx()).coerceIn(0f, 1f) * .9f), size = Size(Swipe.value, size.height))
	}.graphicsLayer { translationX = Swipe.value }.pointerInput(Song.id) {

		val Enough = 72.dp.toPx()
		detectHorizontalDragGestures(
			onDragEnd = {
				Scope.launch {

					if (Swipe.value >= Enough) {
						com.sahur.app.ui.shell.ShellState.Player?.enqueue(Song)
						Platform.toast(Res.string.queue_added)
					}
					Swipe.animateTo(0f, Motion.Pop())

				}
			},
			onDragCancel = { Scope.launch { Swipe.animateTo(0f, Motion.Pop()) } },
		) { Change, Amount ->

			val Next = (Swipe.value + Amount * if (Swipe.value > Enough) .35f else 1f).coerceAtLeast(0f)
			if (Next > 0f) Change.consume()
			if (Swipe.value < Enough && Next >= Enough) Touch.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
			Scope.launch { Swipe.snapTo(Next) }

		}

	}

	Row(
		modifier.then(Queueing).graphicsLayer { alpha = if (IsIgnored) .5f else 1f }.fillMaxWidth().height(if (IsCompact) (com.sahur.app.ui.theme.Appearance.RowHeight * .68f).dp else com.sahur.app.ui.theme.Appearance.RowHeight.dp).hoverable(Touched).OnSecondaryClick(OnMenu)
			.Press(IsSelected = false, OnSecondary = OnMenu, OnClick = OnClick).padding(horizontal = 10.dp),
		Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
	) {

		if (Index != null) Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
			when {
				IsHovered -> Icon(if (IsCurrent && IsPlaying) Glyphs.Pause else Glyphs.PlayArrow, null, tint = LightText, modifier = Modifier.size(14.dp))
				IsCurrent -> PlayingBars(IsPlaying)
				else -> Text("$Index", color = FaintText, style = Type.Meta, textAlign = TextAlign.Center)
			}
		}
		if (HasCover && !IsCompact) {

			val Zoom by animateFloatAsState(if (IsHovered) 1.07f else 1f, Motion.Pop())
			Art(CoverUrl, Modifier.size((com.sahur.app.ui.theme.Appearance.RowHeight * .74f).dp).graphicsLayer {

				scaleX = Zoom
				scaleY = Zoom

			})

		}

		Column(Modifier.weight(1.5f)) {

			Text(Song.name, color = if (IsCurrent) Accent else LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
			if (HasArtist && !IsCompact) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {

				if (Source != null) SourceMark(Source)
				Artists(Song, OnArtist.takeIf { Width >= 700 }, Modifier.weight(1f))

			}

		}
		if (HasArtist && IsCompact && Width >= 700) Box(Modifier.weight(1f)) { Artists(Song, OnArtist) }
		if (HasAlbum && Width >= 1000) Text(
			Song.album?.name.orEmpty(), color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f).then(if (OnAlbum != null) Modifier.Fade(OnClick = OnAlbum) else Modifier),
		)
		if (Note != null && Width >= 1200) Text(Note, color = FaintText, style = Type.Meta, maxLines = 1, modifier = Modifier.width(96.dp))
		if (IsHeard) Icon(Glyphs.Check, stringResource(Res.string.page_heard), tint = FaintText, modifier = Modifier.size(14.dp))
		if (IsOnDevice && Width >= 700) Icon(Glyphs.Computer, stringResource(Res.string.merged_filter_local), tint = FaintText, modifier = Modifier.size(14.dp))

		if (Width >= 1000) Box(Modifier.size(28.dp)) {
			if (IsHovered || IsOpen || IsIgnored) {

				IconAction(Glyphs.Block, stringResource(Res.string.ignore_song), Side = 28.dp, Glyph = IconSize.Small, IsActive = IsIgnored) { IsOpen = true }
				if (IsOpen) Menu(true, com.sahur.app.ui.components.IgnoreEntries(Song)) { IsOpen = false }

			}
		}

		val IsSaved = TrackFavorites.isSaved(Folder, Song)
		if (IsSaved || Width >= 700) Box(Modifier.size(28.dp)) {
			if (IsSaved || IsHovered) IconAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), Side = 28.dp, Glyph = IconSize.Small, IsActive = IsSaved) {
				Scope.launch { TrackFavorites.toggle(Folder, Song) }
			}
		}
		if (Song.durationMs > 0 && Width >= 700) Text(formatMinSec(Song.durationMs / 60_000L, Song.durationMs / 1000L % 60), color = SecondaryText, style = Type.Meta, textAlign = TextAlign.End, modifier = Modifier.width(38.dp))
		IconAction(Glyphs.MoreHoriz, stringResource(Res.string.shell_more), Side = if (Width < 700) 40.dp else 28.dp, Glyph = IconSize.Small, Tint = if (IsHovered) LightText else FaintText, OnClick = OnMenu)

	}

}

@Composable
fun LinkText(Label: String, Ink: Color, Style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, Lines: Int = 1, OnClick: (() -> Unit)?) {

	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val Shade by androidx.compose.animation.animateColorAsState(if (IsHovered && OnClick != null) LightText else Ink, Motion.Fast())

	Text(
		Label, color = Shade, style = Style, maxLines = Lines, overflow = TextOverflow.Ellipsis,
		textDecoration = if (IsHovered && OnClick != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
		modifier = if (OnClick == null) modifier else modifier.focusProperties { canFocus = com.sahur.app.ui.shell.ShellState.IsKeyboardUsed }.combinedClickable(Source, null, onClick = OnClick).pointerHoverIcon(PointerIcon.Hand),
	)

}

@Composable
fun Artists(Song: FullTrack, OnArtist: ((String) -> Unit)?, modifier: Modifier = Modifier, Style: androidx.compose.ui.text.TextStyle = Type.Meta) {
	Row(modifier) {
		Song.artists.forEachIndexed { Index, Item ->

			LinkText(Item.name, SecondaryText, Style, if (Index == Song.artists.lastIndex) Modifier.weight(1f, fill = false) else Modifier, OnClick = if (OnArtist == null || Item.id.isBlank()) null else ({ OnArtist(Item.id) }))
			if (Index < Song.artists.lastIndex) Text(", ", color = SecondaryText, style = Style, maxLines = 1)

		}
	}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtTile(
	Title: String,
	Detail: String,
	Url: String?,
	modifier: Modifier = Modifier,
	IsRound: Boolean = false,
	Ratio: Float = 1f,
	Fallback: androidx.compose.ui.graphics.vector.ImageVector = Glyphs.Album,
	OnPlay: (() -> Unit)? = null,
	PlayId: String? = null,
	OnPeek: (() -> Unit)? = null,
	OnMenu: (() -> Unit)? = null,
	Extras: (@Composable androidx.compose.foundation.layout.BoxScope.(Boolean) -> Unit)? = null,
	OnClick: () -> Unit,
) {

	val ArtShape = Corner.Art
	val Source = remember { MutableInteractionSource() }
	val IsHovered by Source.collectIsHoveredAsState()
	val IsPressed by Source.collectIsPressedAsState()
	LaunchedEffect(IsHovered, PlayId) {

		if (!IsHovered || OnPeek == null) return@LaunchedEffect
		kotlinx.coroutines.delay(120)
		OnPeek()

	}
	val Shade by animateFloatAsState(if (IsHovered) 1f else 0f, Motion.Fast())
	val Lift by animateFloatAsState(if (IsPressed) -.5f else if (IsHovered) 1f else 0f, Motion.Pop())

	Column(
		modifier.hoverable(Source).then(if (OnMenu != null) Modifier.OnSecondaryClick(OnMenu) else Modifier).pointerHoverIcon(PointerIcon.Hand).combinedClickable(Source, null, onLongClick = OnMenu, onClick = OnClick),
		Arrangement.spacedBy(2.dp), if (IsRound) Alignment.CenterHorizontally else Alignment.Start,
	) {

		Box(Modifier.fillMaxWidth().aspectRatio(Ratio).graphicsLayer {

			val Scale = 1f + Lift * (7.dp.toPx() / size.width.coerceAtLeast(1f))
			scaleX = Scale
			scaleY = Scale
			translationY = -Lift.coerceAtLeast(0f) * 3.dp.toPx()
			shadowElevation = Lift.coerceAtLeast(0f) * 14.dp.toPx()
			shape = if (IsRound) Corner.Round else ArtShape

		}) {

			Art(Url, Modifier.fillMaxSize(), IsRound, if (IsRound) Glyphs.Person else Fallback)
			if (Shade > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = Shade * .28f }.background(Color.Black, if (IsRound) Corner.Round else Corner.Art))
			val IsBusy = PlayId != null && com.sahur.app.ui.shell.ShellState.LoadingTile == PlayId
			val Rise by animateFloatAsState(if (IsHovered || IsBusy) 1f else 0f, Motion.Pop())
			if (OnPlay != null && Rise > .01f) Box(Modifier.align(if (IsRound) Alignment.Center else Alignment.BottomEnd).padding(10.dp).graphicsLayer {

				alpha = Rise.coerceIn(0f, 1f)
				translationY = (1f - Rise) * 14.dp.toPx()
				scaleX = .7f + Rise * .3f
				scaleY = .7f + Rise * .3f

			}) {
				PlayButton(false, stringResource(Res.string.shell_play), 44.dp, IsBusy, OnPlay)
			}
			Extras?.invoke(this, IsHovered)

		}
		Text(Title, color = LightText, style = Type.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
		if (Detail.isNotBlank()) Text(Detail, color = SecondaryText, style = Type.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)

	}

}

@Composable
private fun CoverAction(Symbol: androidx.compose.ui.graphics.vector.ImageVector, Label: String, IsOn: Boolean = false, OnClick: () -> Unit) {
	val Pop = PopOnChange(IsOn)
	Box(Modifier.size(34.dp).graphicsLayer {

		scaleX = Pop()
		scaleY = Pop()

	}.background(Color.Black.copy(alpha = .62f), Corner.Round).Press(Corner.Round, OnClick = OnClick), Alignment.Center) {
		Icon(Symbol, Label, tint = if (IsOn) Accent else Color.White, modifier = Modifier.size(17.dp))
	}
}

@Composable
fun SongTile(Song: FullTrack, Url: String?, modifier: Modifier = Modifier, OnClick: () -> Unit) {

	val Folder = LocalAppPlatform.current.filesDir
	val Scope = rememberCoroutineScope()
	val IsSaved = TrackFavorites.isSaved(Folder, Song)
	val Ignored by com.sahur.app.player.Blocklist.lists.collectAsState()
	val IsIgnored = Ignored.blocksTrack(Song.id)
	val Times = com.sahur.app.ui.components.IgnoreEntries(Song)
	var IsOpen by remember { mutableStateOf(false) }

	ArtTile(
		Song.name, Song.artists.joinToString(", ") { it.name }, Url, modifier.graphicsLayer { alpha = if (IsIgnored) .45f else 1f },
		OnMenu = { com.sahur.app.ui.shell.ShellState.OpenMenu(Song) },
		OnPeek = { com.sahur.app.ui.shell.ShellState.Player?.Prepare(Song) },
		Extras = { IsHovered ->
			Row(Modifier.align(Alignment.BottomEnd).padding(8.dp), Arrangement.spacedBy(6.dp)) {

				if (IsHovered || IsOpen || IsIgnored) Box {

					CoverAction(Glyphs.Block, stringResource(Res.string.ignore_song), IsIgnored) { IsOpen = true }
					Menu(IsOpen, Times) { IsOpen = false }

				}
				if (IsHovered || IsOpen || IsSaved) CoverAction(if (IsSaved) Glyphs.Favorite else Glyphs.FavoriteBorder, stringResource(Res.string.shell_like), IsSaved) { Scope.launch { TrackFavorites.toggle(Folder, Song) } }

			}
		},
		OnClick = OnClick,
	)

}

@Composable
fun Shelf(Title: String, modifier: Modifier = Modifier, Gap: Dp = 20.dp, OnAll: (() -> Unit)? = null, Source: Any? = null, Items: LazyListScope.() -> Unit) {

	val State = androidx.compose.runtime.key(Source) { rememberLazyListState() }
	val Scope = rememberCoroutineScope()
	val Edge = Space.Page

	var HasEntered by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(!com.sahur.app.ui.theme.Appearance.IsMoving) }
	val Enter by animateFloatAsState(if (HasEntered) 1f else 0f, Motion.Slow())
	LaunchedEffect(Unit) { HasEntered = true }

	Column(modifier.fillMaxWidth().graphicsLayer {

		alpha = Enter
		translationY = (1f - Enter) * 18.dp.toPx()

	}, Arrangement.spacedBy(0.dp)) {

		SectionHeader(Title, Modifier.padding(horizontal = Edge)) {

			if (OnAll != null) Text(stringResource(Res.string.design_show_all), color = SecondaryText, style = Type.Strong, modifier = Modifier.Press(OnClick = OnAll).padding(horizontal = 10.dp, vertical = 6.dp))
			if (windowWidthDp() >= 700 && (State.canScrollBackward || State.canScrollForward)) {

				IconAction(Glyphs.ChevronLeft, stringResource(Res.string.shell_previous), Side = 30.dp, IsEnabled = State.canScrollBackward) { Scope.launch { State.animateScrollBy(-State.layoutInfo.viewportSize.width * .8f, Motion.Slow()) } }
				IconAction(Glyphs.ChevronRight, stringResource(Res.string.shell_next), Side = 30.dp, IsEnabled = State.canScrollForward) { Scope.launch { State.animateScrollBy(State.layoutInfo.viewportSize.width * .8f, Motion.Slow()) } }

			}

		}
		LazyRow(state = State, contentPadding = PaddingValues(start = Edge, end = Edge, top = 10.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(Gap), content = Items)

	}

}

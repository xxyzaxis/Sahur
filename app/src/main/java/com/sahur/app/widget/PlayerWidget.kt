package com.sahur.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil3.request.allowHardware
import coil3.toBitmap
import com.sahur.app.MainActivity
import com.sahur.app.R
import com.sahur.app.bridge.CoreRequests
import com.sahur.app.bridge.TrackFavorites
import com.sahur.app.bridge.effectiveCoverUrl
import com.sahur.app.player.AudioPlayerService
import com.sahur.app.player.AudioPlayerState
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.util.deviceZoneOffsetsJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class PlayerWidget : GlanceAppWidget() {

	override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 48.dp), DpSize(110.dp, 110.dp), DpSize(230.dp, 48.dp), DpSize(230.dp, 110.dp), DpSize(230.dp, 190.dp)))

	override suspend fun provideGlance(context: Context, id: GlanceId) {

		val Flow = AudioPlayerService.instance?.state ?: MutableStateFlow(AudioPlayerState())
		val Kept = context.getSharedPreferences("widget", Context.MODE_PRIVATE)

		provideContent {

			val State by Flow.collectAsState()
			val Song = State.currentTrack
			val Title = Song?.name?.ifBlank { null } ?: Kept.getString("title", null) ?: context.getString(R.string.app_name)
			val Artist = Song?.artists?.joinToString(", ") { it.name } ?: Kept.getString("artist", null).orEmpty()
			val CoverUrl = if (Song != null) Song.effectiveCoverUrl() else Kept.getString("cover", null)
			val IsSaved = Song != null && TrackFavorites.isSaved(com.sahur.app.ui.AndroidAppPlatform(context).filesDir, Song)

			var Cover by remember { mutableStateOf<Bitmap?>(null) }
			var Recents by remember { mutableStateOf<List<Triple<String, String, Bitmap?>>>(emptyList()) }

			LaunchedEffect(CoverUrl) {

				Cover = CoverUrl?.let { LoadCover(context, it, 320) }
				if (Song != null) Kept.edit().putString("title", Title).putString("artist", Artist).putString("cover", CoverUrl).apply()

			}
			LaunchedEffect(Song?.id) {

				val Fresh = if (AudioPlayerService.instance == null) null else runCatching {
					CoreRequests.listenAgain(deviceZoneOffsetsJson(), songs = 0, shortcuts = 12).shortcuts.filter { !it.youtubeMusic && it.imageUrl.isNotBlank() }.take(4)
				}.getOrNull()
				if (!Fresh.isNullOrEmpty()) Kept.edit().putString("recents", JSONArray(Fresh.map { JSONObject().put("link", "sahur://${it.kind}/${it.id}").put("name", it.name).put("image", it.imageUrl) }).toString()).apply()

				val Saved = runCatching { JSONArray(Kept.getString("recents", "[]")) }.getOrDefault(JSONArray())
				Recents = (0 until Saved.length()).map { Saved.getJSONObject(it) }.map { Triple(it.getString("link"), it.getString("name"), LoadCover(context, it.getString("image"), 160)) }

			}

			val Back = remember(Cover) {

				val Pixel = Cover?.let { Bitmap.createScaledBitmap(it, 1, 1, true).getPixel(0, 0) } ?: return@remember DarkSurface
				val Tone = FloatArray(3)
				android.graphics.Color.colorToHSV(Pixel, Tone)
				Tone[1] = (Tone[1] * 1.1f).coerceAtMost(.62f)
				Tone[2] = Tone[2].coerceIn(.2f, .36f)
				Color(android.graphics.Color.HSVToColor(Tone))

			}

			val Size = LocalSize.current
			val Toggle = actionRunCallback<ToggleAction>()
			val Symbol = if (State.isPlaying) R.drawable.widget_pause else R.drawable.widget_play
			val Label = if (State.isPlaying) R.string.tile_pause else R.string.tile_play

			Box(GlanceModifier.fillMaxSize().background(Back).cornerRadius(22.dp).clickable(actionStartActivity<MainActivity>())) {
				when {

					Size.width < 200.dp && Size.height >= 100.dp -> {

						Cover?.let { Image(ImageProvider(it), null, GlanceModifier.fillMaxSize(), ContentScale.Crop) }
						Box(GlanceModifier.fillMaxSize().padding(10.dp), Alignment.BottomEnd) { Round(Symbol, Label, 44.dp, Toggle) }

					}

					Size.height < 100.dp -> Row(GlanceModifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {

						Picture(Cover, 44.dp)
						Names(Title, if (Size.width < 200.dp) "" else Artist, GlanceModifier.defaultWeight().padding(horizontal = 10.dp))
						if (Size.width >= 200.dp) Control(R.drawable.widget_previous, R.string.widget_previous, 40.dp, actionRunCallback<PreviousAction>())
						Control(Symbol, Label, 44.dp, Toggle)
						if (Size.width >= 200.dp) Control(R.drawable.widget_next, R.string.widget_next, 40.dp, actionRunCallback<NextAction>())

					}

					else -> Column(GlanceModifier.fillMaxSize().padding(12.dp)) {

						Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {

							Picture(Cover, if (Size.height >= 180.dp && Recents.isEmpty()) 128.dp else 86.dp)
							Column(GlanceModifier.defaultWeight().padding(start = 12.dp)) {

								Names(Title, Artist, GlanceModifier.fillMaxWidth())
								Spacer(GlanceModifier.height(6.dp))
								Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

									Control(R.drawable.widget_previous, R.string.widget_previous, 40.dp, actionRunCallback<PreviousAction>())
									Round(Symbol, Label, 42.dp, Toggle)
									Control(R.drawable.widget_next, R.string.widget_next, 40.dp, actionRunCallback<NextAction>())
									Spacer(GlanceModifier.defaultWeight())
									Control(if (IsSaved) R.drawable.widget_liked else R.drawable.widget_like, R.string.widget_like, 40.dp, actionRunCallback<LikeAction>(), if (IsSaved) Color(0xFF22E06B) else Color.White)

								}

							}

						}

						if (Size.height >= 180.dp && Recents.isNotEmpty()) Row(GlanceModifier.fillMaxWidth().padding(top = 10.dp)) {
							Recents.forEachIndexed { Index, (Link, Name, Image) ->

								if (Index > 0) Spacer(GlanceModifier.width(8.dp))
								Box(GlanceModifier.defaultWeight().height(66.dp).background(DarkSurfaceHigh).cornerRadius(8.dp).clickable(actionStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Link), context, MainActivity::class.java)))) {
									Image?.let { Image(ImageProvider(it), Name, GlanceModifier.fillMaxSize(), ContentScale.Crop) }
								}

							}
						}

					}

				}
			}

		}

	}

	@Composable
	private fun Picture(Cover: Bitmap?, Side: Dp) {
		if (Cover != null) Image(ImageProvider(Cover), null, GlanceModifier.size(Side).cornerRadius(8.dp), ContentScale.Crop)
		else Box(GlanceModifier.size(Side).background(DarkSurfaceHigh).cornerRadius(8.dp)) { Image(ImageProvider(R.mipmap.sahur), null, GlanceModifier.fillMaxSize().padding(8.dp)) }
	}

	@Composable
	private fun Names(Title: String, Artist: String, Place: GlanceModifier) {
		Column(Place) {

			Text(Title, maxLines = 1, style = TextStyle(ColorProvider(Color.White), 15.sp, FontWeight.Bold))
			if (Artist.isNotEmpty()) Text(Artist, maxLines = 1, style = TextStyle(ColorProvider(Color.White.copy(alpha = .74f)), 13.sp))

		}
	}

	@Composable
	private fun Control(Symbol: Int, Label: Int, Side: Dp, Run: Action, Tint: Color = Color.White) {
		Image(ImageProvider(Symbol), LocalContext.current.getString(Label), GlanceModifier.size(Side).padding(Side / 4).clickable(Run), colorFilter = ColorFilter.tint(ColorProvider(Tint)))
	}

	@Composable
	private fun Round(Symbol: Int, Label: Int, Side: Dp, Run: Action) {
		Box(GlanceModifier.size(Side).background(Color.White).cornerRadius(Side / 2).clickable(Run), Alignment.Center) {
			Image(ImageProvider(Symbol), LocalContext.current.getString(Label), GlanceModifier.size(Side * .45f), colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF121314))))
		}
	}

	private suspend fun LoadCover(Context: Context, Url: String, Side: Int): Bitmap? = runCatching {
		val Request = coil3.request.ImageRequest.Builder(Context).data(Url).size(Side).allowHardware(false).build()
		coil3.SingletonImageLoader.get(Context).execute(Request).image?.toBitmap(Side, Side)
	}.getOrNull()

	companion object {
		suspend fun refresh(context: Context) {
			runCatching { PlayerWidget().updateAll(context) }
		}
	}

}

class PlayerWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = PlayerWidget()
}

private suspend fun WithPlayer(Context: Context, Run: suspend (AudioPlayerService) -> Unit) = withContext(Dispatchers.Main) {

	val Player = AudioPlayerService.instance?.takeIf { it.state.value.currentTrack != null }
	if (Player != null) return@withContext Run(Player)
	Context.startActivity(Intent(Context, MainActivity::class.java).putExtra("sahur_resume", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

}

class ToggleAction : ActionCallback {
	override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = WithPlayer(context) { if (it.state.value.isPlaying) it.pause() else it.play() }
}

class NextAction : ActionCallback {
	override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = WithPlayer(context) { it.skipToNext() }
}

class PreviousAction : ActionCallback {
	override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = WithPlayer(context) { it.skipToPrevious() }
}

class LikeAction : ActionCallback {
	override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = WithPlayer(context) {

		TrackFavorites.toggle(com.sahur.app.ui.AndroidAppPlatform(context).filesDir, it.state.value.currentTrack)
		PlayerWidget.refresh(context)

	}
}

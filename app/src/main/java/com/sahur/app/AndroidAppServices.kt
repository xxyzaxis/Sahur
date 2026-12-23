package com.sahur.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.sahur.app.audio.BpmAnalyzer
import com.sahur.app.audio.YouTubeVideoResolver
import com.sahur.app.bridge.DownloadManager
import com.sahur.app.bridge.DownloadTask
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.LyricsChain
import com.sahur.app.bridge.LyricsRepository
import com.sahur.app.bridge.LyricsTranslator
import com.sahur.app.dj.DjAutoController
import com.sahur.app.player.AudioPlayerService
import com.sahur.app.player.Jam
import com.sahur.app.ui.AppServices
import com.sahur.app.ui.LyricsTranslation
import com.sahur.app.ui.screens.CanvasVideoPlayer
import com.sahur.app.ui.screens.YouTubeVideoPlayer
import kotlinx.coroutines.flow.StateFlow

/** [AppServices] over the objects the phone always had; everything is available here. */
class AndroidAppServices(context: Context) : AppServices {
    private val app = context.applicationContext

    override fun can(feature: AppServices.Feature): Boolean = true

    override val audioLab: com.sahur.app.ui.AudioLabTap = object : com.sahur.app.ui.AudioLabTap {
        override val sampleRate: Int
            get() = com.sahur.app.player.AudioTap.sampleRate

        override fun latestSamples(n: Int): FloatArray =
            com.sahur.app.player.AudioTap.latest(n)

        override fun onVisibilityChanged(visible: Boolean) {
            com.sahur.app.player.AudioOffload.labOpen = visible
            com.sahur.app.player.AudioTap.listening = visible
            AudioPlayerService.getInstance(app).applyAudioOffload()
        }
    }

    override val customDownloads: com.sahur.app.audio.CustomDownloads = com.sahur.app.audio.AndroidCustomDownloads(app)

    override val travel: com.sahur.app.travel.TravelPlatform = com.sahur.app.travel.AndroidTravelPlatform(app)

    override val driveAuth: com.sahur.app.sync.DriveAuth = com.sahur.app.sync.AndroidDriveAuth(app)

    override fun bpmCached(trackId: String): Float? = BpmAnalyzer.cached(app, trackId)
    override fun bpmScale(trackId: String, factor: Float): Float? = BpmAnalyzer.scale(app, trackId, factor)
    override suspend fun bpmAnalyze(trackId: String, durationMs: Long): Float? =
        BpmAnalyzer.analyze(app, trackId, durationMs)

    override val downloads: StateFlow<List<DownloadTask>> get() = DownloadManager.downloads
    override val activeDownloadCount: StateFlow<Int> get() = DownloadManager.activeDownloadCount

    override fun enqueueDownload(trackId: String, trackName: String, trackArtist: String, downloadUriStr: String, track: FullTrack?) =
        DownloadManager.enqueueDownload(
            context = app,
            trackId = trackId,
            trackName = trackName,
            trackArtist = trackArtist,
            downloadUriStr = downloadUriStr,
            track = track,
        )

    override fun clearCompleted() = DownloadManager.clearCompleted()

    override val lyrics: LyricsChain get() = LyricsRepository.chain(app)

    override val audioSettings = com.sahur.app.player.AndroidAudioSettings(app)

    override suspend fun translateLyrics(key: String, lines: List<String>, onProgress: (LyricsTranslation) -> Unit): LyricsTranslation =
        LyricsTranslator.translate(key, lines, onProgress = onProgress)

    override fun translationTarget(): String = LyricsTranslator.targetLanguage()

    override suspend fun resolveVideo(youtubeId: String, maxQuality: Boolean): Pair<String, String?>? =
        YouTubeVideoResolver.resolve(youtubeId, maxQuality)

    @Composable
    override fun CanvasVideo(url: String, fitWidth: Boolean) = CanvasVideoPlayer(url, fitWidth)

    @Composable
    override fun PlayerVideo(video: Pair<String, String?>) {
        YouTubeVideoPlayer(video, AudioPlayerService.getInstance(app))
    }

    @Composable
    override fun JamDialog(onDismiss: () -> Unit) = com.sahur.app.ui.components.JamDialog(onDismiss = onDismiss)

    @Composable
    override fun inJam(): Boolean = Jam.ui.collectAsState().value.role != Jam.Role.NONE

    override val jamRoom: com.sahur.app.jam.JamRoom = Jam.room(app)

    @Composable
    override fun djActive(): Boolean = DjAutoController.state.collectAsState().value != null

    override fun djNext() = DjAutoController.next()

    override val djVoice: com.sahur.app.dj.DjVoiceOutput = com.sahur.app.dj.AndroidDjVoice(app)

    override fun localDjProvider(): com.sahur.app.dj.DjProvider = com.sahur.app.dj.LocalDjProvider()

    // Gemini Nano, loaded while the user is still choosing: 12.5 s cold against 6.9 s warm, measured on
    // a POCO F8 Ultra.
    override suspend fun warmUpLocalDj() {
        com.sahur.app.dj.OnDeviceModel.init(app)
        if (com.sahur.app.dj.OnDeviceModel.refresh() == com.sahur.app.dj.OnDeviceModel.Status.READY) {
            com.sahur.app.dj.OnDeviceModel.warmup()
        }
    }

    @Composable
    override fun rememberDjListener(): com.sahur.app.dj.DjListener = com.sahur.app.dj.rememberAndroidDjListener()

    @Composable
    override fun LocalDjSettings() = com.sahur.app.ui.screens.NanoModelPanel()

    // Gemini Nano, the same model the DJ's local mode uses.
    private val chat by lazy { com.sahur.app.dj.NanoChatModel(app) }
    override fun chatModel(): com.sahur.app.dj.ChatModel = chat

    override val logs: com.sahur.app.util.LogBook get() = com.sahur.app.util.LogCapture
}

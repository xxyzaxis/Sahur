// sharedUi/src/desktopMain/kotlin/com/sahur/app/ui/DesktopAppServices.kt
package com.sahur.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.sahur.app.bridge.DesktopDownloads
import com.sahur.app.bridge.LocalFileLyrics
import com.sahur.app.bridge.DownloadTask
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.LyricsChain
import com.sahur.app.dj.DesktopDjVoice
import com.sahur.app.dj.DesktopLocalDjProvider
import com.sahur.app.dj.DjAutoController
import com.sahur.app.dj.DjListener
import com.sahur.app.dj.DjProvider
import com.sahur.app.dj.DjVoiceOutput
import com.sahur.app.dj.LocalLlmDetector
import com.sahur.app.dj.LocalLlmServer
import com.sahur.app.dj.LocalLlmSettings
import com.sahur.app.dj.LocalModelManager
import com.sahur.app.platform.AppDirs
import com.sahur.app.platform.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.Locale

/**
 * [AppServices] on the desktop. Downloads are [DesktopDownloads]; tempo is Android's today
 * (MediaCodec), and so is video; [can] says so and the screens show them as unavailable. The DJ is
 * the shared one: it speaks with the system's voice, and its "local" mode is a model server on this
 * computer, one already there or Sahur's own; it has no microphone. The chat and the lyrics
 * translation ask the model the DJ asks ([DesktopChatModel], [ModelLyricsTranslator]).
 */
class DesktopAppServices(
    private val platform: AppPlatform,
    /** The DJ started (true) or stopped (false) speaking: the window lowers the music meanwhile. */
    onVoice: (speaking: Boolean) -> Unit = {},
    /** The desktop's Jam screen, shown as the dialog (desktopApp passes it; it owns the JamSession). */
    private val jamDialog: @Composable (onDismiss: () -> Unit) -> Unit = {},
    /** Whether the JamSession is in a room. */
    private val inJam: @Composable () -> Boolean = { false },
    override val jamRoom: com.sahur.app.jam.JamRoom? = null,
) : AppServices {
    /** The downloads, into the folder Settings names, for the shared Downloads screen. */
    private val downloader = DesktopDownloads(platform)

    @Composable
    override fun JamDialog(onDismiss: () -> Unit) = jamDialog(onDismiss)

    @Composable
    override fun inJam(): Boolean = inJam.invoke()

    override val audioLab: AudioLabTap = EngineAudioLabTap()

    override val audioSettings = com.sahur.app.player.DesktopAudioSettings(platform.prefs())

    // Only with the OAuth client the build was given (generateDriveClient); without it, no Drive section.
    override val driveAuth: com.sahur.app.sync.DriveAuth? =
        com.sahur.app.sync.DesktopDriveAuth(platform).takeIf { it.isConfigured(com.sahur.app.sync.DriveAuth.BROWSER) }

    // A file rather than Preferences: the per-song choice is a JSON map that outgrows a Preferences
    // value (8 KB). A local track's own lyrics come from its .lrc or its tag, as on the phone.
    override val lyrics: LyricsChain by lazy {
        LyricsChain(FileStore(File(AppDirs.data, "lyrics")), readLocal = { LocalFileLyrics.read(it) })
    }

    // ML Kit is Android's: here the model the DJ asks translates, with the whole song as context.
    private val translator = ModelLyricsTranslator(client = { chat.client() })

    override suspend fun translateLyrics(key: String, lines: List<String>, onProgress: (LyricsTranslation) -> Unit): LyricsTranslation =
        translator.translate(key, lines, translationTarget(), onProgress)

    override fun translationTarget(): String = Locale.getDefault().language

    // Video and Canvas need a video player on the desktop (docs serie-4.x/27 §video): [can] says no
    // and the track screen does not offer them.
    override suspend fun resolveVideo(youtubeId: String, maxQuality: Boolean): Pair<String, String?>? =
        com.sahur.app.bridge.resolveVideoFromCore(youtubeId)

    @Composable
    override fun CanvasVideo(url: String, fitWidth: Boolean) = DesktopVideo.Canvas(url, fitWidth)

    @Composable
    override fun PlayerVideo(video: Pair<String, String?>) = DesktopVideo.Player(video.first)

    // The autonomous DJ is the shared controller, as on the phone.
    @Composable
    override fun djActive(): Boolean = DjAutoController.state.collectAsState().value != null

    override fun djNext() = DjAutoController.next()

    // The system's own voice (SAPI, `say`, Speech Dispatcher or eSpeak NG).
    private val voice = DesktopDjVoice(platform, onVoice)
    override val djVoice: DjVoiceOutput get() = voice

    /** Sahur's own llama-server, for whoever runs no other: one for the process, stopped by [close]. */
    val localModels = LocalModelManager()
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Sahur's own server with the model chosen for it, started if it is on disk (never downloaded here).
    private suspend fun managedTarget(): LocalLlmSettings.Target? {
        val model = LocalLlmSettings.managedModel(platform.prefs())
        val url = localModels.ensureRunning(model) ?: return null
        return LocalLlmSettings.Target(LocalLlmServer.Kind.MANAGED, url, model.id)
    }

    // A model server already running here (Ollama, LM Studio, llama-server), else Sahur's own when
    // it is downloaded, else the heuristic.
    override fun localDjProvider(): DjProvider = DesktopLocalDjProvider(platform.prefs(), managed = { managedTarget() })

    // Sahur's own server takes a while to load its model: started while the DJ screen is open,
    // when it is the one the DJ would ask. Not waited for, as the phone does not wait for Gemini Nano.
    override suspend fun warmUpLocalDj() {
        val prefs = platform.prefs()
        val source = LocalLlmSettings.source(prefs)
        if (source != LocalLlmSettings.AUTO && source != LocalLlmServer.Kind.MANAGED.code) return
        background.launch {
            if (source == LocalLlmSettings.AUTO && LocalLlmDetector.detect().any { it.models.isNotEmpty() }) return@launch
            managedTarget()
        }
    }

    // Not yet: a microphone (docs serie-4.x/27 §2.8).
    @Composable
    override fun rememberDjListener(): DjListener = NoMicrophone

    @Composable
    override fun LocalDjSettings() = DesktopLocalDjPanel(platform, localModels)

    // The model the DJ asks: its external AI when it uses one, else the local mode's server.
    private val chat by lazy {
        DesktopChatModel(platform, localModels, localTarget = { LocalLlmSettings.target(platform.prefs(), managed = { managedTarget() }) })
    }

    override fun chatModel(): com.sahur.app.dj.ChatModel = chat

    /** The window is closing: the model server and the voice stop with it. */
    fun close() {
        localModels.stop()
        voice.stop()
    }

    override val logs: com.sahur.app.util.LogBook get() = com.sahur.app.util.DesktopLogBook

    override fun can(feature: AppServices.Feature): Boolean = when (feature) {
        AppServices.Feature.DJ -> true
        AppServices.Feature.DJ_VOICE -> voice.isAvailable
        AppServices.Feature.DOWNLOADS, AppServices.Feature.BPM -> true
        // By the DJ's model; with none running it fails and says so.
        AppServices.Feature.TRANSLATION -> true
        // Looked for each time: installing ffmpeg needs no restart.
        AppServices.Feature.VIDEO -> DesktopVideo.available()
        AppServices.Feature.AUDIO_LAB -> true
        AppServices.Feature.CAST -> true
        else -> false
    }

    private val bpm by lazy { com.sahur.app.bridge.EngineBpm(platform.filesDir) }

    override val customDownloads: com.sahur.app.audio.CustomDownloads = com.sahur.app.audio.DesktopCustomDownloads(platform.prefs())

    override fun bpmCached(trackId: String): Float? = bpm.cached(trackId)
    override fun bpmScale(trackId: String, factor: Float): Float? = bpm.scale(trackId, factor)
    override suspend fun bpmAnalyze(trackId: String, durationMs: Long): Float? = bpm.analyze(trackId)

    override val downloads: StateFlow<List<DownloadTask>> get() = downloader.downloads
    override val activeDownloadCount: StateFlow<Int> get() = downloader.activeDownloadCount

    // downloadUriStr is the folder from Settings (download_directory), a path on the desktop.
    override fun enqueueDownload(trackId: String, trackName: String, trackArtist: String, downloadUriStr: String, track: FullTrack?) =
        downloader.enqueue(trackId, trackName, trackArtist, downloadUriStr, track)

    override fun clearCompleted() = downloader.clearCompleted()
}

/** No speech recognition on the desktop: the DJ screen says so when the microphone is pressed. */
private object NoMicrophone : DjListener {
    override fun isAvailable(): Boolean = false
    override fun listen(languageTag: String, onResult: (String) -> Unit, onError: () -> Unit) = onError()
    override fun stop() = Unit
}

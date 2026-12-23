// sharedUi/src/iosMain/kotlin/com/sahur/app/ui/IosAppServices.kt
package com.sahur.app.ui

import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.sahur.app.audio.IosAudioSources
import com.sahur.app.bridge.DownloadTask
import com.sahur.app.bridge.EngineDownloads
import com.sahur.app.bridge.FullTrack
import com.sahur.app.bridge.LocalFileLyrics
import com.sahur.app.bridge.LyricsChain
import com.sahur.app.dj.ChatModel
import com.sahur.app.dj.DjAutoController
import com.sahur.app.dj.DjListener
import com.sahur.app.dj.DjProvider
import com.sahur.app.dj.DjVoiceOutput
import com.sahur.app.dj.HeuristicDjProvider
import com.sahur.app.dj.IosDjListener
import com.sahur.app.dj.IosDjVoice
import com.sahur.app.engine.IosPlayerBackend
import com.sahur.app.engine.StreamResolver
import com.sahur.app.platform.UserDefaultsStore
import com.sahur.app.player.AudioSettings
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.feature_not_on_platform
import com.sahur.app.ui.screens.JamSection
import com.sahur.app.jam.JamSession
import com.sahur.app.util.IosLogBook
import com.sahur.app.util.LogBook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionPortDescription
import platform.AVFAudio.currentRoute
import platform.Foundation.NSUserDefaults

/** The output the system plays through now, which AutoEq keeps its profile under. */
object IosOutput {
    private val _name = MutableStateFlow<String?>(null)
    val name: StateFlow<String?> = _name

    fun refresh() {
        val port = AVAudioSession.sharedInstance().currentRoute.outputs.firstOrNull() as? AVAudioSessionPortDescription
        _name.value = port?.portName
    }
}

private class IosAudioSettings(platform: AppPlatform) : AudioSettings(platform.prefs()) {
    override suspend fun refreshOutput() = IosOutput.refresh()

    override fun currentOutput(): Output? = IosOutput.name.value?.let { Output(it, it) }
}

/**
 * [AppServices] on iOS. Lyrics, the DJ and the audio settings are the shared ones; the DJ speaks with
 * the system's voice, and with no model on the phone its "local" mode is the heuristic. What is not
 * here ([can] says so, and the screens with it): a model on the phone, so the chat and the translation ask the service set for the DJ. Downloads stop if
 * the system suspends the app, which only keeps playing audio in the background.
 */
class IosAppServices(
    private val platform: AppPlatform,
    private val jam: JamSession,
    onVoice: (speaking: Boolean) -> Unit,
) : AppServices {
    override fun can(feature: AppServices.Feature): Boolean = when (feature) {
        AppServices.Feature.DJ, AppServices.Feature.DJ_VOICE, AppServices.Feature.DOWNLOADS, AppServices.Feature.VIDEO, AppServices.Feature.BPM, AppServices.Feature.TRANSLATION, AppServices.Feature.AUDIO_LAB -> true
        else -> false
    }

    override val audioLab: AudioLabTap = EngineAudioLabTap()

    private val bpm by lazy { com.sahur.app.bridge.EngineBpm(platform.filesDir) }

    override fun bpmCached(trackId: String): Float? = bpm.cached(trackId)
    override fun bpmScale(trackId: String, factor: Float): Float? = bpm.scale(trackId, factor)
    override suspend fun bpmAnalyze(trackId: String, durationMs: Long): Float? = bpm.analyze(trackId)

    // The player's sources, so the file is the recording that plays. Made here, on the main queue.
    private val downloader = EngineDownloads(
        platform,
        StreamResolver(IosPlayerBackend, IosAudioSources.install(platform.prefs())),
        IosFolders::folderOf,
    )

    override val downloads: StateFlow<List<DownloadTask>> get() = downloader.downloads
    override val activeDownloadCount: StateFlow<Int> get() = downloader.activeDownloadCount

    // downloadUriStr is the folder from Settings (download_directory): a kept folder, or the Documents.
    override fun enqueueDownload(trackId: String, trackName: String, trackArtist: String, downloadUriStr: String, track: FullTrack?) =
        downloader.enqueue(trackId, trackName, trackArtist, downloadUriStr, track)

    override fun clearCompleted() = downloader.clearCompleted()

    // Defaults of its own: the per-song choice is a map that grows with the library.
    override val lyrics: LyricsChain by lazy {
        LyricsChain(
            UserDefaultsStore(NSUserDefaults(suiteName = "com.sahur.app.lyrics")),
            readLocal = { LocalFileLyrics.read(it) },
        )
    }

    override val audioSettings: AudioSettings = IosAudioSettings(platform)

    private val chat = com.sahur.app.dj.DjServiceChatModel(platform, device = "this phone")
    private val translator = ModelLyricsTranslator(client = { chat.client() })

    override suspend fun translateLyrics(key: String, lines: List<String>, onProgress: (LyricsTranslation) -> Unit): LyricsTranslation =
        translator.translate(key, lines, translationTarget(), onProgress)

    override fun translationTarget(): String = IosLocale.languageCode

    override suspend fun resolveVideo(youtubeId: String, maxQuality: Boolean): Pair<String, String?>? =
        com.sahur.app.bridge.resolveVideoFromCore(youtubeId)

    @Composable
    override fun CanvasVideo(url: String, fitWidth: Boolean) = IosCanvasVideo(url, fitWidth)

    @Composable
    override fun PlayerVideo(video: Pair<String, String?>) = IosPlayerVideo(video.first)

    @Composable
    override fun JamDialog(onDismiss: () -> Unit) {
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
            androidx.compose.material3.Surface(shape = AppShape(16.dp)) {
                JamSection(jam)
            }
        }
    }

    @Composable
    override fun inJam(): Boolean = jam.ui.collectAsState().value.role != JamSession.Role.NONE

    override val jamRoom: com.sahur.app.jam.JamRoom get() = jam

    @Composable
    override fun djActive(): Boolean = DjAutoController.state.collectAsState().value != null

    override fun djNext() = DjAutoController.next()

    override val djVoice: DjVoiceOutput = IosDjVoice(platform, onVoice)

    override fun localDjProvider(): DjProvider = HeuristicDjProvider()

    override suspend fun warmUpLocalDj() = Unit

    @Composable
    override fun rememberDjListener(): DjListener = remember { IosDjListener() }

    @Composable
    override fun LocalDjSettings() {
        Text(stringResource(Res.string.feature_not_on_platform), color = SecondaryText)
    }

    override fun chatModel(): ChatModel = chat

    override val logs: LogBook get() = IosLogBook

    override val travel: com.sahur.app.travel.TravelPlatform get() = com.sahur.app.travel.IosTravelPlatform

    // Only with the OAuth client the build was given (generateDriveClient); without it, no Drive section.
    override val driveAuth: com.sahur.app.sync.DriveAuth? =
        com.sahur.app.sync.IosDriveAuth(platform).takeIf { it.isConfigured(com.sahur.app.sync.DriveAuth.BROWSER) }
}

/** No speech recognition here yet: the DJ screen says so when the microphone is pressed. */
private object NoMicrophone : DjListener {
    override fun isAvailable(): Boolean = false
    override fun listen(languageTag: String, onResult: (String) -> Unit, onError: () -> Unit) = onError()
    override fun stop() = Unit
}

// shared/src/desktopMain/kotlin/com/sahur/app/audio/DesktopAudioSources.kt
package com.sahur.app.audio

import com.sahur.app.engine.StreamResolver
import com.sahur.app.platform.AppDirs
import com.sahur.app.platform.FileStore
import com.sahur.app.platform.KeyValueStore
import java.io.File

/**
 * The phone's audio sources on the desktop (docs serie-4.x/27 §2.5): the same [AudioSourceRegistry]
 * and chain, in the order and with the switches saved in Settings, handed to [StreamResolver] so the
 * player and the downloads resolve through it.
 *
 * What differs from the phone is only the environment: the settings are the desktop's
 * `sahur_settings` store; the Invidious directory is cached in a file (it outgrows a preference);
 * there is no stream cache, so nothing is kept; the engine cannot decode Opus, so the YouTube sources
 * ask for AAC; and yt-dlp is the `yt-dlp` program, when there is one. Deezer plays through the core's
 * local server, which [com.sahur.app.bridge.LocalStreamServer] starts the first time a Deezer
 * track is registered, and add-ons are asked through the core, which judges and pins their hosts.
 */
object DesktopAudioSources {

    @Volatile private var installed: StreamResolver.Sources? = null

    /**
     * Initializes the registry over [settings] (the first call wins; later ones answer the same
     * chain) and answers it as a [StreamResolver.Sources].
     */
    fun install(settings: KeyValueStore): StreamResolver.Sources = synchronized(this) {
        installed ?: run {
            AudioSourceRegistry.initialize(
                AudioSourceEnvironment(
                    settings = settings,
                    cacheStore = FileStore(File(AppDirs.cache, "audio-sources")),
                    streamCache = StreamCacheAccess.None,
                    decodesOpus = false,
                ),
                DesktopYtDlpAudioSource(),
            )
            AudioSourceRegistry.asStreamSources().also { installed = it }
        }
    }
}

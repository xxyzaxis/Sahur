// sharedUi/src/iosMain/kotlin/com/sahur/app/ui/MainViewController.kt
package com.sahur.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.sahur.app.audio.IosAudioSources
import com.sahur.app.bridge.FileTreeMusicScanner
import com.sahur.app.bridge.NativeEngine
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.ios.IosController
import com.sahur.app.jam.IosJamCore
import com.sahur.app.jam.JamSession
import com.sahur.app.player.EnginePlayerController
import com.sahur.app.platform.Log
import com.sahur.app.player.LocalPlayer
import com.sahur.app.ui.theme.SahurTheme
import com.sahur.app.util.AppLinksHosts
import com.sahur.app.util.IosLogBook
import com.sahur.app.util.LinkTarget
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

/**
 * The links the system hands the app (`onOpenURL`), as the tokens the root routes on (`track:ID`), for
 * it to open once it is up.
 */
object IosLinks {
    private val pending = Channel<String>(Channel.UNLIMITED)
    val intents = pending.receiveAsFlow()

    /** The user's own wrapper host, if one is set; the window's prefs, once it is up. */
    var ownHost: () -> String? = { null }

    fun offer(link: String) {
        val token = runCatching { LinkTarget.tokenOf(link.trim(), listOfNotNull(ownHost()) + AppLinksHosts.verifiedHosts) }
            .onFailure { Log.w("IosLinks", "could not read a link", it) }
            .getOrNull()
        if (token == null) {
            Log.w("IosLinks", "not a link Sahur opens: ${link.take(200)}")
            return
        }
        pending.trySend(token)
    }
}

/**
 * The phone's app on iOS, the same [SahurApp] the phone and the desktop draw. The Swift side makes
 * [controller], and keeps what is plain Swift over it: the audio session and the lock screen.
 */
fun MainViewController(controller: IosController): UIViewController = ComposeUIViewController {
    val platform = remember {
        IosLogBook.install()
        IosFolders.restore()
        IosAppPlatform(controller.secrets).also { app ->
            IosFolders.seedDefaults(app.prefs())
            IosLinks.ownHost = { app.prefs().getString("sahur_wrapper_host")?.trim()?.takeIf { it.isNotEmpty() } }
            coil3.SingletonImageLoader.setSafe {
                newSahurImageLoader(coil3.PlatformContext.INSTANCE, app.cacheDir, app.prefs())
            }
        }
    }
    val player = remember {
        EnginePlayerController(
            controller.player,
            controller.scope,
            platform,
            sources = IosAudioSources.install(platform.prefs()),
            output = IosOutput.name,
            refreshOutput = { IosOutput.refresh() },
        )
    }
    val jam = remember {
        JamSession(controller.scope, IosJamCore, controller.player, platform.prefs(), UIDevice.currentDevice.name)
    }
    val services = remember {
        // While the DJ speaks the music goes down to about a fifth, as on the phone, and back.
        var volumeBeforeVoice = 1f
        IosAppServices(platform, jam, onVoice = { speaking ->
            if (speaking) {
                volumeBeforeVoice = controller.player.ui.value.volume
                controller.setVolume(volumeBeforeVoice * 0.22f)
            } else {
                controller.setVolume(volumeBeforeVoice)
            }
        })
    }
    // The language picked in Settings ("system" = the phone's), the phone's `app_language`.
    var language by remember {
        val code = platform.prefs().getString("app_language") ?: IosLocale.SYSTEM
        IosLocale.install(code)
        mutableStateOf(code)
    }
    val shell = remember {
        IosAppShell(onLanguage = { code ->
            IosLocale.apply(code)
            NativeEngine.setLanguageNative(IosLocale.languageCode)
            language = code
        })
    }
    val ready by controller.ready.collectAsState()

    CompositionLocalProvider(
        LocalAppPlatform provides platform,
        LocalAppServices provides services,
        LocalPlayer provides player,
    ) {
        // The repository the screens read, created once the core knows its folders.
        val repo = remember(ready) {
            if (ready) SpotifyRepository(platform, FileTreeMusicScanner(::scaledCover, IosFolders::folderOf)) else null
        }
        key(language) {
            RememberStringEnvironment()
            SahurTheme {
                Box {
                    if (repo != null) SahurApp(spotifyRepo = repo, shell = shell, intentFlow = IosLinks.intents)
                    Toasts(platform.toasts, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

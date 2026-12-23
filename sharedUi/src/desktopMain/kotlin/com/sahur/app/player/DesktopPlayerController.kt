// sharedUi/src/desktopMain/kotlin/com/sahur/app/player/DesktopPlayerController.kt
package com.sahur.app.player

import com.sahur.app.audio.DesktopAudioSources
import com.sahur.app.engine.QueuePlayer
import com.sahur.app.ui.AppPlatform
import kotlinx.coroutines.CoroutineScope

/** The player on the desktop: the phone's sources and yt-dlp, and the output the engine reports. */
fun DesktopPlayerController(player: QueuePlayer, scope: CoroutineScope, platform: AppPlatform) = EnginePlayerController(
    player,
    scope,
    platform,
    sources = DesktopAudioSources.install(platform.prefs()),
    output = DesktopOutput.name,
    refreshOutput = DesktopOutput::refresh,
)

// sharedUi/src/desktopMain/kotlin/com/sahur/app/bridge/DesktopDownloads.kt
package com.sahur.app.bridge

import com.sahur.app.engine.JvmPlayerBackend
import com.sahur.app.engine.StreamResolver
import com.sahur.app.ui.AppPlatform
import java.io.File

/** [EngineDownloads] on the desktop: the player's sources, and a folder is an absolute path. */
fun DesktopDownloads(platform: AppPlatform): EngineDownloads = EngineDownloads(
    platform,
    StreamResolver(JvmPlayerBackend, com.sahur.app.audio.DesktopAudioSources.install(platform.prefs())),
    folderOf = { folder -> File(folder).takeIf { it.isAbsolute } },
    finish = { file -> if (DesktopMp3.wanted(platform.prefs())) DesktopMp3.convert(file) else file },
)

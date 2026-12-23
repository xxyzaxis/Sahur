// shared/src/desktopMain/kotlin/com/sahur/app/platform/AppDirs.kt
package com.sahur.app.platform

import java.io.File

/**
 * Where the desktop app keeps its files, by each system's convention:
 *
 * - Windows: `%APPDATA%\Sahur` (data) and `%LOCALAPPDATA%\Sahur\cache`
 * - macOS:   `~/Library/Application Support/Sahur` and `~/Library/Caches/Sahur`
 * - Linux:   `$XDG_DATA_HOME/sahur` (`~/.local/share/sahur`) and `$XDG_CACHE_HOME/sahur`
 *
 * The core's storage (`initCacheDir`) goes under [data]: it holds the listening history, which is
 * not a cache and must not live where a cleaner may delete it.
 */
object AppDirs {
    private val os = System.getProperty("os.name").orEmpty().lowercase()
    private val home = File(System.getProperty("user.home").orEmpty())

    val data: File by lazy {
        when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: "$home/AppData/Roaming", "Sahur")
            os.contains("mac") -> File(home, "Library/Application Support/Sahur")
            else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "sahur")
        }.also { it.mkdirs() }
    }

    val cache: File by lazy {
        when {
            os.contains("win") -> File(System.getenv("LOCALAPPDATA") ?: "$home/AppData/Local", "Sahur/cache")
            os.contains("mac") -> File(home, "Library/Caches/Sahur")
            else -> File(System.getenv("XDG_CACHE_HOME") ?: "$home/.cache", "sahur")
        }.also { it.mkdirs() }
    }
}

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
 *
 * **Portable** (the release's `.zip`/`.tar.gz`): a file named `portable` beside the launcher — or
 * `SAHUR_PORTABLE_DIR` — puts both folders under the app's own (`data/`, `cache/`), and the
 * settings with them ([DesktopStores]), so the folder can be carried to another machine. The
 * Spotify cookie and token still go to that machine's credential store.
 */
object AppDirs {
    private val os = System.getProperty("os.name").orEmpty().lowercase()
    private val home = File(System.getProperty("user.home").orEmpty())

    /** The portable root, when this is a portable copy; `null` for an installed one. */
    val portableRoot: File? by lazy {
        System.getenv("SAHUR_PORTABLE_DIR")?.takeIf { it.isNotBlank() }?.let { return@lazy File(it) }
        // jpackage's launcher: Sahur/Sahur.exe on Windows, Sahur/bin/Sahur on Linux,
        // Sahur.app/Contents/MacOS/Sahur on macOS. The marker sits at the folder's top.
        val launcher = System.getProperty("jpackage.app-path")?.let(::File) ?: return@lazy null
        generateSequence(launcher.parentFile) { it.parentFile }
            .take(3)
            .firstOrNull { File(it, "portable").isFile }
    }

    val portable: Boolean get() = portableRoot != null

    val data: File by lazy {
        portableRoot?.let { return@lazy File(it, "data").also { dir -> dir.mkdirs() } }
        when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: "$home/AppData/Roaming", "Sahur")
            os.contains("mac") -> File(home, "Library/Application Support/Sahur")
            else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "sahur")
        }.also { it.mkdirs() }
    }

    val cache: File by lazy {
        portableRoot?.let { return@lazy File(it, "cache").also { dir -> dir.mkdirs() } }
        when {
            os.contains("win") -> File(System.getenv("LOCALAPPDATA") ?: "$home/AppData/Local", "Sahur/cache")
            os.contains("mac") -> File(home, "Library/Caches/Sahur")
            else -> File(System.getenv("XDG_CACHE_HOME") ?: "$home/.cache", "sahur")
        }.also { it.mkdirs() }
    }
}

// sharedUi/src/commonMain/kotlin/com/sahur/app/bridge/LocalFileLyrics.kt
package com.sahur.app.bridge

import com.sahur.app.ui.AppFile
import com.sahur.app.ui.appFileOfUri
import com.sahur.app.ui.child
import com.sahur.app.ui.fileName
import com.sahur.app.ui.fullPath
import com.sahur.app.ui.isPlainFile
import com.sahur.app.ui.parentDir
import com.sahur.app.ui.readAllText
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

/**
 * Lyrics from the user's own file where a local track is a path (the desktop, iOS), as Android's
 * `LocalLyrics`: a `.lrc` with the same name in the same folder first, then the lyrics tag inside the
 * file (read by the core). Blocking; [LyricsChain] calls it off the main thread.
 */
object LocalFileLyrics {
    fun read(trackId: String): LyricsResult? {
        val file = TrackRef.localUriOf(trackId)?.let { appFileOfUri(it) } ?: return null
        val text = sidecar(file) ?: embedded(file) ?: return null
        val synced = parseLrcText(text)
        return if (synced.isNotEmpty()) LyricsResult(synced, null)
        else text.trim().takeIf { it.isNotEmpty() }?.let { LyricsResult(emptyList(), it) }
    }

    private fun sidecar(file: AppFile): String? {
        val dir = file.parentDir ?: return null
        val base = file.fileName.substringBeforeLast('.')
        val lrc = listOf("$base.lrc", "$base.LRC").map { dir.child(it) }.firstOrNull { it.isPlainFile() } ?: return null
        return runCatching { lrc.readAllText() }.getOrNull()?.removePrefix("﻿")?.takeIf { it.isNotBlank() }
    }

    private fun embedded(file: AppFile): String? = runCatching {
        val json = NativeEngine.readEmbeddedLyrics(file.fullPath)
        SahurJson.decodeFromString(String.serializer().nullable, json)
    }.getOrNull()
}

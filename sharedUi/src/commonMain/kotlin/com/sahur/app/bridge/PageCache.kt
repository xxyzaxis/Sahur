package com.sahur.app.bridge

import com.sahur.app.platform.IO
import com.sahur.app.platform.Log
import com.sahur.app.ui.AppFile
import com.sahur.app.ui.child
import com.sahur.app.ui.deleteFile
import com.sahur.app.ui.listChildren
import com.sahur.app.ui.makeDirs
import com.sahur.app.ui.modifiedMillis
import com.sahur.app.ui.readTextOrNull
import com.sahur.app.ui.writeTextAtomically
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

class PageCache(private val folder: AppFile) {

    @Volatile
    private var generation = 0

    fun generation(): Int = generation

    suspend fun <T> read(kind: String, id: String, serializer: KSerializer<T>): T? = withContext(Dispatchers.IO) {
        try {
            folder.child(name(kind, id)).readTextOrNull()?.let { SahurJson.decodeFromString(serializer, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PageCache", "could not read $kind: ${e.message}")
            null
        }
    }

    suspend fun <T> write(kind: String, id: String, serializer: KSerializer<T>, value: T, startedAt: Int) = withContext(Dispatchers.IO) {
        if (startedAt != generation) return@withContext
        try {
            folder.makeDirs()
            val file = folder.child(name(kind, id))
            file.writeTextAtomically(SahurJson.encodeToString(serializer, value))
            if (startedAt != generation) file.deleteFile()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PageCache", "could not write $kind: ${e.message}")
        }
    }

    suspend fun prune() = withContext(Dispatchers.IO) {
        runCatching {
            folder.listChildren().sortedByDescending { it.modifiedMillis() }.drop(400).forEach { it.deleteFile() }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        generation++
        runCatching { folder.listChildren().forEach { it.deleteFile() } }
    }

    private fun name(kind: String, id: String): String =
        kind + "_" + id.map { if (it.isLetterOrDigit() || it == '-' || it == '_') it else '_' }.joinToString("") + ".json"
}

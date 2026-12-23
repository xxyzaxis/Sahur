package com.sahur.app.bridge

import com.sahur.app.ui.child
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

class PageCacheTest {

    private val names = ListSerializer(String.serializer())

    private fun cache() = PageCache(Files.createTempDirectory("pages").toFile().child("pages"))

    @Test
    fun aPageComesBackAsItWasWritten() = runBlocking {
        val cache = cache()
        cache.write("album", "a/1", names, listOf("Björk", "Сахур"), cache.generation())
        assertEquals(listOf("Björk", "Сахур"), cache.read("album", "a/1", names))
        assertNull(cache.read("artist", "a/1", names))
    }

    @Test
    fun signingOutDropsPagesAndLateWrites() = runBlocking {
        val cache = cache()
        val startedAt = cache.generation()
        cache.write("album", "1", names, listOf("before"), startedAt)
        cache.clear()
        cache.write("album", "2", names, listOf("late"), startedAt)
        assertNull(cache.read("album", "1", names))
        assertNull(cache.read("album", "2", names))
    }
}

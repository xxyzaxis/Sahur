// shared/src/iosMain/kotlin/com/sahur/app/bridge/CoreCall.kt
package com.sahur.app.bridge

import com.sahur.app.native.sahur_call
import com.sahur.app.native.sahur_free
import com.sahur.app.native.sahur_version
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/**
 * The core on iOS: `sahur_call` from `core_engine/include/sahur.h`, through the `sahur` cinterop.
 *
 * It answers exactly what the JNI bridge of the same name answers on Android (`src/ffi.rs`), so the
 * decoders in `SpotifyModels.kt` read it unchanged. Like a JNI call, a call blocks its thread until
 * the core answers, so [call] runs on `Dispatchers.IO`; [callBlocking] is for memory-only methods
 * (`parseLink`, `searchQuery`, `playerReduce`) and for callers already off the main thread.
 *
 * Code that is not iOS-only calls [NativeEngine], which is built on this; what calls it directly is
 * what `NativeEngine` does not cover, the audio engine (`engine*`) and the version.
 */
@OptIn(ExperimentalForeignApi::class)
actual object CoreCall {
    private const val FAILURE = """{"success":false,"error":"no answer from the core","kind":"permanent"}"""

    actual fun callBlocking(method: String, args: JsonObject): String {
        val answer = sahur_call(method, args.toString()) ?: return FAILURE
        return try {
            answer.toKString()
        } finally {
            sahur_free(answer)
        }
    }

    actual suspend fun call(method: String, args: JsonObject): String =
        withContext(Dispatchers.IO) { callBlocking(method, args) }

    /** The core's version, to compare with the app's: a framework built from another commit says so. */
    fun version(): String {
        val v = sahur_version() ?: return ""
        return try {
            v.toKString()
        } finally {
            sahur_free(v)
        }
    }
}

// sharedUi/src/commonMain/kotlin/com/sahur/app/sync/DevicesKey.kt
package com.sahur.app.sync

import com.sahur.app.bridge.CoreRequests
import com.sahur.app.bridge.SahurJson
import com.sahur.app.platform.KeyValueStore
import com.sahur.app.platform.currentTimeMillis
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * The random key the person's devices share (`core_engine/src/devices.rs`), as the `{key, createdAt}`
 * block that travels in the Drive container and is kept in the system's secret store.
 */
object DevicesKey {
    private const val KEY = "devices_key"

    fun stored(prefs: KeyValueStore): JsonObject? =
        prefs.getString(KEY)?.let { runCatching { SahurJson.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    fun key(prefs: KeyValueStore): String? = (stored(prefs)?.get("key") as? JsonPrimitive)?.contentOrNull

    fun store(prefs: KeyValueStore, block: JsonObject) {
        if ((block["key"] as? JsonPrimitive)?.contentOrNull.isNullOrBlank()) return
        prefs.putString(KEY, block.toString())
    }

    /** This device's key, made now when there is none: the next sync hands it to the others. */
    suspend fun ensure(prefs: KeyValueStore): String = key(prefs) ?: CoreRequests.devicesNewKey().also {
        store(prefs, buildJsonObject { put("key", it); put("createdAt", currentTimeMillis()) })
    }
}

// sharedUi/src/commonMain/kotlin/com/sahur/app/sync/BackupVault.kt
package com.sahur.app.sync

import com.sahur.app.bridge.BackupKey
import com.sahur.app.bridge.CoreRequests
import com.sahur.app.bridge.SahurJson
import com.sahur.app.platform.KeyValueStore
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The Drive copy is encrypted and this device does not have the passphrase (or has an old one). */
class PassphraseNeeded : Exception("the copy in Drive is encrypted")

/** The passphrase given is not the one the copy was encrypted with. */
class WrongPassphrase : Exception("wrong passphrase")

/**
 * The optional encryption of the Drive copy, over the core's (`core_engine/src/backup.rs`). A device
 * keeps the derived key, in the system's secret store, and never the passphrase.
 */
class BackupVault(private val prefs: KeyValueStore) {
    var key: BackupKey?
        get() = prefs.getString(KEY)?.let { runCatching { SahurJson.decodeFromString(BackupKey.serializer(), it) }.getOrNull() }
        set(value) = if (value == null) prefs.remove(KEY)
        else prefs.putString(KEY, SahurJson.encodeToString(BackupKey.serializer(), value))

    suspend fun open(copy: String): JsonObject {
        val key = key ?: throw PassphraseNeeded()
        // A failure to open means the passphrase was changed on another device.
        val text = runCatching { CoreRequests.backupOpen(key, copy) }.getOrElse { throw PassphraseNeeded() }
        return SahurBackup.decode(text) ?: throw DriveException("the copy in Drive could not be read")
    }

    suspend fun seal(container: JsonObject): String =
        CoreRequests.backupSeal(key ?: throw PassphraseNeeded(), SahurBackup.encode(container))

    /**
     * What a plain copy carries when the encryption was turned off on purpose, sealed with the key it
     * had. Without it, whoever holds the Drive account could swap the encrypted file for an empty plain
     * one and have every device upload its history in clear.
     */
    suspend fun farewell(): String = CoreRequests.backupSeal(key ?: throw PassphraseNeeded(), FAREWELL)

    /** Whether [container] says, with this device's own key, that the encryption was turned off. */
    suspend fun saysFarewell(container: JsonObject): Boolean {
        val key = key ?: return false
        val note = (container[FAREWELL_FIELD] as? JsonPrimitive)?.contentOrNull ?: return false
        return runCatching { CoreRequests.backupOpen(key, note) }.getOrNull() == FAREWELL
    }

    companion object {
        /** The core refuses a shorter one (`core_engine/src/backup.rs`). */
        const val MIN_PASSPHRASE = 8
        const val FAREWELL_FIELD = "encryptionOff"
        private const val KEY = "drive_backup_key"
        private const val FAREWELL = "encryption turned off"
    }
}

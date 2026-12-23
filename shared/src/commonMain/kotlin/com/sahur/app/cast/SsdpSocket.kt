// shared/src/commonMain/kotlin/com/sahur/app/cast/SsdpSocket.kt
package com.sahur.app.cast

internal expect object SsdpSocket {
    suspend fun probe(listenMs: Long = 3_000L): Set<String>
    fun localAddressOn(interfacePrefixHint: String? = null): String?
    fun literalAddress(host: String): String?
}

// shared/src/wasmJsMain/kotlin/com/sahur/app/cast/SsdpSocket.wasm.kt
package com.sahur.app.cast

internal actual object SsdpSocket {
    actual suspend fun probe(listenMs: Long): Set<String> = emptySet()
    actual fun localAddressOn(interfacePrefixHint: String?): String? = null
    actual fun literalAddress(host: String): String? = host
}

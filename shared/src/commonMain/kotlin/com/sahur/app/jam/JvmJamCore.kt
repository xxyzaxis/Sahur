// shared/src/commonMain/kotlin/com/sahur/app/jam/JvmJamCore.kt
package com.sahur.app.jam

import com.sahur.app.bridge.NativeEngine

/**
 * [JamCore] over [NativeEngine]: the same bridges Android's Jam calls. JNI on the JVMs, the C ABI on
 * iOS (as `IosJamCore`); the name is from when it was the JNI one.
 */
object JvmJamCore : JamCore {
    override fun newCode(): String = NativeEngine.jamNewCode()
    override suspend fun join(configJson: String): String = NativeEngine.jamJoin(configJson)
    override suspend fun poll(timeoutMs: Int): String = NativeEngine.jamPoll(timeoutMs)
    override suspend fun publishState(stateJson: String): String = NativeEngine.jamPublishState(stateJson)
    override suspend fun send(commandJson: String): String = NativeEngine.jamSend(commandJson)
    override suspend fun kick(id: String): String = NativeEngine.jamKick(id)
    override suspend fun leave(): String = NativeEngine.jamLeave()
}

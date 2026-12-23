// shared/src/iosMain/kotlin/com/sahur/app/jam/IosJamCore.kt
package com.sahur.app.jam

/**
 * [JamCore] on iOS: [JvmJamCore], which is common code over `NativeEngine` and so reaches the core
 * through the C ABI (`jam*`) here. Kept under this name for the iOS call sites.
 */
object IosJamCore : JamCore by JvmJamCore

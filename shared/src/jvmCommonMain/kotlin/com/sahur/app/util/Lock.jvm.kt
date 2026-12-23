// shared/src/jvmCommonMain/kotlin/com/sahur/app/util/Lock.jvm.kt
package com.sahur.app.util

actual class Lock actual constructor()

actual inline fun <T> Lock.locked(block: () -> T): T = synchronized(this, block)

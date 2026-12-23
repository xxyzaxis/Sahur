// shared/src/iosMain/kotlin/com/sahur/app/util/Lock.ios.kt
package com.sahur.app.util

import platform.Foundation.NSRecursiveLock

/** Foundation's recursive lock: reentrant, as `synchronized` is on the JVM. */
actual class Lock actual constructor() {
    @PublishedApi
    internal val lock = NSRecursiveLock()
}

actual inline fun <T> Lock.locked(block: () -> T): T {
    lock.lock()
    try {
        return block()
    } finally {
        lock.unlock()
    }
}

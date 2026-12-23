// shared/src/androidMain/kotlin/com/sahur/app/platform/Http.android.kt
package com.sahur.app.platform

/** What Android's `HttpURLConnection` sends: the `http.agent` property, printable ASCII only. */
actual fun systemHttpUserAgent(): String =
    (System.getProperty("http.agent") ?: "").map { if (it in ' '..'~') it else '?' }.joinToString("")

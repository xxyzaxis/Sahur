// shared/src/androidMain/kotlin/com/sahur/app/cast/CastSession.android.kt
package com.sahur.app.cast

import android.content.Context
import com.sahur.app.platform.SharedPreferencesStore

fun CastSession.isEnabled(context: Context): Boolean =
    isEnabled(SharedPreferencesStore(context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)))

fun CastSession.setEnabled(context: Context, enabled: Boolean) =
    setEnabled(SharedPreferencesStore(context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)), enabled)

suspend fun CastSession.start(
    context: Context,
    target: CastDiscovery.Device,
    handle: String,
    title: String,
    artist: String,
    durationMs: Long
): String? = start(
    SharedPreferencesStore(context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)),
    target, handle, title, artist, durationMs
)

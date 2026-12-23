// sharedUi/src/desktopMain/kotlin/com/sahur/app/util/DataPlatform.desktop.kt
package com.sahur.app.util

import com.sahur.app.metrics.zoneOffsetsJson
import java.util.Locale

actual fun defaultLanguageTag(): String = Locale.getDefault().toLanguageTag()

actual fun countryNameInEnglish(regionCode: String): String =
    Locale.Builder().setRegion(regionCode).build().getDisplayCountry(Locale.ENGLISH)

actual fun deviceZoneOffsetsJson(): String = zoneOffsetsJson()

actual fun coverDownloadUserAgent(): String = "okhttp/" + okhttp3.OkHttp.VERSION

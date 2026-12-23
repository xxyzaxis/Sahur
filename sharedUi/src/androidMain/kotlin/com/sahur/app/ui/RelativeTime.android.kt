// sharedUi/src/androidMain/kotlin/com/sahur/app/ui/RelativeTime.android.kt
package com.sahur.app.ui

import android.text.format.DateUtils

actual fun relativeTimeSpan(epochMs: Long): String = DateUtils.getRelativeTimeSpanString(epochMs).toString()

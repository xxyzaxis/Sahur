// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/RelativeTime.kt
package com.sahur.app.ui

/** When [epochMs] was, said the short way ("5 minutes ago", "Yesterday") in the system's language. */
expect fun relativeTimeSpan(epochMs: Long): String

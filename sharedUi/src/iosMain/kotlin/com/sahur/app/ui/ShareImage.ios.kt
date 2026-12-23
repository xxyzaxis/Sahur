// sharedUi/src/iosMain/kotlin/com/sahur/app/ui/ShareImage.ios.kt
package com.sahur.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberShareImage(): (file: AppFile, text: String, mimeType: String) -> Boolean {
    val platform = LocalAppPlatform.current
    return remember(platform) { { file, text, mimeType -> platform.shareImage(file, text, mimeType) } }
}

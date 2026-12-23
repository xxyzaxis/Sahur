// sharedUi/src/desktopMain/kotlin/com/sahur/app/ui/NotificationPermission.desktop.kt
package com.sahur.app.ui

import androidx.compose.runtime.Composable

/** Windows, Linux and macOS ask nothing before an app shows its own progress. */
@Composable
actual fun rememberNotificationPermissionRequest(): () -> Unit = {}

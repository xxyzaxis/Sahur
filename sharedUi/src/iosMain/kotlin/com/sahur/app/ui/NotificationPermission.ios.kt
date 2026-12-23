// sharedUi/src/iosMain/kotlin/com/sahur/app/ui/NotificationPermission.ios.kt
package com.sahur.app.ui

import androidx.compose.runtime.Composable

/** Nothing to ask: downloads on iOS do not notify. */
@Composable
actual fun rememberNotificationPermissionRequest(): () -> Unit = {}

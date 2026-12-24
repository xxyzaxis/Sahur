// app/src/main/java/com/sahur/app/AndroidAppShell.kt
package com.sahur.app

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.OnAccent
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sahur.app.player.AudioPlayerService
import com.sahur.app.ui.AppShell
import com.sahur.app.ui.SettingsSlot
import com.sahur.app.ui.ShellHost
import com.sahur.app.ui.SpotifyLoginWebView
import com.sahur.app.ui.screens.AndroidSettingsActions
import com.sahur.app.ui.screens.AndroidSettingsSections

/**
 * [AppShell] on the phone: the WebView sign-in, the start-up chores (updates, Drive, the web player
 * mode), full screen in landscape, and the screens that have not moved to :sharedUi yet, drawn here
 * exactly as SahurApp drew them.
 */
class AndroidAppShell(context: Context) : AppShell {
    private val app = context.applicationContext

    @Composable
    override fun SignIn(onLogin: (String) -> Unit, onCancel: () -> Unit) =
        SpotifyLoginWebView(onLoginSuccess = onLogin, onCancel = onCancel)

    override val ytmSignIn: @Composable (onCookie: (String) -> Unit, onCancel: () -> Unit) -> Unit =
        { onCookie, onCancel -> com.sahur.app.ui.YtmLoginWebView(onCookie, onCancel) }

    // A stale `sp_dc` that persists in the WebView (from closing the app mid-login) can auto-trigger
    // the login and fail repeatedly; cleared, the next attempt shows a clean form.
    override fun onLoginFailed() {
        runCatching { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
    }

    override fun onSignedOut() = onLoginFailed()

    override suspend fun resolveMapsLink(url: String): Screen.TravelWithDestination? =
        resolveMapsRedirect(url)?.let { Screen.TravelWithDestination(it.lat, it.lon, it.label.ifBlank { null }) }

    @Composable
    override fun SystemBars(landscape: Boolean) {
        val view = LocalView.current
		val IsLight = com.sahur.app.ui.theme.Appearance.CurrentPalette.IsLight
        DisposableEffect(landscape, IsLight) {
            val window = (view.context as? ComponentActivity)?.window
            val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
            if (insetsController != null) {
				insetsController.isAppearanceLightStatusBars = IsLight
				insetsController.isAppearanceLightNavigationBars = IsLight
                if (landscape) {
                    insetsController.hide(WindowInsetsCompat.Type.systemBars())
                    insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    insetsController.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose { }
        }
    }

    @Composable
    override fun StartupEffects(host: ShellHost) {
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val audioPlayerService = remember { AudioPlayerService.getInstance(context) }
        val spotifyRepo = host.spotifyRepo
        val ytmRepo = host.ytmRepo
        // In-app updater: the startup check leaves the new release here (if any) and the
        // changelog+download dialog is rendered as an overlay (visible both in the app and on the
        // standby screen). The manual check from Settings reuses the same dialog.
        var pendingUpdate by remember { mutableStateOf<com.sahur.app.update.AppUpdate.UpdateInfo?>(null) }
        // Restore the experimental web-player mode so the transport controls keep driving the page across
        // restarts. The WebView itself is created lazily, when the screen is first opened.
        LaunchedEffect(Unit) {
            val prefs = context.getSharedPreferences("sahur_settings", android.content.Context.MODE_PRIVATE)
            if (prefs.getBoolean("web_player_backend", false)) {
                audioPlayerService.setWebPlayerMode(true)
            }
        }

        // Check for updates on startup (if the toggle is enabled, which it is by default).
        // Silent: if the network fails or you're already up to date, it stays out of the way; it only
        // opens the dialog when a new version exists.
        LaunchedEffect(Unit) {
            val prefs = context.getSharedPreferences("sahur_settings", android.content.Context.MODE_PRIVATE)
            if (prefs.getBoolean("check_updates_on_start", true)) {
                kotlinx.coroutines.delay(5_000)
                runCatching { com.sahur.app.update.AppUpdate.check(context) }
                    .getOrNull()?.let { pendingUpdate = it }
            }
        }

        // Silent Drive sync on app open (shared since 5.x: DriveAutoSync says when).
        com.sahur.app.ui.screens.DriveAutoSync(spotifyRepo, ytmRepo)

        // Updater overlay: shown over any screen (app or standby), but not over the sign-in, which
        // stands in place of the app; it waits there until the sign-in closes. Read live: the root
        // decides while this keeps running.
        pendingUpdate?.let { info ->
            if (!host.isSigningIn) {
                com.sahur.app.update.UpdateAvailableDialog(info = info, onDismiss = { pendingUpdate = null })
            }
        }
    }

    @Composable
    override fun SettingsSections(slot: SettingsSlot, host: ShellHost) = AndroidSettingsSections(slot, host)

    @Composable
    override fun SettingsActions(host: ShellHost) = AndroidSettingsActions()

    @Composable
    override fun EasterEggPage(url: String, onClose: () -> Unit) {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(OnAccent)) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : android.webkit.WebViewClient() {
                                // A dead renderer closes the page instead of the app.
                                override fun onRenderProcessGone(
                                    view: android.webkit.WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?
                                ): Boolean {
                                    onClose()
                                    return true
                                }
                            }
                            loadUrl(url)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 8.dp)) {
                    Text("✕", color = LightText, fontSize = 20.sp)
                }
            }
        }
    }

    // The core answers Spotify's titles in this language; AppCompat recreates the activity in it.
    override fun applyLanguage(code: String) {
        val langCode = if (code == "system") android.content.res.Resources.getSystem().configuration.locales[0].language else code
        com.sahur.app.bridge.NativeEngine.setLanguageNative(langCode)
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            if (code == "system") androidx.core.os.LocaleListCompat.getEmptyLocaleList()
            else androidx.core.os.LocaleListCompat.forLanguageTags(code)
        )
    }

    @Composable
    override fun PlatformScreen(screen: Screen, host: ShellHost) {
        val context = LocalContext.current
        val audioPlayerService = remember { AudioPlayerService.getInstance(context) }
        val playerState by audioPlayerService.state.collectAsState()
        val currentTrack = playerState.currentTrack
        when (screen) {
            is Screen.WebPlayer -> {
                com.sahur.app.webplayer.WebPlayerScreen(
                    onBackClick = { host.back() },
                    // Silence Sahur's own engine so two sources never overlap — but not when
                    // web mode is on, where pause() is forwarded to the page and would stop the
                    // very thing this screen is showing.
                    onEnter = {
                        if (!audioPlayerService.isWebPlayerMode) audioPlayerService.pause()
                    }
                )
            }
            is Screen.CustomDownload -> {
                com.sahur.app.ui.screens.CustomDownloadScreen(
                    downloads = com.sahur.app.ui.LocalAppServices.current.customDownloads!!,
                    onBack = { host.back() }
                )
            }
            is Screen.AudioLab -> {
                com.sahur.app.ui.screens.AudioLabScreen(onBack = { host.back() })
            }
            else -> Unit
        }
    }
}

// sharedUi/src/desktopMain/kotlin/com/sahur/app/ui/DesktopAppShell.kt
package com.sahur.app.ui

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.Screen
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.ytm_account
import com.sahur.app.ui.resources.ytm_account_window
import com.sahur.app.ui.resources.cancel
import com.sahur.app.ui.resources.desktop_screen_not_here
import com.sahur.app.ui.resources.desktop_settings_not_here
import com.sahur.app.ui.resources.desktop_sign_in_cookie
import com.sahur.app.ui.resources.desktop_sign_in_help
import com.sahur.app.ui.resources.desktop_sign_in_open_window
import com.sahur.app.ui.resources.desktop_sign_in_paste_instead
import com.sahur.app.ui.resources.desktop_sign_in_waiting
import com.sahur.app.ui.resources.desktop_sign_in_waiting_help
import com.sahur.app.ui.resources.desktop_sign_in_window_failed
import com.sahur.app.ui.resources.spotify_sign_in
import java.io.File
import org.jetbrains.compose.resources.stringResource

private val Background: androidx.compose.ui.graphics.Color get() = DarkBackground

/**
 * [AppShell] on the desktop. Signing in is the phone's: Spotify's login page, here in the system's
 * own webview in a window of its own (`sahur-login`, [LoginHelper]; docs serie-4.x/27, phase H),
 * and the `sp_dc` cookie it leaves. Pasting the cookie by hand stays, for when that window cannot
 * open and for whoever prefers it. The screens not moved yet say so, with a way back. [onLanguage]
 * is the window's: it puts the interface in the language Settings picked.
 */
class DesktopAppShell(private val onLanguage: (String) -> Unit = {}) : AppShell {
    @Composable
    override fun SignIn(onLogin: (String) -> Unit, onCancel: () -> Unit) {
        val helper = remember { LoginHelper.locate() }
        var inWindow by remember { mutableStateOf(helper != null) }
        // Why the window is not there, said above the pasted cookie rather than swallowed.
        var windowFailure by remember { mutableStateOf<String?>(null) }
        if (helper != null && inWindow) {
            WindowSignIn(
                helper,
                onLogin = onLogin,
                onCancel = onCancel,
                onPasteInstead = { failure ->
                    windowFailure = failure
                    inWindow = false
                },
            )
        } else {
            PasteSignIn(
                failure = windowFailure,
                onLogin = onLogin,
                onCancel = onCancel,
                onOpenWindow = if (helper == null) null else ({
                    windowFailure = null
                    inWindow = true
                }),
            )
        }
    }

    /**
     * The Spotify window is open and this one waits for it. Leaving this screen — Cancel, back, the
     * cookie instead — closes it ([LoginSession.stop]); closing it is a cancel here too.
     */
    @Composable
    private fun WindowSignIn(
        helper: File,
        onLogin: (String) -> Unit,
        onCancel: () -> Unit,
        onPasteInstead: (failure: String?) -> Unit,
    ) {
        val session = remember(helper) { LoginSession(helper) }
        // The answer can take minutes; by then the root may have recomposed with new callbacks.
        val loggedIn by rememberUpdatedState(onLogin)
        val cancelled by rememberUpdatedState(onCancel)
        val pasteInstead by rememberUpdatedState(onPasteInstead)
        DisposableEffect(session) { onDispose { session.stop() } }
        LaunchedEffect(session) {
            when (val outcome = session.await()) {
                is LoginOutcome.SignedIn -> loggedIn(outcome.spDc)
                LoginOutcome.Closed -> cancelled()
                is LoginOutcome.Failed -> pasteInstead(outcome.reason)
            }
        }
        Page(stringResource(Res.string.spotify_sign_in), onBack = onCancel) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.5.dp)
                Text(stringResource(Res.string.desktop_sign_in_waiting), color = LightText, style = com.sahur.app.ui.design.Type.Title)
            }
            Text(stringResource(Res.string.desktop_sign_in_waiting_help), color = SecondaryText)
            Button(onClick = onCancel) { Text(stringResource(Res.string.cancel)) }
            TextButton(onClick = { onPasteInstead(null) }) {
                Text(stringResource(Res.string.desktop_sign_in_paste_instead))
            }
        }
    }

    /** The `sp_dc` cookie pasted by hand: the way in before the window, and its fallback now. */
    @Composable
    private fun PasteSignIn(
        failure: String?,
        onLogin: (String) -> Unit,
        onCancel: () -> Unit,
        onOpenWindow: (() -> Unit)?,
    ) {
        var cookie by remember { mutableStateOf("") }
        Page(stringResource(Res.string.spotify_sign_in), onBack = onCancel) {
            failure?.let {
                Text(stringResource(Res.string.desktop_sign_in_window_failed, it), color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Meta)
            }
            Text(stringResource(Res.string.desktop_sign_in_help), color = SecondaryText)
            OutlinedTextField(
                value = cookie,
                onValueChange = { cookie = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(Res.string.desktop_sign_in_cookie)) },
                visualTransformation = PasswordVisualTransformation(),
            )
            Button(
                enabled = cookie.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
                onClick = { onLogin(cookie) },
            ) { Text(stringResource(Res.string.spotify_sign_in)) }
            Button(onClick = onCancel) { Text(stringResource(Res.string.cancel)) }
            onOpenWindow?.let { open ->
                TextButton(onClick = open) {
                    Text(stringResource(Res.string.desktop_sign_in_open_window))
                }
            }
        }
    }

    override val ytmSignIn: (@Composable (onCookie: (String) -> Unit, onCancel: () -> Unit) -> Unit)? by lazy {
        LoginHelper.locate()?.let { helper -> { onCookie, onCancel -> YtmWindow(helper, onCookie, onCancel) } }
    }

    /** Google's page is open in the helper's window and this one waits for it. */
    @Composable
    private fun YtmWindow(helper: File, onCookie: (String) -> Unit, onCancel: () -> Unit) {
        val session = remember(helper) { LoginSession(helper, youtubeMusic = true) }
        val signedIn by rememberUpdatedState(onCookie)
        val cancelled by rememberUpdatedState(onCancel)
        var failure by remember { mutableStateOf<String?>(null) }
        DisposableEffect(session) { onDispose { session.stop() } }
        LaunchedEffect(session) {
            when (val outcome = session.await()) {
                is LoginOutcome.SignedIn -> signedIn(outcome.spDc)
                LoginOutcome.Closed -> cancelled()
                is LoginOutcome.Failed -> failure = outcome.reason
            }
        }
        Page(stringResource(Res.string.ytm_account), onBack = onCancel) {
            val why = failure
            if (why != null) Text(why, color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Meta)
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.5.dp)
                Text(stringResource(Res.string.ytm_account_window), color = LightText, style = com.sahur.app.ui.design.Type.Title)
            }
            Button(onClick = onCancel) { Text(stringResource(Res.string.cancel)) }
        }
    }

    // Nothing to clear: every Spotify window starts with an empty cookie jar of its own.
    override fun onLoginFailed() = Unit

    // The phone's check for an update on launch; the release page instead of an install.
    @Composable
    override fun StartupEffects(host: ShellHost) {
        DesktopStartupUpdateCheck(host)
        com.sahur.app.ui.screens.DriveAutoSync(host.spotifyRepo, host.ytmRepo)
    }

    @Composable
    override fun SystemBars(landscape: Boolean) = Unit

    override suspend fun resolveMapsLink(url: String): Screen.TravelWithDestination? = null

    @Composable
    override fun PlatformScreen(screen: Screen, host: ShellHost) {
        if (screen is Screen.CustomDownload) {
            com.sahur.app.ui.screens.CustomDownloadScreen(LocalAppServices.current.customDownloads!!, onBack = host.back)
            return
        }
        if (screen is Screen.AudioLab) {
            com.sahur.app.ui.screens.AudioLabScreen(onBack = host.back)
            return
        }
        Page("", onBack = host.back) {
            Text(stringResource(Res.string.desktop_screen_not_here), color = SecondaryText)
        }
    }

    // What the phone has in General beside the shared sections (yt-dlp, Drive, storage) comes with
    // those features; the DJ's is shared, and the window's is the desktop's own. Advanced has the
    // phone's update check and log viewer. The other categories say they are not here yet.
    @Composable
    override fun SettingsSections(slot: SettingsSlot, host: ShellHost) {
        when (slot) {
            SettingsSlot.PLAYBACK -> {
                com.sahur.app.ui.screens.AutoplayRadioSection()
                com.sahur.app.ui.screens.FadeBetweenSongsSection()
                com.sahur.app.ui.screens.ShuffleSection()
                com.sahur.app.ui.screens.PreviousButtonSection()
                com.sahur.app.ui.screens.PauseFadeSection()
                com.sahur.app.ui.screens.SkipSilenceSection()
            }
            SettingsSlot.SOUND -> {
                com.sahur.app.ui.screens.NormalizeVolumeSection()
                com.sahur.app.ui.screens.EqualizerSection()
                com.sahur.app.ui.screens.AutoEqSection()
                com.sahur.app.ui.screens.StereoToolsSection()
            }
            SettingsSlot.LIBRARY -> {
                com.sahur.app.ui.screens.LocalMusicSection()
                com.sahur.app.ui.screens.BlocklistSection()
            }
            SettingsSlot.SOURCES -> {
                com.sahur.app.ui.screens.AudioSourcesOrderSection()
                com.sahur.app.ui.screens.InvidiousBackendSection()
                com.sahur.app.ui.screens.DeezerBackendSection()
                com.sahur.app.ui.screens.SubsonicBackendSection()
            }
            SettingsSlot.DATA -> {
                com.sahur.app.ui.screens.DriveSyncSection(host.spotifyRepo, host.ytmRepo)
                com.sahur.app.ui.screens.DataExportSection()
                com.sahur.app.ui.screens.AdvancedDataSection()
                com.sahur.app.ui.screens.CacheStorageSection()
            }
            SettingsSlot.DJ -> com.sahur.app.ui.screens.DjSettingsSection()
            SettingsSlot.GENERAL -> DesktopWindowSection()
            SettingsSlot.SERVICES -> {
                com.sahur.app.ui.screens.CastingSection()
                com.sahur.app.ui.screens.ListenBrainzSection()
                com.sahur.app.ui.screens.LastFmSection()
                DesktopMcpSection()
            }
            SettingsSlot.DOWNLOADS -> {
                com.sahur.app.ui.screens.DownloadFolderSection { com.sahur.app.bridge.DesktopMp3.Switch() }
                com.sahur.app.ui.screens.CustomDownloadSection(LocalAppServices.current.customDownloads!!) { host.navigate(Screen.CustomDownload) }
            }
            SettingsSlot.ADVANCED -> {
                DesktopUpdatesSection()
                com.sahur.app.ui.screens.DiagnosticsSection(onViewLogs = { host.navigate(Screen.LogViewer) })
                com.sahur.app.ui.screens.SpotifyHashInspectorSection()
            }
        }
    }

    @Composable
    override fun EasterEggPage(url: String, onClose: () -> Unit) {
        val platform = LocalAppPlatform.current
        LaunchedEffect(url) {
            platform.openUrl(url)
            onClose()
        }
    }

    // The phone's refresh button in Settings' top bar: check for an update now.
    @Composable
    override fun SettingsActions(host: ShellHost) = DesktopUpdateAction()

    override fun applyLanguage(code: String) = onLanguage(code)

    @Composable
    private fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(Background).padding(16.dp)) {
            Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Glyphs.ArrowBack, contentDescription = null, tint = LightText)
                }
                if (title.isNotEmpty()) Text(title, color = LightText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                content()
            }
        }
    }
}

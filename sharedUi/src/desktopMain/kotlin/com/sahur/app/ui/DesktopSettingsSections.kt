// sharedUi/src/desktopMain/kotlin/com/sahur/app/ui/DesktopSettingsSections.kt
package com.sahur.app.ui

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.resources.upd_whats_new
import com.sahur.app.ui.resources.upd_failed_download
import com.sahur.app.ui.resources.upd_starting
import com.sahur.app.ui.resources.upd_downloading
import com.sahur.app.ui.resources.upd_skip
import com.sahur.app.ui.resources.upd_later
import com.sahur.app.ui.resources.upd_now
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.sahur.app.ui.design.AlertDialog
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.platform.Log
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.desktop_close_to_tray
import com.sahur.app.ui.resources.desktop_close_to_tray_desc
import com.sahur.app.ui.resources.desktop_close_to_tray_unavailable
import com.sahur.app.ui.resources.desktop_logs_desc
import com.sahur.app.ui.resources.desktop_mcp_copied
import com.sahur.app.ui.resources.desktop_mcp_copy_config
import com.sahur.app.ui.resources.desktop_mcp_enable
import com.sahur.app.ui.resources.desktop_mcp_enable_desc
import com.sahur.app.ui.resources.desktop_mcp_listening
import com.sahur.app.ui.resources.desktop_mcp_section
import com.sahur.app.ui.resources.desktop_update_package
import com.sahur.app.ui.resources.desktop_window_section
import com.sahur.app.ui.resources.settings_diagnostics
import com.sahur.app.ui.resources.settings_view_logs
import com.sahur.app.ui.resources.update_available_title
import com.sahur.app.ui.resources.update_cancel
import com.sahur.app.ui.resources.update_check
import com.sahur.app.ui.resources.update_check_failed
import com.sahur.app.ui.resources.update_private
import com.sahur.app.ui.resources.update_check_on_start
import com.sahur.app.ui.resources.update_check_on_start_desc
import com.sahur.app.ui.resources.update_checking
import com.sahur.app.ui.resources.update_open_github
import com.sahur.app.ui.resources.update_up_to_date
import com.sahur.app.ui.screens.SettingSwitchRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val Green: androidx.compose.ui.graphics.Color get() = Accent
private val CardColor: androidx.compose.ui.graphics.Color get() = DarkSurface

/** The desktop's own settings, where the window (desktopApp's Main.kt) reads them. */
object DesktopSettings {
    /** Closing the window leaves Sahur playing in the tray (default: closing quits). */
    const val CLOSE_TO_TRAY = "desktop_close_to_tray"

    /** The phone's key, so the switch means the same on both. */
    const val CHECK_UPDATES_ON_START = "check_updates_on_start"

    /** Whether this desktop shows tray icons at all (GNOME without an extension does not). */
    val traySupported: Boolean
        get() = runCatching { java.awt.SystemTray.isSupported() }.getOrDefault(false)
}

@Composable
private fun SectionTitle(text: String) = com.sahur.app.ui.design.SectionHeading(text)

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    FlatCard(colors = CardDefaults.cardColors(containerColor = CardColor), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

/** General: what closing the window does. */
@Composable
internal fun DesktopWindowSection() {
    val prefs = LocalAppPlatform.current.prefs()
    val supported = remember { DesktopSettings.traySupported }
    var closeToTray by remember { mutableStateOf(prefs.getBoolean(DesktopSettings.CLOSE_TO_TRAY, false)) }
    SectionTitle(stringResource(Res.string.desktop_window_section))
    SectionCard {
        if (supported) {
            SettingSwitchRow(
                title = stringResource(Res.string.desktop_close_to_tray),
                desc = stringResource(Res.string.desktop_close_to_tray_desc),
                checked = closeToTray,
                onChange = {
                    closeToTray = it
                    prefs.putBoolean(DesktopSettings.CLOSE_TO_TRAY, it)
                },
            )
        } else {
            Text(stringResource(Res.string.desktop_close_to_tray_unavailable), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
        }
    }
}

/**
 * General: AI agents over MCP (docs serie-4.x/34). The switch opens or closes the loopback endpoint
 * at once; the configuration copied names this launcher with `--mcp`, the stdio relay every agent
 * can start, so nothing secret goes on the clipboard.
 */
@Composable
internal fun DesktopMcpSection() {
    val platform = LocalAppPlatform.current
    val prefs = platform.prefs()
    var enabled by remember { mutableStateOf(prefs.getBoolean(com.sahur.app.mcp.DesktopMcp.ENABLED, false)) }
    val endpoint by com.sahur.app.mcp.DesktopMcp.endpoint.collectAsState()
    val copiedMsg = stringResource(Res.string.desktop_mcp_copied)
    SectionTitle(stringResource(Res.string.desktop_mcp_section))
    SectionCard {
        SettingSwitchRow(
            title = stringResource(Res.string.desktop_mcp_enable),
            desc = stringResource(Res.string.desktop_mcp_enable_desc),
            checked = enabled,
            onChange = {
                enabled = it
                prefs.putBoolean(com.sahur.app.mcp.DesktopMcp.ENABLED, it)
                com.sahur.app.mcp.DesktopMcp.apply(it)
            },
        )
        endpoint?.let { open ->
            Spacer(Modifier.height(8.dp))
            Text(stringResource(Res.string.desktop_mcp_listening, open.url), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    platform.copyToClipboard("Sahur MCP", mcpClientConfig())
                    platform.toast(copiedMsg)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                shape = AppShape(10.dp),
            ) {
                Text(stringResource(Res.string.desktop_mcp_copy_config), color = LightText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The `mcpServers` entry most agents read (Claude, Cursor, VS Code…): this launcher, `--mcp`. */
internal fun mcpClientConfig(): String {
    val launcher = System.getProperty("jpackage.app-path")
        ?: ProcessHandle.current().info().command().orElse("sahur")
    val escaped = launcher.replace("\\", "\\\\").replace("\"", "\\\"")
    return "{\n  \"mcpServers\": {\n    \"sahur\": {\n      \"command\": \"$escaped\",\n      \"args\": [\"--mcp\"]\n    }\n  }\n}\n"
}

/**
 * Advanced: the update check, as on the phone (check on launch, check now), ending in the release
 * page instead of an install.
 */
@Composable
internal fun DesktopUpdatesSection() {
    val platform = LocalAppPlatform.current
    val prefs = platform.prefs()
    var checkOnStart by remember { mutableStateOf(prefs.getBoolean(DesktopSettings.CHECK_UPDATES_ON_START, true)) }
    val check = rememberUpdateCheck()
    check.found?.let { info -> DesktopUpdateDialog(info, onDismiss = check::dismiss) }

    SectionTitle(stringResource(Res.string.update_check))
    SectionCard {
        SettingSwitchRow(
            title = stringResource(Res.string.update_check_on_start),
            desc = stringResource(Res.string.update_check_on_start_desc),
            checked = checkOnStart,
            onChange = {
                checkOnStart = it
                prefs.putBoolean(DesktopSettings.CHECK_UPDATES_ON_START, it)
            },
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = check::start,
            enabled = !check.checking,
            colors = ButtonDefaults.buttonColors(containerColor = Green),
            shape = AppShape(10.dp),
        ) {
            if (check.checking) {
                CircularProgressIndicator(color = LightText, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.update_checking), color = LightText, fontWeight = FontWeight.Bold)
            } else {
                Text(stringResource(Res.string.update_check), color = LightText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Settings' top bar: the phone's refresh button, which checks for an update. */
@Composable
internal fun DesktopUpdateAction() {
    val check = rememberUpdateCheck()
    check.found?.let { info -> DesktopUpdateDialog(info, onDismiss = check::dismiss) }
    if (check.checking) {
        CircularProgressIndicator(color = Green, strokeWidth = 2.dp, modifier = Modifier.size(20.dp).padding(end = 4.dp))
        Spacer(Modifier.width(8.dp))
    } else {
        IconButton(onClick = check::start) {
            Icon(Glyphs.Refresh, contentDescription = stringResource(Res.string.update_check), tint = LightText)
        }
    }
}

/**
 * The check on launch, silent unless there is something new, as the phone's; not over the sign-in,
 * where it waits until that closes. Not for a run from Gradle, which has no version to compare.
 */
@Composable
internal fun DesktopStartupUpdateCheck(host: ShellHost) {
    val platform = LocalAppPlatform.current
    var pending by remember { mutableStateOf<DesktopUpdate.UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        if (platform.appVersion.isBlank()) return@LaunchedEffect
        if (!platform.prefs().getBoolean(DesktopSettings.CHECK_UPDATES_ON_START, true)) return@LaunchedEffect
        pending = runCatching { DesktopUpdate.check(platform.appVersion) }
            .onFailure { Log.w("DesktopUpdate", "the check on launch failed: ${it.message}") }
            .getOrNull()?.takeIf { it.tag != platform.prefs().getString("update_skipped") }
    }
    pending?.let { info ->
        if (!host.isSigningIn) DesktopUpdateDialog(info, onDismiss = { pending = null })
    }
}

/** One manual check: its progress, what it found, and the toasts for "nothing new" and "failed". */
private class UpdateCheck(private val scope: CoroutineScope, private val platform: AppPlatform) {
    var checking by mutableStateOf(false)
        private set
    var found by mutableStateOf<DesktopUpdate.UpdateInfo?>(null)
        private set

    fun start() {
        if (checking) return
        checking = true
        scope.launch {
            val result = runCatching { DesktopUpdate.check(platform.appVersion) }
            checking = false
            result.onSuccess { info ->
                if (info != null) found = info else platform.toast(Res.string.update_up_to_date)
            }.onFailure {
                Log.w("DesktopUpdate", "the check failed: ${it.message}")
                platform.toast(if (it is DesktopUpdate.NotPublic) Res.string.update_private else Res.string.update_check_failed)
            }
        }
    }

    fun dismiss() {
        found = null
    }
}

@Composable
private fun rememberUpdateCheck(): UpdateCheck {
    val platform = LocalAppPlatform.current
    val scope = rememberCoroutineScope()
    return remember(scope, platform) { UpdateCheck(scope, platform) }
}

@Composable
internal fun DesktopUpdateDialog(info: DesktopUpdate.UpdateInfo, onDismiss: () -> Unit) {

	val Platform = LocalAppPlatform.current
	val Scope = rememberCoroutineScope()
	val CanInstall = remember(info) { DesktopUpdate.CanInstall(info) }
	var Progress by remember { mutableStateOf<Float?>(null) }
	var IsStarting by remember { mutableStateOf(false) }
	var IsFailed by remember { mutableStateOf(false) }
	val IsBusy = Progress != null || IsStarting

	fun Start() {

		if (!CanInstall) {
			Platform.openUrl(info.htmlUrl)
			onDismiss()
			return
		}

		IsFailed = false
		Progress = 0f
		Scope.launch {
			try {

				if (DesktopUpdate.Launcher != null) {

					IsStarting = true
					DesktopUpdate.StartLauncher()
					kotlinx.coroutines.delay(20_000)
					Progress = null
					IsStarting = false
					return@launch

				}

				val Setup = DesktopUpdate.Download(info) { Progress = it }
				IsStarting = true
				DesktopUpdate.Install(Setup)

			} catch (Error: kotlinx.coroutines.CancellationException) {
				throw Error
			} catch (Error: Exception) {

				Log.w("DesktopUpdate", "[DesktopUpdate] the update failed: ${Error.message}")
				Progress = null
				IsStarting = false
				IsFailed = true

			}
		}

	}

	AlertDialog(
		onDismissRequest = { if (!IsBusy) onDismiss() },
		containerColor = CardColor,
		shape = com.sahur.app.ui.theme.AppShape(24.dp),
		title = {
			Column {

				Text(stringResource(Res.string.update_available_title), color = LightText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
				Text(info.title.ifBlank { info.tag }, color = Green, style = com.sahur.app.ui.design.Type.Strong)

			}
		},
		text = {
			Column {

				Text(stringResource(Res.string.upd_whats_new), color = SecondaryText, style = com.sahur.app.ui.design.Type.Strong)
				Text(
					DesktopUpdate.plainNotes(info.body).ifBlank { info.tag }, color = SecondaryText, style = com.sahur.app.ui.design.Type.Body,
					modifier = Modifier.padding(top = 4.dp).heightIn(max = 280.dp).verticalScroll(rememberScrollState()))

				Progress?.let { Value ->

					Spacer(Modifier.height(16.dp))
					Text(
						if (IsStarting) stringResource(Res.string.upd_starting) else stringResource(Res.string.upd_downloading, (Value * 100).toInt()),
						color = LightText, style = com.sahur.app.ui.design.Type.Meta)
					androidx.compose.material3.LinearProgressIndicator({ Value }, Modifier.fillMaxWidth().padding(top = 6.dp), color = Green)

				}
				if (IsFailed) Text(stringResource(Res.string.upd_failed_download), color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.padding(top = 14.dp))

			}
		},
		confirmButton = {
			Button(::Start, enabled = !IsBusy, colors = ButtonDefaults.buttonColors(containerColor = Green), shape = com.sahur.app.ui.theme.AppShape(12.dp)) {
				Text(stringResource(if (CanInstall) Res.string.upd_now else Res.string.update_open_github), color = LightText, fontWeight = FontWeight.Bold)
			}
		},
		dismissButton = {
			if (IsBusy) return@AlertDialog
			TextButton({

				Platform.prefs().putString("update_skipped", info.tag)
				onDismiss()

			}) { Text(stringResource(Res.string.upd_skip), color = SecondaryText) }
			TextButton(onDismiss) { Text(stringResource(Res.string.upd_later), color = LightText) }
		},
	)

}

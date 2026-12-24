// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsYtmAccount.kt
package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.sahur.app.ui.design.AlertDialog
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.bridge.YtmAccountSession
import com.sahur.app.ui.AppShell
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.formatTemplate
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.cancel
import com.sahur.app.ui.resources.ytm_account
import com.sahur.app.ui.resources.ytm_account_checking
import com.sahur.app.ui.resources.ytm_account_connect
import com.sahur.app.ui.resources.ytm_account_cookie
import com.sahur.app.ui.resources.ytm_account_copied
import com.sahur.app.ui.resources.ytm_account_counts
import com.sahur.app.ui.resources.ytm_account_desc
import com.sahur.app.ui.resources.ytm_account_disconnect
import com.sahur.app.ui.resources.ytm_account_expired
import com.sahur.app.ui.resources.ytm_account_network
import com.sahur.app.ui.resources.ytm_account_not_saved
import com.sahur.app.ui.resources.ytm_account_paste
import com.sahur.app.ui.resources.ytm_account_paste_help
import com.sahur.app.ui.resources.ytm_account_refresh
import com.sahur.app.ui.resources.ytm_account_refused
import com.sahur.app.ui.resources.ytm_account_risk
import com.sahur.app.ui.resources.ytm_account_sign_in
import com.sahur.app.ui.resources.ytm_account_to_account
import com.sahur.app.ui.resources.ytm_account_to_device
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val Green: androidx.compose.ui.graphics.Color get() = Accent

/** Settings → Integrations: the person's own YouTube Music account ([YtmAccountSession]). */
@Composable
fun YtmAccountSection(shell: AppShell, repo: YtMusicRepository) {
    val session = YtmAccountSession
    val platform = LocalAppPlatform.current
    val scope = rememberCoroutineScope()
    var connecting by remember { mutableStateOf(false) }
    val copied = stringResource(Res.string.ytm_account_copied)
    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.ytm_account))
    FlatCard(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.ytm_account_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            ProblemText()
            val account = session.account
            if (account == null) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { connecting = true }, enabled = !session.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = OnAccent),
                ) { Text(stringResource(if (session.busy) Res.string.ytm_account_checking else Res.string.ytm_account_connect)) }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(listOf(account.name, account.handle).filter { it.isNotBlank() }.joinToString(" · "), color = LightText, fontWeight = FontWeight.SemiBold)
                val lib = session.library
                Text(
                    if (session.busy) stringResource(Res.string.ytm_account_checking)
                    else stringResource(Res.string.ytm_account_counts, lib.tracks.size, lib.albums.size, lib.artists.size, lib.playlists.size),
                    color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                @Composable
                fun Action(label: String, run: suspend () -> Unit) =
                    TextButton(onClick = { scope.launch { run() } }, enabled = !session.busy) { Text(label, color = Green, style = com.sahur.app.ui.design.Type.Meta) }
                Action(stringResource(Res.string.ytm_account_refresh)) { session.refresh() }
                Action(stringResource(Res.string.ytm_account_to_account)) { platform.toast(formatTemplate(copied, session.copyToAccount(repo))) }
                Action(stringResource(Res.string.ytm_account_to_device)) { platform.toast(formatTemplate(copied, session.copyToDevice(repo))) }
                Action(stringResource(Res.string.ytm_account_disconnect)) { session.disconnect() }
            }
        }
    }
    if (connecting) ConnectDialog(shell, onDone = { connecting = false })
}

@Composable
private fun ProblemText() {
    val text = when (YtmAccountSession.problem) {
        null -> return
        YtmAccountSession.Problem.REFUSED -> Res.string.ytm_account_refused
        YtmAccountSession.Problem.EXPIRED -> Res.string.ytm_account_expired
        YtmAccountSession.Problem.NETWORK -> Res.string.ytm_account_network
        YtmAccountSession.Problem.NOT_SAVED -> Res.string.ytm_account_not_saved
    }
    Text(stringResource(text), color = Color(0xFFFFB74D), style = com.sahur.app.ui.design.Type.Micro, modifier = Modifier.padding(top = 6.dp))
}

/** What it means first; then Google's page, or the cookie by hand for who prefers it. */
@Composable
private fun ConnectDialog(shell: AppShell, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val page = shell.ytmSignIn
    var signingIn by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(page == null) }
    var cookie by remember { mutableStateOf("") }
    fun connect(with: String) {
        signingIn = false
        scope.launch { if (YtmAccountSession.connect(with)) onDone() }
    }
    if (signingIn && page != null) {
        Dialog(onDismissRequest = { signingIn = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(DarkBackground)) { page({ connect(it) }, { signingIn = false }) }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(Res.string.ytm_account)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.ytm_account_risk), style = com.sahur.app.ui.design.Type.Meta)
                ProblemText()
                if (pasting) {
                    Text(stringResource(Res.string.ytm_account_paste_help), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                    OutlinedTextField(
                        value = cookie, onValueChange = { cookie = it }, singleLine = true,
                        label = { Text(stringResource(Res.string.ytm_account_cookie)) },
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    TextButton(onClick = { pasting = true }) { Text(stringResource(Res.string.ytm_account_paste), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !YtmAccountSession.busy && (!pasting || cookie.isNotBlank()),
                onClick = { if (pasting) connect(cookie) else signingIn = true },
            ) {
                Text(
                    stringResource(
                        when {
                            YtmAccountSession.busy -> Res.string.ytm_account_checking
                            pasting -> Res.string.ytm_account_connect
                            else -> Res.string.ytm_account_sign_in
                        }
                    ),
                    color = Green,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(Res.string.cancel)) } },
    )
}

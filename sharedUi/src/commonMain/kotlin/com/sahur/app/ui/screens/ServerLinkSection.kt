package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Text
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
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.sync.ServerLink
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * "Link my Sahur server": gives the person's own sahur-server this app's Spotify session, so the
 * web interface it serves opens with the account (docs serie-4.x/28 §5 bis). The address and the
 * server account's name are kept; its password is not — it is asked each time, and only the server
 * keeps it (hashed).
 */
@Composable
fun ServerLinkSection(spotifyRepository: SpotifyRepository?) {
    val platform = LocalAppPlatform.current
    val prefs = remember { platform.prefs() }
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(prefs.getString(KEY_ADDRESS).orEmpty()) }
    var user by remember { mutableStateOf(prefs.getString(KEY_USER).orEmpty()) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ServerLink.Outcome?>(null) }
    val cookie = spotifyRepository?.linkableCookie()

    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.server_link_title))
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.server_link_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            if (cookie == null) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.server_link_no_session), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                return@Column
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = address, onValueChange = { address = it },
                label = { Text(stringResource(Res.string.server_link_address)) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = user, onValueChange = { user = it },
                label = { Text(stringResource(Res.string.server_link_user)) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                label = { Text(stringResource(Res.string.server_link_password)) },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    busy = true
                    outcome = null
                    prefs.putString(KEY_ADDRESS, address.trim())
                    prefs.putString(KEY_USER, user.trim())
                    scope.launch {
                        outcome = ServerLink.link(address, user, password, cookie)
                        if (outcome == ServerLink.Outcome.Linked) password = ""
                        busy = false
                    }
                },
                enabled = !busy && address.isNotBlank() && user.isNotBlank() && password.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
                else Text(stringResource(Res.string.server_link_button), color = LightText, style = com.sahur.app.ui.design.Type.Micro)
            }
            outcome?.let { result ->
                Spacer(Modifier.height(6.dp))
                val text = when (result) {
                    ServerLink.Outcome.Linked -> stringResource(Res.string.server_link_ok)
                    ServerLink.Outcome.Insecure -> stringResource(Res.string.server_link_insecure)
                    ServerLink.Outcome.BadAddress -> stringResource(Res.string.server_link_bad_address)
                    ServerLink.Outcome.WrongToken -> stringResource(Res.string.server_link_wrong_token)
                    is ServerLink.Outcome.Refused -> stringResource(Res.string.server_link_refused, result.reason)
                    is ServerLink.Outcome.Failed -> stringResource(Res.string.server_link_failed, result.reason)
                }
                Text(text, color = if (result == ServerLink.Outcome.Linked) Accent else com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Micro)
            }
        }
    }
}

private const val KEY_ADDRESS = "server_link_address"
private const val KEY_USER = "server_link_user"

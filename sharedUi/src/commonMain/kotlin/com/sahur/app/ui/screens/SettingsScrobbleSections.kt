// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsScrobbleSections.kt
package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Text
import com.sahur.app.ui.design.Button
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.metrics.LastFm
import com.sahur.app.metrics.ListenBrainz
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.settings_lastfm_api_key
import com.sahur.app.ui.resources.settings_lastfm_desc
import com.sahur.app.ui.resources.settings_lastfm_password
import com.sahur.app.ui.resources.settings_lastfm_secret
import com.sahur.app.ui.resources.settings_lastfm_user
import com.sahur.app.ui.resources.settings_listenbrainz_connect
import com.sahur.app.ui.resources.settings_listenbrainz_connected
import com.sahur.app.ui.resources.settings_listenbrainz_desc
import com.sahur.app.ui.resources.settings_listenbrainz_disconnect
import com.sahur.app.ui.resources.settings_listenbrainz_invalid
import com.sahur.app.ui.resources.settings_listenbrainz_token
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The two scrobbling accounts, moved from the app's SettingsStorageSections.kt (docs serie-4.x/27,
// phase E). Both platforms scrobble through metrics.Scrobbler, so both offer the accounts.

/**
 * ListenBrainz (`18`): paste the token from the profile's settings page; it is checked against
 * ListenBrainz before it is kept, and the user name shown so a wrong account is obvious.
 */
@Composable
fun ListenBrainzSection() {
    val lb = ListenBrainz
    val prefs = LocalAppPlatform.current.prefs()
    var token by remember { mutableStateOf(prefs.getString(lb.PREF_TOKEN).orEmpty()) }
    var user by remember { mutableStateOf(prefs.getString(lb.PREF_USER)) }
    var checking by remember { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Spacer(modifier = Modifier.height(24.dp))
    Text(
        "ListenBrainz",
        color = LightText,
        style = com.sahur.app.ui.design.Type.Title,
        modifier = Modifier.padding(bottom = 8.dp)
)
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.settings_listenbrainz_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            Spacer(Modifier.height(8.dp))
            if (user != null) {
                Text(stringResource(Res.string.settings_listenbrainz_connected, user!!), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                Button(onClick = {
                    prefs.remove(lb.PREF_TOKEN); prefs.remove(lb.PREF_USER)
                    token = ""; user = null
                }) { Text(stringResource(Res.string.settings_listenbrainz_disconnect), color = com.sahur.app.ui.theme.Danger) }
            } else {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; invalid = false },
                    singleLine = true,
                    placeholder = { Text(stringResource(Res.string.settings_listenbrainz_token)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (invalid) Text(stringResource(Res.string.settings_listenbrainz_invalid), color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Micro)
                Button(
                    enabled = token.isNotBlank() && !checking,
                    onClick = {
                        checking = true
                        scope.launch {
                            val name = lb.validate(token)
                            checking = false
                            if (name == null) invalid = true
                            else {
                                prefs.putString(lb.PREF_TOKEN, token.trim()); prefs.putString(lb.PREF_USER, name)
                                user = name
                            }
                        }
                    }
                ) { Text(stringResource(Res.string.settings_listenbrainz_connect)) }
            }
        }
    }
}

/** Last.fm scrobbling (`23` §3) with the user's own API key. See [LastFm]. */
@Composable
fun LastFmSection() {
    val lf = LastFm
    val platform = LocalAppPlatform.current
    var user by remember { mutableStateOf(lf.user(platform)) }
    var apiKey by remember { mutableStateOf(lf.apiKey(platform)) }
    var secret by remember { mutableStateOf(lf.secret(platform)) }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Spacer(modifier = Modifier.height(24.dp))
    Text("Last.fm", color = LightText, style = com.sahur.app.ui.design.Type.Title, modifier = Modifier.padding(bottom = 8.dp))
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.settings_lastfm_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            Spacer(Modifier.height(8.dp))
            if (user != null) {
                Text(stringResource(Res.string.settings_listenbrainz_connected, user!!), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                Button(onClick = { lf.logout(platform); user = null }) {
                    Text(stringResource(Res.string.settings_listenbrainz_disconnect), color = com.sahur.app.ui.theme.Danger)
                }
            } else {
                @Composable
                fun field(value: String, hint: StringResource, secretText: Boolean = false, onChange: (String) -> Unit) =
                    OutlinedTextField(
                        value = value,
                        onValueChange = { onChange(it); error = null },
                        singleLine = true,
                        placeholder = { Text(stringResource(hint)) },
                        visualTransformation = if (secretText) PasswordVisualTransformation() else VisualTransformation.None,
                        modifier = Modifier.fillMaxWidth()
                    )
                field(apiKey, Res.string.settings_lastfm_api_key) { apiKey = it }
                field(secret, Res.string.settings_lastfm_secret, secretText = true) { secret = it }
                field(name, Res.string.settings_lastfm_user) { name = it }
                field(password, Res.string.settings_lastfm_password, secretText = true) { password = it }
                error?.let { Text(it, color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Micro) }
                Button(
                    enabled = !busy && apiKey.isNotBlank() && secret.isNotBlank() && name.isNotBlank() && password.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val why = lf.login(platform, apiKey, secret, name, password)
                            busy = false
                            password = ""
                            if (why == null) user = lf.user(platform) else error = why
                        }
                    }
                ) { Text(stringResource(Res.string.settings_listenbrainz_connect)) }
            }
        }
    }
}

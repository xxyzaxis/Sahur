package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import com.sahur.app.ui.design.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.metrics.SpotifyKeepUp
import com.sahur.app.platform.IO
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.settings_keepup_desc
import com.sahur.app.ui.resources.settings_keepup_follow
import com.sahur.app.ui.resources.settings_keepup_like
import com.sahur.app.ui.resources.settings_keepup_title
import com.sahur.app.ui.resources.settings_keepup_undo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** The switches of [SpotifyKeepUp]; off unless the user turns them on. */
@Composable
fun SpotifyKeepUpSection(repo: SpotifyRepository) {
    val prefs = LocalAppPlatform.current.prefs()
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(prefs.getBoolean(SpotifyKeepUp.K_ENABLED, false)) }
    var like by remember { mutableStateOf(prefs.getBoolean(SpotifyKeepUp.K_LIKE, false)) }
    var follow by remember { mutableStateOf(prefs.getBoolean(SpotifyKeepUp.K_FOLLOW, false)) }
    var automatic by remember { mutableStateOf(SpotifyKeepUp.automaticCounts(prefs)) }
    var busy by remember { mutableStateOf(false) }

    Spacer(modifier = Modifier.height(16.dp))
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            KeepUpSwitch(stringResource(Res.string.settings_keepup_title), enabled, bold = true) {
                enabled = it
                prefs.putBoolean(SpotifyKeepUp.K_ENABLED, it)
                // Switched on: the first batch now rather than at the next start.
                if (it) scope.launch { withContext(Dispatchers.IO) { SpotifyKeepUp.runIfDue(prefs, repo) } }
            }
            Text(
                stringResource(Res.string.settings_keepup_desc, SpotifyKeepUp.PLAYLIST_NAME),
                color = SecondaryText, fontSize = 12.sp
            )
            if (enabled) {
                Spacer(Modifier.height(8.dp))
                KeepUpSwitch(stringResource(Res.string.settings_keepup_like, SpotifyKeepUp.LIKE_AFTER), like) {
                    like = it; prefs.putBoolean(SpotifyKeepUp.K_LIKE, it)
                }
                KeepUpSwitch(stringResource(Res.string.settings_keepup_follow, SpotifyKeepUp.FOLLOW_AFTER), follow) {
                    follow = it; prefs.putBoolean(SpotifyKeepUp.K_FOLLOW, it)
                }
            }
            if (automatic.first + automatic.second > 0) {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.IO) { SpotifyKeepUp.undoAutomatic(prefs, repo) }
                        automatic = SpotifyKeepUp.automaticCounts(prefs)
                        busy = false
                    }
                }) {
                    Text(
                        stringResource(Res.string.settings_keepup_undo, automatic.first, automatic.second),
                        color = Color(0xFFCC2200)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepUpSwitch(label: String, checked: Boolean, bold: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, color = LightText, fontSize = if (bold) 15.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Accent)
        )
    }
}

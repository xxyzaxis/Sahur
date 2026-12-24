@file:Suppress("SpellCheckingInspection")
@file:SuppressLint("UseKtx")

package com.sahur.app.ui.screens

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sahur.app.R
import com.sahur.app.util.BatteryOptimization
import com.sahur.app.util.LogCapture
import kotlinx.coroutines.launch

// SettingsSystemSections.kt -- extraido de SettingsScreen.kt en la 3.5.
//
// Secciones de sistema: bateria, reproductor web, actualizaciones, musica local, carpeta de descargas y registro.
//
// SettingsScreen.kt eran 3 796 lineas, de las que 1 875 estaban dentro de una sola funcion. Este
// corte se lleva los ayudantes de nivel superior, que son la mitad mecanica: cada uno es una
// seccion independiente de la pantalla y ninguno comparte estado con los demas. Lo que queda en
// SettingsScreen.kt es el composable grande, que es otra conversacion.
//
// Las funciones movidas pasaron de private a internal: en Kotlin un private de nivel superior
// es privado *del fichero*, asi que moverlas sin mas las habria hecho invisibles para la pantalla
// que las llama.

// Doze exemption. Not a preference — a system state the user has to grant, shown here because when
// it is missing the symptom looks like an app bug: playback stops between songs with the screen off.
// Re-checked on every visit and after the prompt, since reinstalling the app clears it.
@Composable
internal fun WidgetSection(context: Context) {

	val Manager = remember { android.appwidget.AppWidgetManager.getInstance(context) }
	if (!Manager.isRequestPinAppWidgetSupported) return

	Spacer(Modifier.height(16.dp))
	Text(stringResource(R.string.widget_title), color = LightText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
	Text(stringResource(R.string.widget_description), color = SecondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
	com.sahur.app.ui.design.ActionButton(stringResource(R.string.widget_add)) {
		Manager.requestPinAppWidget(android.content.ComponentName(context, com.sahur.app.widget.PlayerWidgetReceiver::class.java), null, null)
	}

}

@Composable
internal fun BatteryOptimizationSection(context: Context) {
    val green = Accent
    var exempt by remember { mutableStateOf(BatteryOptimization.isExempt(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { exempt = BatteryOptimization.isExempt(context) }

    // The prompt does not report the outcome, and the user may also change it from system settings.
    LifecycleResumeEffect(Unit) {
        exempt = BatteryOptimization.isExempt(context)
        onPauseOrDispose { }
    }

    Spacer(Modifier.height(24.dp))
    Text(
        text = stringResource(R.string.settings_battery_title),
        color = green, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (exempt) Glyphs.CheckCircle else Glyphs.Cancel,
                    contentDescription = null,
                    tint = if (exempt) green else Color(0xFFE57373),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(
                        if (exempt) R.string.settings_battery_exempt
                        else R.string.settings_battery_restricted
                    ),
                    color = LightText, fontSize = 14.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_battery_desc),
                color = SecondaryText, fontSize = 12.sp
            )
            if (!exempt) {
                // On these makes the status above can stay red even when the user has already set the
                // manufacturer's own control correctly, because that control is a different switch
                // from Android's and only Android's is readable. Say so instead of looking broken.
                if (BatteryOptimization.hasVendorBatteryLayer()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_battery_vendor_hint),
                        color = Color(0xFFB0A070), fontSize = 12.sp
                    )
                }
                TextButton(onClick = {
                    // First one that opens wins: resolveActivity lies often enough here that trying
                    // is the only reliable check.
                    BatteryOptimization.requestIntents(context).firstOrNull { intent ->
                        runCatching { launcher.launch(intent) }.isSuccess
                    }
                }) { Text(stringResource(R.string.settings_battery_allow), color = green) }
            }
        }
    }
}

// Playback engine (experimental): prefer Spotify's own web player over Sahur's engine.
//
// It sits with the audio backends because that is what the user is choosing between, but it is NOT
// an entry in the provider chain: every backend there answers "give me a URL ExoPlayer can play",
// and the web player never yields one — the audio is produced, DRM-protected, inside the page. So
// it is a separate switch, with per-track fallback to the chain when the page cannot serve a track.
@Composable
internal fun WebPlayerSection(context: Context) {
    val prefs = context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()
    val green = Accent
    var enabled by remember { mutableStateOf(prefs.getBoolean("web_player_backend", false)) }
    var adblock by remember {
        mutableStateOf(com.sahur.app.webplayer.WebPlayerController.adblockEnabled(context))
    }
    var testing by remember { mutableStateOf(false) }
    var steps by remember {
        mutableStateOf<List<com.sahur.app.webplayer.WebPlayerDiagnostics.Step>>(emptyList())
    }

    Spacer(Modifier.height(24.dp))
    Text(
        text = stringResource(R.string.settings_playback_engine),
        color = green, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitchRow(
                title = stringResource(R.string.web_player_backend),
                desc = stringResource(R.string.web_player_backend_desc),
                checked = enabled,
                onChange = {
                    enabled = it
                    prefs.edit { putBoolean("web_player_backend", it) }
                    com.sahur.app.player.AudioPlayerService.instance?.setWebPlayerMode(it)
                }
            )

            Spacer(Modifier.height(8.dp))
            SettingSwitchRow(
                title = stringResource(R.string.web_player_adblock),
                desc = stringResource(R.string.web_player_adblock_desc),
                checked = adblock,
                onChange = {
                    adblock = it
                    com.sahur.app.webplayer.WebPlayerController.setAdblockEnabled(context, it)
                }
            )

            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = {
                    testing = true
                    steps = emptyList()
                    scope.launch {
                        val trackId = com.sahur.app.player.AudioPlayerService.instance
                            ?.state?.value?.currentTrack?.id
                        steps = runCatching {
                            com.sahur.app.webplayer.WebPlayerDiagnostics.run(context, trackId)
                        }.getOrDefault(emptyList())
                        testing = false
                    }
                },
                enabled = !testing
            ) { Text(stringResource(R.string.wp_test_run), color = green) }
            Text(stringResource(R.string.wp_test_hint), color = SecondaryText, fontSize = 11.sp)

            if (testing) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = green)
            }
            steps.forEach { step ->
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (step.ok) Glyphs.CheckCircle else Glyphs.Cancel,
                        contentDescription = null,
                        tint = if (step.ok) green else Color(0xFFE57373),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(stringResource(step.labelRes), color = LightText, fontSize = 13.sp)
                        if (step.detail.isNotBlank()) {
                            Text(step.detail, color = SecondaryText, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// Updates: "check on startup" toggle plus a button to check now (GitHub releases).
@Composable
internal fun UpdatesSection(context: Context) {
    val prefs = context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()
    var checkOnStart by remember { mutableStateOf(prefs.getBoolean("check_updates_on_start", true)) }
    var checking by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<com.sahur.app.update.AppUpdate.UpdateInfo?>(null) }

    update?.let { info ->
        com.sahur.app.update.UpdateAvailableDialog(info = info, onDismiss = { update = null })
    }

    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.update_check),
        color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    SettingSwitchRow(
        title = stringResource(R.string.update_check_on_start),
        desc = stringResource(R.string.update_check_on_start_desc),
        checked = checkOnStart,
        onChange = {
            checkOnStart = it
            prefs.edit { putBoolean("check_updates_on_start", it) }
        }
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            if (checking) return@Button
            checking = true
            scope.launch {
                val res = runCatching { com.sahur.app.update.AppUpdate.check(context) }
                checking = false
                res.onSuccess { info ->
                    if (info != null) update = info
                    else Toast.makeText(context, context.getString(R.string.update_up_to_date), Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, context.getString(R.string.update_check_failed), Toast.LENGTH_SHORT).show()
                }
            }
        },
        enabled = !checking,
        colors = ButtonDefaults.buttonColors(containerColor = Accent),
        shape = AppShape(10.dp)
    ) {
        if (checking) {
            CircularProgressIndicator(color = LightText, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.update_checking), color = OnAccent, fontWeight = FontWeight.Bold)
        } else {
            Text(stringResource(R.string.update_check), color = OnAccent, fontWeight = FontWeight.Bold)
        }
    }
}

// Local music and the standard downloads folder moved to :sharedUi (SettingsLocalMusicSections.kt).
// What stays is Android's own line under the downloads folder: MP3 conversion, which only its downloads do.
@Composable
internal fun DownloadMp3Switch(context: Context) {
    Spacer(Modifier.height(12.dp))
    var mp3 by remember { mutableStateOf(com.sahur.app.audio.DownloadFormat.convertToMp3(context)) }
    SettingSwitchRow(stringResource(R.string.settings_download_mp3), stringResource(R.string.settings_download_mp3_desc), mp3) {
        mp3 = it; com.sahur.app.audio.DownloadFormat.setConvertToMp3(context, it)
    }
}

// Diagnostics (moved to Advanced): enable log capture plus open the viewer.
@Composable
internal fun LoggingSection(context: Context, onViewLogs: () -> Unit) {
    val prefs = context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE)
    var loggingEnabled by remember { mutableStateOf(prefs.getBoolean("logging_capture_enabled", false)) }
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.settings_diagnostics), color = LightText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
    Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SettingSwitchRow(stringResource(R.string.settings_capture_logs), stringResource(R.string.settings_capture_logs_desc), loggingEnabled) {
                loggingEnabled = it; prefs.edit { putBoolean("logging_capture_enabled", it) }
                if (it) LogCapture.start() else LogCapture.stop()
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onViewLogs, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_view_logs), color = LightText)
            }
        }
    }
}


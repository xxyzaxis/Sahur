package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.sahur.app.ui.design.AlertDialog
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.sahur.app.ui.design.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import com.sahur.app.ui.design.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.sahur.app.ui.design.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.devices.MyDevices
import com.sahur.app.ui.AppPlatform
import com.sahur.app.bridge.YtMusicRepository
import com.sahur.app.platform.IO
import com.sahur.app.platform.Log
import com.sahur.app.sync.BackupVault
import com.sahur.app.sync.DriveAuth
import com.sahur.app.sync.DriveSync
import com.sahur.app.sync.DriveSyncPrefs
import com.sahur.app.sync.PassphraseNeeded
import com.sahur.app.sync.WrongPassphrase
import com.sahur.app.sync.SahurBackup
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.LocalAppServices
import com.sahur.app.ui.formatDateTime
import com.sahur.app.ui.formatTemplate
import com.sahur.app.ui.resources.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Google Drive sync in Settings: link, sync now, sync on start, and what gets synced. Moved from the
 * phone's Settings (5.x) with the sign-in behind [DriveAuth], so the desktop and iOS have the same
 * section; where the platform has no [DriveAuth] it is not offered.
 */
@Composable
fun DriveSyncSection(spotifyRepository: SpotifyRepository?, ytmRepository: YtMusicRepository?) {
    val auth = LocalAppServices.current.driveAuth ?: return
    val platform = LocalAppPlatform.current
    val prefs = remember { DriveSyncPrefs.of(platform) }
    val scope = rememberCoroutineScope()
    val syncManager = remember { DriveSync(platform, auth.device, spotifyRepository, ytmRepository) }

    var driveAuthMethod by remember {
        mutableStateOf(prefs.authMethod.takeIf { it in auth.methods } ?: auth.methods.first())
    }
    var driveLinked by remember { mutableStateOf(prefs.isLinked) }
    var driveAutoSync by remember { mutableStateOf(prefs.isAutoSync) }
    var driveLastSync by remember { mutableLongStateOf(prefs.lastSyncMs) }
    var drivePulledFrom by remember { mutableStateOf(prefs.pulledFrom) }
    var driveSyncing by remember { mutableStateOf(false) }
    var driveStatus by remember { mutableStateOf("") }

    val driveNeverSynced = stringResource(Res.string.settings_drive_never_synced)
    val driveSyncOkMsg = stringResource(Res.string.settings_drive_sync_ok)
    val driveSyncErrTmpl = stringResource(Res.string.settings_drive_sync_error)
    val driveNotConfiguredMsg = stringResource(Res.string.settings_drive_not_configured)
    val signIn = auth.rememberSignIn(driveAuthMethod)

    fun fail(e: Throwable) {
        driveStatus = formatTemplate(driveSyncErrTmpl, e.message ?: e::class.simpleName ?: "auth")
        platform.toast(driveStatus, long = true)
    }

    val vault = remember { BackupVault(platform.prefs()) }
    var driveEncrypted by remember { mutableStateOf(vault.key != null) }
    // The passphrase dialog: to encrypt a copy, or to let this device into one that already is.
    var askPassphrase by remember { mutableStateOf<PassphraseFor?>(null) }
    val passphraseNeededMsg = stringResource(Res.string.drive_passphrase_needed)
    val passphraseWrongMsg = stringResource(Res.string.drive_passphrase_wrong)

    // Runs a full sync (or [work], which ends in one) with an already obtained access token.
    fun runDriveSync(token: String, work: suspend DriveSync.(String) -> Unit = { syncNow(it) }) {
        driveSyncing = true
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { syncManager.work(token) } }
            driveSyncing = false
            driveEncrypted = vault.key != null
            result.fold(
                onSuccess = {
                    driveLastSync = prefs.lastSyncMs
                    drivePulledFrom = prefs.pulledFrom
                    driveStatus = driveSyncOkMsg
                    platform.toast(driveSyncOkMsg)
                },
                onFailure = { e ->
                    when (e) {
                        is CancellationException -> Unit
                        is PassphraseNeeded -> { driveStatus = passphraseNeededMsg; askPassphrase = PassphraseFor.OPENING }
                        is WrongPassphrase -> { driveStatus = passphraseWrongMsg; platform.toast(passphraseWrongMsg, long = true) }
                        else -> fail(e)
                    }
                }
            )
        }
    }

    // Requests a token (asking the person if needed), then runs [onToken].
    fun driveAuthorizeThen(onToken: (String) -> Unit) {
        if (!auth.isConfigured(driveAuthMethod)) {
            driveStatus = driveNotConfiguredMsg
            platform.toast(driveNotConfiguredMsg, long = true)
            return
        }
        scope.launch {
            val token = runCatching { auth.silentToken(driveAuthMethod) ?: signIn() }
            token.fold(onSuccess = onToken, onFailure = { e -> if (e !is CancellationException) fail(e) })
        }
    }

    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.settings_drive_title))
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.settings_drive_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                stringResource(if (driveLinked) Res.string.settings_drive_linked else Res.string.settings_drive_not_linked),
                color = if (driveLinked) Accent else SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            val lastSyncText = if (driveLastSync <= 0L) driveNeverSynced else formatDateTime(driveLastSync)
            Text(stringResource(Res.string.settings_drive_last_sync, lastSyncText), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            drivePulledFrom?.let { from ->
                Text(stringResource(Res.string.settings_drive_pulled_from, from), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            }
            if (driveStatus.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(driveStatus, color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
            }

            // Auth method: Play Services (official build) or browser (any build); a choice only where
            // the platform has both.
            if (auth.methods.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(stringResource(Res.string.settings_drive_method), color = LightText, style = com.sahur.app.ui.design.Type.Strong)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    auth.methods.forEach { method ->
                        Row(
                            modifier = Modifier.weight(1f).clickable { driveAuthMethod = method; prefs.authMethod = method },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = driveAuthMethod == method, onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = Accent)
                            )
                            Text(
                                stringResource(if (method == DriveAuth.PLAY) Res.string.settings_drive_method_play else Res.string.settings_drive_method_browser),
                                color = LightText, style = com.sahur.app.ui.design.Type.Micro)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (driveLinked) {
                            auth.unlink()
                            prefs.isLinked = false
                            driveLinked = false
                            driveStatus = ""
                        } else {
                            driveAuthorizeThen { token ->
                                prefs.isLinked = true; driveLinked = true
                                runDriveSync(token)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(if (driveLinked) Res.string.settings_drive_unlink else Res.string.settings_drive_link),
                        color = LightText, style = com.sahur.app.ui.design.Type.Micro)
                }
                Button(
                    onClick = { if (!driveSyncing) driveAuthorizeThen { token -> runDriveSync(token) } },
                    enabled = !driveSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh),
                    modifier = Modifier.weight(1f)
                ) {
                    if (driveSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(Res.string.settings_drive_sync_now), color = LightText, style = com.sahur.app.ui.design.Type.Micro)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.settings_drive_auto), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                    Text(stringResource(Res.string.settings_drive_auto_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                }
                Switch(
                    checked = driveAutoSync,
                    onCheckedChange = { checked -> driveAutoSync = checked; prefs.isAutoSync = checked },
                    colors = null
                )
            }

            // Encryption (5.8.1): optional, and off until the person chooses a passphrase.
            if (driveLinked) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.drive_encrypt), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                        Text(stringResource(Res.string.drive_encrypt_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                    }
                    Switch(
                        checked = driveEncrypted,
                        enabled = !driveSyncing,
                        onCheckedChange = { on ->
                            if (on) askPassphrase = PassphraseFor.ENCRYPTING
                            else driveAuthorizeThen { token -> runDriveSync(token) { stopEncrypting(it) } }
                        },
                        colors = null
                    )
                }
            }
            askPassphrase?.let { purpose ->
                PassphraseDialog(
                    purpose = purpose,
                    onDismiss = { askPassphrase = null },
                    onPassphrase = { phrase ->
                        askPassphrase = null
                        driveAuthorizeThen { token -> runDriveSync(token) { encryptWith(it, phrase) } }
                    },
                    onStartOver = {
                        askPassphrase = null
                        driveAuthorizeThen { token -> runDriveSync(token) { startOver(it) } }
                    }
                )
            }

            // "What gets synced": shows the per-category count of what would be uploaded now,
            // and lets the user force a sync from there.
            Spacer(modifier = Modifier.height(8.dp))
            var showSyncDetails by remember { mutableStateOf(false) }
            Button(
                onClick = { showSyncDetails = true },
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(Res.string.settings_drive_details), color = LightText, style = com.sahur.app.ui.design.Type.Micro) }

            if (showSyncDetails) {
                var cats by remember { mutableStateOf<List<SahurBackup.Category>>(emptyList()) }
                LaunchedEffect(Unit) { cats = withContext(Dispatchers.IO) { SahurBackup.summarize(platform, auth.device) } }
                AlertDialog(
                    onDismissRequest = { showSyncDetails = false },
                    containerColor = DarkSurface,
                    title = { Text(stringResource(Res.string.settings_drive_details), color = LightText) },
                    text = {
                        Column {
                            Text(stringResource(Res.string.settings_drive_details_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                            Spacer(Modifier.height(8.dp))
                            cats.forEach { c ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(labelOf(c.kind)), color = LightText, style = com.sahur.app.ui.design.Type.Meta)
                                    Text(c.count.toString(), color = Accent, style = com.sahur.app.ui.design.Type.Strong)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { showSyncDetails = false; if (!driveSyncing) driveAuthorizeThen { token -> runDriveSync(token) } },
                            enabled = !driveSyncing
                        ) { Text(stringResource(Res.string.settings_drive_sync_now)) }
                    },
                    dismissButton = { TextButton(onClick = { showSyncDetails = false }) { Text(stringResource(Res.string.settings_close), color = SecondaryText) } }
                )
            }
        }
    }
}

private enum class PassphraseFor { ENCRYPTING, OPENING }

@Composable
private fun PassphraseDialog(
    purpose: PassphraseFor,
    onDismiss: () -> Unit,
    onPassphrase: (String) -> Unit,
    onStartOver: () -> Unit,
) {
    var phrase by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var forgotten by remember { mutableStateOf(false) }
    val encrypting = purpose == PassphraseFor.ENCRYPTING
    val problem = when {
        phrase.length < BackupVault.MIN_PASSPHRASE -> Res.string.drive_passphrase_short
        encrypting && phrase != again -> Res.string.drive_passphrase_differs
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = { Text(stringResource(Res.string.drive_encrypt), color = LightText) },
        text = {
            Column {
                Text(
                    stringResource(
                        when {
                            forgotten -> Res.string.drive_start_over_desc
                            encrypting -> Res.string.drive_encrypt_warning
                            else -> Res.string.drive_passphrase_needed
                        }
                    ),
                    color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                if (!forgotten) {
                    PassphraseField(phrase, stringResource(Res.string.drive_passphrase)) { phrase = it }
                    if (encrypting) PassphraseField(again, stringResource(Res.string.drive_passphrase_repeat)) { again = it }
                    if (problem != null && phrase.isNotEmpty()) {
                        Text(stringResource(problem), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (!encrypting) {
                        TextButton(onClick = { forgotten = true }) {
                            Text(stringResource(Res.string.drive_passphrase_forgotten), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (forgotten) {
                TextButton(onClick = onStartOver) { Text(stringResource(Res.string.drive_start_over), color = com.sahur.app.ui.theme.Danger) }
            } else {
                TextButton(onClick = { onPassphrase(phrase) }, enabled = problem == null) {
                    Text(stringResource(Res.string.settings_drive_sync_now), color = if (problem == null) Accent else SecondaryText)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.settings_close), color = SecondaryText) } }
    )
}

@Composable
private fun PassphraseField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = LightText, unfocusedTextColor = LightText,
            focusedBorderColor = Accent, focusedLabelColor = Accent
        ),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

private fun labelOf(kind: SahurBackup.Kind): StringResource = when (kind) {
    SahurBackup.Kind.MAPPINGS -> Res.string.drive_kind_mappings
    SahurBackup.Kind.USER_ALTERNATIVES -> Res.string.drive_kind_user_alternatives
    SahurBackup.Kind.LOCAL_PLAYLISTS -> Res.string.drive_kind_local_playlists
    SahurBackup.Kind.LOCAL_FAVORITES -> Res.string.drive_kind_local_favorites
    SahurBackup.Kind.YTM_FAVORITES -> Res.string.drive_kind_ytm_favorites
    SahurBackup.Kind.YTM_PLAYLISTS -> Res.string.drive_kind_ytm_playlists
    SahurBackup.Kind.YTM_ALBUMS -> Res.string.drive_kind_ytm_albums
    SahurBackup.Kind.YTM_ARTISTS -> Res.string.drive_kind_ytm_artists
    SahurBackup.Kind.METRICS -> Res.string.drive_kind_metrics
    SahurBackup.Kind.PLACES -> Res.string.drive_kind_places
}

/**
 * Silent sync on app open: only if the account is linked, the "auto-sync" toggle is on, and a token
 * is available WITHOUT asking (a stored refresh, a cached consent). If it needs the person, it waits
 * until they tap "Sync now" in Settings. Never shows anything.
 */
@Composable
fun DriveAutoSync(spotifyRepository: SpotifyRepository?, ytmRepository: YtMusicRepository?) {
    val auth = LocalAppServices.current.driveAuth ?: return
    val platform = LocalAppPlatform.current
    LaunchedEffect(Unit) {
        if (DriveSyncPrefs.of(platform).isAutoSync) syncQuietly(platform, auth, spotifyRepository, ytmRepository)
    }
}

/** A sync that asks the person nothing: it happens if it can, and otherwise waits for "Sync now". */
private suspend fun syncQuietly(platform: AppPlatform, auth: DriveAuth, spotifyRepository: SpotifyRepository?, ytmRepository: YtMusicRepository?) {
    val prefs = DriveSyncPrefs.of(platform)
    if (!prefs.isLinked) return
    val method = prefs.authMethod.takeIf { it in auth.methods } ?: auth.methods.first()
    if (!auth.isConfigured(method)) return
    runCatching {
        val token = auth.silentToken(method) ?: return@runCatching
        DriveSync(platform, auth.device, spotifyRepository, ytmRepository).syncNow(token)
    }.onFailure { if (it is CancellationException) throw it else Log.w("DriveAutoSync", "auto-sync failed", it) }
}

/**
 * Keeps "My devices" ([MyDevices]) running with the app, and tells it when the app is in sight. A
 * computer's window counts as open while it exists: it is what the others are most often driven from.
 */
@Composable
fun MyDevicesPresence(spotifyRepository: SpotifyRepository?, ytmRepository: YtMusicRepository?) {
    val services = LocalAppServices.current
    val platform = LocalAppPlatform.current
    val player = com.sahur.app.player.LocalPlayer.current
    LaunchedEffect(player) {
        val auth = services.driveAuth
        MyDevices.start(
            platform, player, services.jamRoom,
            name = auth?.device?.name ?: platform.kind.name.lowercase().replaceFirstChar { it.uppercase() },
            sync = auth?.let { { syncQuietly(platform, it, spotifyRepository, ytmRepository) } },
        )
    }
    if (platform.kind == AppPlatform.Kind.ANDROID || platform.kind == AppPlatform.Kind.IOS) {
        val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        LaunchedEffect(owner) {
            owner.lifecycle.currentStateFlow.collect { MyDevices.setForeground(it.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) }
        }
    }
}

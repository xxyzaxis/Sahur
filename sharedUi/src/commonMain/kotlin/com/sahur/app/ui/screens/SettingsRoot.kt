// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsRoot.kt
package com.sahur.app.ui.screens

import com.sahur.app.ui.resources.*
import com.sahur.app.ui.design.Press
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.DarkSurfaceVariant
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import com.sahur.app.ui.design.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import com.sahur.app.ui.design.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.sahur.app.Screen
import com.sahur.app.ui.AppShell
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.PlatformBackHandler
import com.sahur.app.ui.SettingsSlot
import com.sahur.app.ui.ShellHost
import com.sahur.app.util.AppLinksHosts
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private class Category(val Id: String, val Symbol: androidx.compose.ui.graphics.vector.ImageVector, val Title: org.jetbrains.compose.resources.StringResource, val Detail: org.jetbrains.compose.resources.StringResource)

@Composable
fun SettingsScreen(shell: AppShell, host: ShellHost) {

	val IsWide = com.sahur.app.ui.IsWideWindow()
	val IsWeb = LocalAppPlatform.current.kind == com.sahur.app.ui.AppPlatform.Kind.WEB
	val Edge = com.sahur.app.ui.design.Space.Page
	val Categories = androidx.compose.runtime.remember(IsWide) { listOf(
		Category("appearance", Glyphs.Palette, Res.string.settings_cat_appearance, Res.string.settings_cat_appearance_desc),
		Category("playback", Glyphs.PlayCircle, Res.string.settings_cat_playback, Res.string.set_playback_detail),
		Category("sound", Glyphs.Equalizer, Res.string.set_sound, Res.string.set_sound_detail),
		Category("library", Glyphs.LibraryMusic, Res.string.nav_library, Res.string.set_library_detail),
		Category("sources", Glyphs.Layers, Res.string.set_sources, Res.string.set_sources_detail),
		Category("downloads", Glyphs.Download, Res.string.settings_cat_downloads, Res.string.settings_cat_downloads_desc),
		Category("services", Glyphs.Plug, Res.string.set_services, Res.string.set_services_detail),
		Category("dj", Glyphs.AutoAwesome, Res.string.home_dj, Res.string.set_dj_detail),
		Category("shortcuts", Glyphs.Keyboard, Res.string.set_shortcuts, Res.string.set_shortcuts_detail),
		Category("data", Glyphs.Shield, Res.string.set_data, Res.string.set_data_detail),
		Category("general", Glyphs.Settings, Res.string.settings_cat_general, Res.string.set_general_detail),
		Category("advanced", Glyphs.Build, Res.string.settings_cat_advanced, Res.string.settings_cat_advanced_desc),
	).filter { IsWide || it.Id != "shortcuts" } }

	val Chosen = Categories.firstOrNull { it.Id == host.settingsCategory } ?: if (IsWide) Categories.first() else null
	PlatformBackHandler(enabled = !IsWide && Chosen != null) { host.onSettingsCategory(null) }

	@Composable
	fun Body(Id: String) { when (Id) {
		"appearance" -> AppearanceSection()
		"playback" -> {
			PlaybackSection()
			shell.SettingsSections(SettingsSlot.PLAYBACK, host)
		}
		"sound" -> shell.SettingsSections(SettingsSlot.SOUND, host)
		"library" -> {
			shell.SettingsSections(SettingsSlot.LIBRARY, host)
			LyricsProvidersSection()
		}
		"sources" -> shell.SettingsSections(SettingsSlot.SOURCES, host)
		"downloads" -> {
			shell.SettingsSections(SettingsSlot.DOWNLOADS, host)
			if (!IsWeb) SmartDownloadsSection()
		}
		"services" -> {
			SessionSection(host)
			if (!IsWeb) YtmAccountSection(shell, host.ytmRepo)
			MyDevicesSection()
			if (!IsWeb) ServerLinkSection(host.spotifyRepo)
			shell.SettingsSections(SettingsSlot.SERVICES, host)
		}
		"dj" -> shell.SettingsSections(SettingsSlot.DJ, host)
		"shortcuts" -> ShortcutsSection()
		"data" -> shell.SettingsSections(SettingsSlot.DATA, host)
		"general" -> {
			LanguageSection(shell, host)
			shell.SettingsSections(SettingsSlot.GENERAL, host)
			SahurLinkSection()
		}
		else -> {
			shell.SettingsSections(SettingsSlot.ADVANCED, host)
			AdvancedLinks(
				onMetrics = { host.navigate(Screen.Metrics) }, onMatchEditor = { host.navigate(Screen.MatchEditor) },
				onNanoChat = { host.navigate(Screen.NanoChat) }, onAudioLab = { host.navigate(Screen.AudioLab) },
			)
			Column(Modifier.fillMaxWidth()) { VersionLine(shell) }
			Text(stringResource(Res.string.set_license), color = SecondaryText, style = com.sahur.app.ui.design.Type.Micro, modifier = Modifier.padding(bottom = 24.dp))
		}
	} }

	@Composable
	fun Entry(Item: Category) {

		val IsChosen = Item == Chosen
		androidx.compose.foundation.layout.Row(
			Modifier.fillMaxWidth().then(if (IsWide) Modifier.height(38.dp) else Modifier.height(64.dp)).Press(IsSelected = IsChosen && IsWide) { host.onSettingsCategory(Item.Id) }.padding(horizontal = 12.dp),
			androidx.compose.foundation.layout.Arrangement.spacedBy(if (IsWide) 12.dp else 18.dp), Alignment.CenterVertically,
		) {

			Icon(Item.Symbol, null, tint = if (IsChosen && IsWide) Accent else SecondaryText, modifier = Modifier.size(if (IsWide) 17.dp else 20.dp))
			Column(Modifier.weight(1f)) {

				Text(stringResource(Item.Title), color = if (IsChosen || !IsWide) LightText else SecondaryText, style = com.sahur.app.ui.design.Type.Strong, maxLines = 1)
				if (!IsWide) Text(stringResource(Item.Detail), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

			}

		}

	}

	if (!IsWide && Chosen == null) {
		Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp)) {

			com.sahur.app.ui.pages.BackRow(host.back) { shell.SettingsActions(host) }
			Text(stringResource(Res.string.settings_title), color = LightText, style = com.sahur.app.ui.design.Type.Display, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
			Categories.forEach { Entry(it) }

		}
		return
	}

	val Open = Chosen ?: return
	androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {

		if (IsWide) Column(Modifier.width(212.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 20.dp, bottom = 16.dp), androidx.compose.foundation.layout.Arrangement.spacedBy(1.dp)) {

			Text(stringResource(Res.string.settings_title), color = LightText, style = com.sahur.app.ui.design.Type.Display, modifier = Modifier.padding(start = 12.dp, bottom = 14.dp))
			Categories.forEach { Entry(it) }

		}

		androidx.compose.animation.AnimatedContent(Open, Modifier.weight(1f), contentKey = { it.Id }, transitionSpec = { fadeIn(com.sahur.app.ui.design.Motion.Normal()) togetherWith fadeOut(com.sahur.app.ui.design.Motion.Fast()) }) { Shown ->
			Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Edge, end = Edge, top = if (IsWide) 20.dp else 8.dp, bottom = 32.dp).wrapContentWidth(Alignment.Start).widthIn(max = 760.dp).fillMaxWidth()) {

				if (!IsWide) com.sahur.app.ui.pages.BackRow({ host.onSettingsCategory(null) })
				androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

					Column(Modifier.weight(1f)) {

						Text(stringResource(Shown.Title), color = LightText, style = com.sahur.app.ui.design.Type.Display)
						Text(stringResource(Shown.Detail), color = SecondaryText, style = com.sahur.app.ui.design.Type.Body)

					}
					if (Shown.Id == "advanced") shell.SettingsActions(host)

				}
				Body(Shown.Id)

			}
		}

	}

}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = LightText,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun LanguageSection(shell: AppShell, host: ShellHost) {
    val prefs = LocalAppPlatform.current.prefs()
    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(Res.string.settings_language))
    SectionCard {
        var selectedLang by remember { mutableStateOf(prefs.getString("app_language") ?: "system") }
        val languages = listOf(
            "system" to stringResource(Res.string.settings_lang_system),
            "en" to stringResource(Res.string.settings_lang_en),
            "es" to stringResource(Res.string.settings_lang_es),
            "ja" to stringResource(Res.string.settings_lang_ja),
            "ru" to stringResource(Res.string.settings_lang_ru)
        )
        languages.forEach { (code, name) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedLang = code
                        prefs.putString("app_language", code)
                        shell.applyLanguage(code)
                        host.onLanguageChanged(code)
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedLang == code,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = Accent)
                )
                Spacer(modifier = Modifier.padding(start = 12.dp))
                Text(name, color = LightText, fontSize = 16.sp)
            }
        }
    }
}

// The host shared Spotify links are wrapped in, and whether they are.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SahurLinkSection() {
    val prefs = LocalAppPlatform.current.prefs()
    // null pref (never set) → preselect default. Explicit "" (user cleared it) → blank/fallback.
    var wrapperHost by remember {
        mutableStateOf(prefs.getString("sahur_wrapper_host") ?: AppLinksHosts.DEFAULT_HOST)
    }
    // "Custom…" mode: user typing a free host not in verifiedHosts.
    var wrapperHostCustom by remember {
        mutableStateOf(wrapperHost.isNotBlank() && wrapperHost !in AppLinksHosts.verifiedHosts)
    }
    var wrapperMenuExpanded by remember { mutableStateOf(false) }
    // First run (pref never set): persist the preselected default so behavior matches the UI.
    LaunchedEffect(Unit) {
        if (!prefs.contains("sahur_wrapper_host")) prefs.putString("sahur_wrapper_host", AppLinksHosts.DEFAULT_HOST)
    }
    var shareAsSahur by remember { mutableStateOf(prefs.getBoolean("share_as_sahur_link", false)) }

    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(Res.string.settings_sahur_link))
    SectionCard {
        // Persist helper: blank → empty pref (fallback sahur://); else store trimmed host.
        val persistWrapperHost: (String) -> Unit = { value ->
            wrapperHost = value
            prefs.putString("sahur_wrapper_host", if (value.isBlank()) "" else value.trim())
        }
        val customOption = stringResource(Res.string.settings_wrapper_custom)
        val blankOption = stringResource(Res.string.settings_wrapper_blank)
        val fieldColors = TextFieldDefaults.colors(
            focusedTextColor = LightText,
            unfocusedTextColor = LightText,
            focusedContainerColor = DarkBackground,
            unfocusedContainerColor = DarkBackground
        )
        val selectionLabel = when {
            wrapperHostCustom -> customOption
            wrapperHost.isBlank() -> blankOption
            else -> wrapperHost
        }

        ExposedDropdownMenuBox(
            expanded = wrapperMenuExpanded,
            onExpandedChange = { wrapperMenuExpanded = it }
        ) {
            OutlinedTextField(
                value = selectionLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(Res.string.settings_wrapper_host)) },
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = wrapperMenuExpanded) },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                colors = fieldColors
            )
            DropdownMenu(
                expanded = wrapperMenuExpanded,
                onDismissRequest = { wrapperMenuExpanded = false }
            ) {
                AppLinksHosts.verifiedHosts.forEach { host ->
                    DropdownMenuItem(
                        text = { Text(host) },
                        onClick = {
                            wrapperHostCustom = false
                            wrapperMenuExpanded = false
                            persistWrapperHost(host)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(blankOption) },
                    onClick = {
                        wrapperHostCustom = false
                        wrapperMenuExpanded = false
                        persistWrapperHost("")
                    }
                )
                DropdownMenuItem(
                    text = { Text(customOption) },
                    onClick = {
                        wrapperHostCustom = true
                        wrapperMenuExpanded = false
                        // Keep current value; user edits it in the free-text field below.
                    }
                )
            }
        }

        if (wrapperHostCustom) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = wrapperHost,
                onValueChange = { persistWrapperHost(it) },
                label = { Text(customOption) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(stringResource(Res.string.settings_wrapper_host_desc), color = SecondaryText, fontSize = 12.sp)

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(stringResource(Res.string.settings_share_as_sahur), color = LightText, fontSize = 14.sp)
                Text(stringResource(Res.string.settings_share_as_sahur_desc), color = SecondaryText, fontSize = 12.sp)
            }
            Switch(
                checked = shareAsSahur,
                onCheckedChange = { checked ->
                    shareAsSahur = checked
                    prefs.putBoolean("share_as_sahur_link", checked)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Accent
                )
            )
        }
    }
}

@Composable
private fun SessionSection(host: ShellHost) {
    val coroutineScope = rememberCoroutineScope()
    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(Res.string.settings_session))
    if (host.isSignedIn) {
        Button(
            onClick = {
                coroutineScope.launch {
                    host.spotifyRepo.logout()
                    // The rest of the app keeps working; only what needs the account goes.
                    host.signedOut()
                    host.back()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
            modifier = Modifier.fillMaxWidth(),
            shape = AppShape(12.dp)
        ) {
            Text(stringResource(Res.string.settings_logout), color = LightText, fontWeight = FontWeight.Bold)
        }
        SpotifyKeepUpSection(host.spotifyRepo)
    } else {
        Button(
            onClick = host.signIn,
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
            modifier = Modifier.fillMaxWidth(),
            shape = AppShape(12.dp)
        ) {
            Text(stringResource(Res.string.spotify_sign_in), color = LightText, fontWeight = FontWeight.Bold)
        }
    }
}

// Easter egg (level 1): tap the version 7 times to reveal an animated crab. Tap it 9 more times to
// trigger the nested egg (level 2), which opens standle.net in the app's language (the platform's
// page: over the app on Android, the browser on the desktop).
@Composable
private fun ColumnScope.VersionLine(shell: AppShell) {
    val platform = LocalAppPlatform.current
    var eggTaps by remember { mutableIntStateOf(0) }
    var showEgg by remember { mutableStateOf(false) }
    var showJojo by remember { mutableStateOf(false) }
    var showWeb by remember { mutableStateOf(false) }
    var oraCount by remember { mutableIntStateOf(0) }
    // Resolved here, in the screen's composition, so the dialogs show the app's language.
    val eggTitle = stringResource(Res.string.egg_found_title)
    val eggMsg = stringResource(Res.string.egg_found_msg)
    val eggJojoMsg = stringResource(Res.string.egg_jojo_msg)
    val webLang = androidx.compose.ui.text.intl.Locale.current.language.let {
        when { it.startsWith("es") -> "es"; it.startsWith("ja") -> "ja"; else -> "en" }
    }

    Spacer(modifier = Modifier.height(24.dp))
    Text(
        "Сахур ${platform.appVersion} 🦀",
        color = SecondaryText, fontSize = 12.sp,
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            // No ripple: the default highlight looked poor over the text.
            .noRippleClickable { eggTaps++; if (eggTaps >= 7) { eggTaps = 0; oraCount = 0; showEgg = true } }
            .padding(vertical = 10.dp)
    )

    if (showEgg) {
        JojoOraOra(
            title = eggTitle,
            msg = eggMsg,
            oraCount = oraCount,
            onOra = { oraCount++; if (oraCount >= 9) { showEgg = false; showJojo = true } },
            onClose = { showEgg = false }
        )
    }

    if (showJojo) {
        JojoTimeStop(
            message = eggJojoMsg,
            onContinue = { showJojo = false; showWeb = true },
            onDismiss = { showJojo = false }
        )
    }

    if (showWeb) {
        shell.EasterEggPage("https://standle.net/$webLang", onClose = { showWeb = false })
    }
}

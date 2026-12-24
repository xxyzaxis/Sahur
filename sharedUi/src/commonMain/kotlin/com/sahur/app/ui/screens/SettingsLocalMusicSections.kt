// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsLocalMusicSections.kt
package com.sahur.app.ui.screens

import androidx.compose.runtime.LaunchedEffect
import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.resources.local_find
import com.sahur.app.ui.resources.common_searching
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import com.sahur.app.ui.design.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.bridge.ArtistSeparators
import com.sahur.app.bridge.SpotifyRepository
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.folderLabel
import com.sahur.app.ui.rememberPickFolder
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.enable_ytm_music
import com.sahur.app.ui.resources.enable_ytm_music_desc
import com.sahur.app.ui.resources.settings_add_folder
import com.sahur.app.ui.resources.settings_added_folders
import com.sahur.app.ui.resources.settings_artist_separators
import com.sahur.app.ui.resources.settings_artist_separators_desc
import com.sahur.app.ui.resources.settings_download_dir
import com.sahur.app.ui.resources.settings_enable_local_music
import com.sahur.app.ui.resources.settings_enable_local_music_desc
import com.sahur.app.ui.resources.settings_excluded_folders
import com.sahur.app.ui.resources.settings_local_covers_fullres
import com.sahur.app.ui.resources.settings_local_covers_fullres_desc
import com.sahur.app.ui.resources.settings_local_music
import com.sahur.app.ui.resources.settings_match_local_first
import com.sahur.app.ui.resources.settings_match_local_first_desc
import com.sahur.app.ui.resources.settings_min_duration
import com.sahur.app.ui.resources.settings_min_duration_desc
import com.sahur.app.ui.resources.settings_min_duration_off
import com.sahur.app.ui.resources.settings_no_dir_configured
import com.sahur.app.ui.resources.settings_no_folder_configured
import com.sahur.app.ui.resources.settings_remove
import com.sahur.app.ui.resources.settings_restore_folder
import com.sahur.app.ui.resources.settings_select_folder
import com.sahur.app.ui.resources.settings_ytm_scraper
import com.sahur.app.ui.resources.settings_ytm_scraper_off
import com.sahur.app.ui.resources.settings_ytm_scraper_on
import org.jetbrains.compose.resources.stringResource

// Local music (in "Audio and backends"): enable, match local first, high-res cover art, YouTube
// Music, use scraper, and added folders. Self-contained (its own state and picker). The folders are
// tree URIs on Android and paths on the desktop (rememberPickFolder), under the same key.
@Composable
fun LocalMusicSection() {
    val platform = LocalAppPlatform.current
    val prefs = platform.prefs()
    val green = Accent
    var enableLocalMusic by remember { mutableStateOf(prefs.getBoolean("enable_local_music", true)) }
    var matchLocalFirst by remember { mutableStateOf(prefs.getBoolean("settings_match_local_first", true)) }
    var coversFullRes by remember { mutableStateOf(prefs.getBoolean("settings_local_covers_full_res", true)) }
    var enableYtmMusic by remember { mutableStateOf(prefs.getBoolean("enable_ytm_music", true)) }
    var ytmScraper by remember { mutableStateOf((prefs.getString("ytm_search_mode") ?: "api") == "scraper") }
    var localMusicDirs by remember { mutableStateOf(platform.MusicFolders()) }
    var excludedFolders by remember { mutableStateOf(prefs.getStringSet(SpotifyRepository.LOCAL_EXCLUDED_FOLDERS, emptySet())) }
    var minDurationS by remember { mutableIntStateOf(prefs.getInt(SpotifyRepository.LOCAL_MIN_DURATION_S, 30)) }
    var separators by remember { mutableStateOf(prefs.getString(ArtistSeparators.PREF) ?: ArtistSeparators.DEFAULT) }
    val addDir = rememberPickFolder(write = false) { dir ->
        if (dir != null) {
            val newSet = localMusicDirs.toMutableSet().apply { add(dir) }
            localMusicDirs = newSet
            prefs.putStringSet("local_music_directories", newSet)
			SpotifyRepository.instance?.scanLocalMusic()
        }
    }

    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.settings_local_music))
    FlatCard(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SettingSwitchRow(stringResource(Res.string.settings_enable_local_music), stringResource(Res.string.settings_enable_local_music_desc), enableLocalMusic) {
                enableLocalMusic = it; prefs.putBoolean("enable_local_music", it)
            }
            if (enableLocalMusic) {
                Spacer(Modifier.height(16.dp))
                SettingSwitchRow(stringResource(Res.string.settings_match_local_first), stringResource(Res.string.settings_match_local_first_desc), matchLocalFirst) {
                    matchLocalFirst = it; prefs.putBoolean("settings_match_local_first", it)
                }
                Spacer(Modifier.height(16.dp))
                SettingSwitchRow(stringResource(Res.string.settings_local_covers_fullres), stringResource(Res.string.settings_local_covers_fullres_desc), coversFullRes) {
                    coversFullRes = it; prefs.putBoolean("settings_local_covers_full_res", it)
                }
                Spacer(Modifier.height(16.dp))
                SettingSwitchRow(stringResource(Res.string.enable_ytm_music), stringResource(Res.string.enable_ytm_music_desc), enableYtmMusic) {
                    enableYtmMusic = it; prefs.putBoolean("enable_ytm_music", it)
                }
                Spacer(Modifier.height(16.dp))
                SettingSwitchRow(
                    stringResource(Res.string.settings_ytm_scraper),
                    if (ytmScraper) stringResource(Res.string.settings_ytm_scraper_on) else stringResource(Res.string.settings_ytm_scraper_off),
                    ytmScraper
                ) {
                    ytmScraper = it; prefs.putString("ytm_search_mode", if (it) "scraper" else "api")
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(Res.string.settings_added_folders), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                Spacer(Modifier.height(4.dp))
                if (localMusicDirs.isEmpty()) {
                    Text(stringResource(Res.string.settings_no_folder_configured), color = SecondaryText, style = com.sahur.app.ui.design.Type.Body)
                } else {
                    localMusicDirs.forEach { dir ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(folderLabel(dir), color = LightText, style = com.sahur.app.ui.design.Type.Body, modifier = Modifier.weight(1f))
                            Text(stringResource(Res.string.settings_remove), color = com.sahur.app.ui.theme.Danger, style = com.sahur.app.ui.design.Type.Micro, modifier = Modifier.clickable {
                                val newSet = localMusicDirs.toMutableSet().apply { remove(dir) }
                                localMusicDirs = newSet
                                prefs.putStringSet("local_music_directories", newSet)
                            }.padding(8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = addDir, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh)) {
                    Text(stringResource(Res.string.settings_add_folder), color = LightText)
                }
                if (excludedFolders.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(Res.string.settings_excluded_folders), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                    excludedFolders.sorted().forEach { path ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(path.removePrefix("/storage/emulated/0"), color = LightText, style = com.sahur.app.ui.design.Type.Body, modifier = Modifier.weight(1f))
                            Text(stringResource(Res.string.settings_restore_folder), color = green, style = com.sahur.app.ui.design.Type.Micro, modifier = Modifier.clickable {
                                val newSet = excludedFolders - path
                                excludedFolders = newSet
                                prefs.putStringSet(SpotifyRepository.LOCAL_EXCLUDED_FOLDERS, newSet)
                                SpotifyRepository.instance?.scanLocalMusic()
                            }.padding(8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
				if (platform.kind == com.sahur.app.ui.AppPlatform.Kind.DESKTOP) com.sahur.app.ui.design.ActionButton(stringResource(if (SpotifyRepository.instance?.isScanningLocalTracks == true) Res.string.common_searching else Res.string.local_find), IsEnabled = SpotifyRepository.instance?.isScanningLocalTracks != true, Symbol = Glyphs.Search) { SpotifyRepository.instance?.findLocalMusic() }
				LaunchedEffect(SpotifyRepository.instance?.isScanningLocalTracks) { localMusicDirs = platform.MusicFolders() }
				Spacer(Modifier.height(16.dp))
                Text(stringResource(Res.string.settings_min_duration), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                Text(stringResource(Res.string.settings_min_duration_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(0, 10, 30, 60).forEach { s ->
                        FilterChip(
                            selected = minDurationS == s,
                            onClick = {
                                minDurationS = s
                                prefs.putInt(SpotifyRepository.LOCAL_MIN_DURATION_S, s)
                                SpotifyRepository.instance?.scanLocalMusic()
                            },
                            label = { Text(if (s == 0) stringResource(Res.string.settings_min_duration_off) else "$s s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = green, selectedLabelColor = OnAccent
                            )
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(Res.string.settings_artist_separators), color = LightText, style = com.sahur.app.ui.design.Type.Body)
                Text(stringResource(Res.string.settings_artist_separators_desc), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    ArtistSeparators.CHOICES.forEach { c ->
                        FilterChip(
                            selected = c in separators,
                            onClick = {
                                separators = if (c in separators) separators.replace(c.toString(), "") else separators + c
                                prefs.putString(ArtistSeparators.PREF, separators)
                                SpotifyRepository.instance?.scanLocalMusic()
                            },
                            label = { Text(c.toString()) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = green, selectedLabelColor = OnAccent
                            )
                        )
                    }
                }
            }
        }
    }
}

// The standard downloads folder (in the Downloads category): a tree URI on Android, a path on the
// desktop, under the same key. [extra] is what a platform adds below the button (Android: MP3).
@Composable
fun DownloadFolderSection(extra: @Composable () -> Unit = {}) {
    val prefs = LocalAppPlatform.current.prefs()
    val green = Accent
    var downloadDir by remember { mutableStateOf(prefs.getString("download_directory")) }
    val picker = rememberPickFolder(write = true) { dir ->
        if (dir != null) {
            downloadDir = dir
            prefs.putString("download_directory", dir)
        }
    }
    com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.settings_download_dir))
    FlatCard(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val dir = downloadDir
            Text(
                if (dir != null) folderLabel(dir) else stringResource(Res.string.settings_no_dir_configured),
                color = SecondaryText, style = com.sahur.app.ui.design.Type.Body)
            Spacer(Modifier.height(8.dp))
            Button(onClick = picker, colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh)) {
                Text(stringResource(Res.string.settings_select_folder), color = LightText)
            }
            extra()
        }
    }
}

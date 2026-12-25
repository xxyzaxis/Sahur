package com.sahur.app.ui.screens

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import com.sahur.app.audio.CustomDownloads
import com.sahur.app.audio.CustomFormat
import com.sahur.app.audio.CustomProbe
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.formatMinSec
import com.sahur.app.ui.rememberPickFolder
import com.sahur.app.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.sahur.app.ui.design.OutlinedButton
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import com.sahur.app.ui.design.Text
import com.sahur.app.ui.design.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.design.AsyncImage
import kotlinx.coroutines.launch

private val GREENC: androidx.compose.ui.graphics.Color get() = Accent
private val BGC: androidx.compose.ui.graphics.Color get() = DarkBackground
private val CARDC: androidx.compose.ui.graphics.Color get() = DarkSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDownloadScreen(downloads: CustomDownloads, onBack: () -> Unit) {
    val platform = LocalAppPlatform.current
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var probe by remember { mutableStateOf<CustomProbe?>(null) }
    var status by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf(downloads.folder()) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }

    val doneFmt = Res.string.cd_done
    val errFmt = Res.string.cd_error
    val emptyFormats = stringResource(Res.string.cd_empty_formats)

    val folderPicker = rememberPickFolder(write = true) { picked ->
        if (picked != null) {
            downloads.setFolder(picked)
            folder = picked
        }
    }

    fun analyze() {
        if (url.isBlank() || probing) return
        probing = true; probe = null; status = ""
        scope.launch {
            val result = downloads.probe(url)
            probing = false
            result.onSuccess { p ->
                probe = p
                if (p.video.isEmpty() && p.audio.isEmpty()) status = emptyFormats
            }.onFailure { e -> status = com.sahur.app.ui.appString(errFmt, e.message ?: "error") }
        }
    }

    fun startDownload(f: CustomFormat) {
        if (downloadingId != null) return
        if (folder.isBlank()) { folderPicker(); return }
        downloadingId = f.id; progress = 0; status = ""
        val base = probe?.title ?: "download"
        scope.launch {
            val result = downloads.download(url, f.id, f.isAudio, folder, base) { p ->
                // Callback arrives on yt-dlp's thread; publish progress on the main thread.
                scope.launch { progress = p }
            }
            downloadingId = null
            result.onSuccess { name ->
                val done = com.sahur.app.ui.appString(doneFmt, name)
                status = done
                platform.toast(done)
            }.onFailure { e -> status = com.sahur.app.ui.appString(errFmt, e.message ?: "error") }
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                title = { Text(stringResource(Res.string.cd_title), color = LightText, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Glyphs.ArrowBack, null, tint = LightText) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = com.sahur.app.ui.design.Space.Page, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
			item {
				Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {

					com.sahur.app.ui.design.Field(url, stringResource(Res.string.cd_url_hint), Modifier.weight(1f), Glyphs.Link, Tall = 44.dp, OnSubmit = { if (!probing && url.isNotBlank()) analyze() }) { url = it }
					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.cd_analyze), IsPrimary = true, IsEnabled = !probing && url.isNotBlank()) { analyze() }

				}
			}
			item {
				Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {

					com.sahur.app.ui.design.ActionButton(stringResource(Res.string.cd_pick_folder), Symbol = Glyphs.Folder) { folderPicker() }
					Text(if (folder.isBlank()) stringResource(Res.string.cd_no_folder) else downloads.folderLabel(folder), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, maxLines = 1, modifier = Modifier.weight(1f))

				}
			}

            if (probing) {
                item { Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = GREENC) } }
            }
            if (status.isNotBlank()) {
                item { Text(status, color = LightText, style = com.sahur.app.ui.design.Type.Meta) }
            }

            probe?.let { p ->
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!p.thumbnail.isNullOrBlank()) {
                            AsyncImage(
                                model = p.thumbnail, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(AppShape(6.dp)).background(CARDC)
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(p.title, color = LightText, style = com.sahur.app.ui.design.Type.Strong, maxLines = 2)
                            if (p.durationSec > 0) {
                                val m = p.durationSec / 60L; val s = p.durationSec % 60L
                                Text(formatMinSec(m, s), color = SecondaryText, style = com.sahur.app.ui.design.Type.Micro)
                            }
                        }
                    }
                }

                if (p.video.isNotEmpty()) {
                    item { SectionHdr(stringResource(Res.string.cd_video)) }
                    items(p.video.size) { i -> FormatRow(p.video[i], downloadingId, progress) { startDownload(p.video[i]) } }
                }
                if (p.audio.isNotEmpty()) {
                    item { SectionHdr(stringResource(Res.string.cd_audio)) }
                    items(p.audio.size) { i -> FormatRow(p.audio[i], downloadingId, progress) { startDownload(p.audio[i]) } }
                }
            }
        }
    }
}

@Composable
private fun SectionHdr(text: String) = com.sahur.app.ui.design.SectionHeading(text)

@Composable
private fun FormatRow(f: CustomFormat, downloadingId: String?, progress: Int, onClick: () -> Unit) {
    val busy = downloadingId != null
    val thisBusy = downloadingId == f.id
    Card(
        colors = CardDefaults.cardColors(containerColor = CARDC),
        shape = AppShape(10.dp),
        modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onClick() }
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.label(), color = LightText, style = com.sahur.app.ui.design.Type.Meta, modifier = Modifier.weight(1f), maxLines = 1)
                if (thisBusy) Text("$progress%", color = GREENC, style = com.sahur.app.ui.design.Type.Micro)
            }
            if (thisBusy) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = GREENC, trackColor = DarkSurfaceHigh
                )
            }
        }
    }
}

/** The custom downloads' card in Settings > Downloads: their folder, and the way to the screen. */
@Composable
fun CustomDownloadSection(downloads: CustomDownloads, onOpen: () -> Unit) {
    var folder by remember { mutableStateOf(downloads.folder()) }
    val picker = rememberPickFolder(write = true) { picked ->
        if (picked != null) {
            downloads.setFolder(picked)
            folder = picked
        }
    }
	com.sahur.app.ui.design.SectionHeading(stringResource(Res.string.settings_custom_download))
	Text(if (folder.isBlank()) stringResource(Res.string.cd_no_folder) else downloads.folderLabel(folder), color = SecondaryText, style = com.sahur.app.ui.design.Type.Meta, maxLines = 1)
	Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {

		com.sahur.app.ui.design.ActionButton(stringResource(Res.string.cd_title), Symbol = com.sahur.app.ui.design.Glyphs.Download, OnClick = onOpen)
		com.sahur.app.ui.design.ActionButton(stringResource(Res.string.cd_pick_folder), Symbol = com.sahur.app.ui.design.Glyphs.Folder, OnClick = picker)

	}

}

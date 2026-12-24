@file:OptIn(ExperimentalMaterial3Api::class)

package com.sahur.app.ui.screens

import com.sahur.app.ui.design.Glyphs
import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.OnAccent
import com.sahur.app.ui.theme.DarkBackground
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.Accent
import com.sahur.app.ui.toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import com.sahur.app.ui.design.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import com.sahur.app.ui.design.IconButton
import com.sahur.app.ui.design.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import com.sahur.app.ui.design.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.resources.*

/** Color for each log level. */
private fun levelColor(level: Char): Color = when (level) {
    'E', 'F' -> Color(0xFFFF5252)
    'W' -> Color(0xFFFFB74D)
    'I' -> Color(0xFF81C784)
    'D' -> Color(0xFF64B5F6)
    else -> SecondaryText // Verbose and unknown levels
}

/**
 * In-app log viewer.
 * Observes [com.sahur.app.util.LogBook.entries]: monospaced, colored by level, with tag/level filters, autoscroll,
 * and actions to share, export (SAF), clear, and dump now.
 */
@Composable
fun LogViewerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = com.sahur.app.ui.LocalAppPlatform.current
    val book = com.sahur.app.ui.LocalAppServices.current.logs
    val logs by book.entries.collectAsState()
    val error by book.error.collectAsState()

    var tagFilter by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf<Char?>(null) } // null = all levels
    var autoScroll by remember { mutableStateOf(true) }
    var showLevelHelp by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Filter by tag (case-insensitive contains) and by level.
    val filtered = remember(logs, tagFilter, levelFilter) {
        logs.filter { e ->
            (tagFilter.isBlank() || e.tag.contains(tagFilter, ignoreCase = true)) &&
                (levelFilter == null || e.level == levelFilter)
        }
    }

    // Export to a .txt file the user picks.
    val exportedMsg = stringResource(Res.string.log_exported)
    val export = com.sahur.app.ui.rememberSaveTextFile("text/plain") { result ->
        result?.onSuccess { platform.toast(exportedMsg) }?.onFailure { platform.toast(it.message ?: "Error") }
    }

    // Autoscroll to the end when new entries arrive.
    LaunchedEffect(filtered.size, autoScroll) {
        if (autoScroll && filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.lastIndex)
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                title = { Text(stringResource(Res.string.log_viewer_title), color = LightText) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Glyphs.ArrowBack, contentDescription = stringResource(Res.string.settings_back), tint = LightText)
                    }
                },
                actions = {
                    // Autoscroll toggle.
                    IconButton(onClick = { autoScroll = !autoScroll }) {
                        Icon(
                            Glyphs.VerticalAlignBottom,
                            contentDescription = stringResource(Res.string.log_autoscroll),
                            tint = if (autoScroll) Accent else SecondaryText
                        )
                    }
                    // Dump now: shares a one-off logcat snapshot.
                    IconButton(onClick = {
                        platform.share(book.dumpNow())
                    }) {
                        Icon(Glyphs.Refresh, contentDescription = stringResource(Res.string.log_dump_now), tint = LightText)
                    }
                    // Share the current buffer.
                    IconButton(onClick = {
                        platform.share(book.exportText())
                    }) {
                        Icon(Glyphs.Share, contentDescription = stringResource(Res.string.log_share), tint = LightText)
                    }
                    // Export to a .txt file.
                    IconButton(onClick = { export("sahur_log.txt") { book.exportText() } }) {
                        Icon(Glyphs.Download, contentDescription = stringResource(Res.string.log_export), tint = LightText)
                    }
                    // Clear the buffer.
                    IconButton(onClick = { book.clear() }) {
                        Icon(Glyphs.Delete, contentDescription = stringResource(Res.string.log_clear), tint = LightText)
                    }
                    // Info: explain log levels
                    IconButton(onClick = { showLevelHelp = !showLevelHelp }) {
                        Icon(
                            Glyphs.Info,
                            contentDescription = stringResource(Res.string.log_level_help),
                            tint = if (showLevelHelp) Accent else LightText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Column(modifier = modifier.fillMaxSize().padding(padding)) {

            // Warn if logcat capture failed to start on this ROM.
            if (error != null) {
                Text(
                    stringResource(Res.string.log_capture_error, error ?: ""),
                    color = Color(0xFFFFB74D),
                    style = com.sahur.app.ui.design.Type.Micro,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
)
            }

            // Tag filter.
            OutlinedTextField(
                value = tagFilter,
                onValueChange = { tagFilter = it },
                label = { Text(stringResource(Res.string.log_filter_tag)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = LightText,
                    unfocusedTextColor = LightText,
                    focusedContainerColor = DarkSurface,
                    unfocusedContainerColor = DarkSurface
                )
            )

            // Level filter (chips).
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val levels = listOf(null, 'V', 'D', 'I', 'W', 'E')
                levels.forEach { lvl ->
                    val label = lvl?.toString() ?: stringResource(Res.string.log_level_all)
                    FilterChip(
                        selected = levelFilter == lvl,
                        onClick = { levelFilter = lvl },
                        label = { Text(label, style = com.sahur.app.ui.design.Type.Micro) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent,
                            labelColor = SecondaryText,
                            selectedLabelColor = OnAccent
                        )
                    )
                }
            }

            // Level help legend (toggled by the info button in the top bar).
            if (showLevelHelp) {
                val legendColor = SecondaryText
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(Res.string.logs_levels),
                        color = legendColor, style = com.sahur.app.ui.design.Type.Micro, fontFamily = FontFamily.Monospace)
                    Text(stringResource(Res.string.logs_levels_hint),
                        color = legendColor.copy(alpha = 0.7f), style = com.sahur.app.ui.design.Type.Micro, fontFamily = FontFamily.Monospace)
                }
            }

            // Entry list (monospaced, colored by level).
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
            ) {
                items(filtered) { e ->
                    Text(
                        text = e.raw,
                        color = levelColor(e.level),
                        fontFamily = FontFamily.Monospace,
                        style = com.sahur.app.ui.design.Type.Micro,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
)
                }
            }
        }
    }
}

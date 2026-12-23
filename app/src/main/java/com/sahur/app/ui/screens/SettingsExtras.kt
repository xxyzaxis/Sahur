@file:Suppress("SpellCheckingInspection")
@file:SuppressLint("UseKtx")

package com.sahur.app.ui.screens

import com.sahur.app.ui.theme.LightText
import com.sahur.app.ui.theme.SecondaryText
import com.sahur.app.ui.theme.DarkSurfaceVariant
import com.sahur.app.ui.theme.AppShape
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.DarkSurfaceHigh
import com.sahur.app.ui.theme.Accent
import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import com.sahur.app.ui.design.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.sahur.app.R
import com.sahur.app.bridge.YtMusicRepository

// SettingsExtras.kt -- extraido de SettingsScreen.kt en la 3.5.
//
// Android Auto, el inspector de hashes de Spotify y el mapa de viajes.
//
// SettingsScreen.kt eran 3 796 lineas, de las que 1 875 estaban dentro de una sola funcion. Este
// corte se lleva los ayudantes de nivel superior, que son la mitad mecanica: cada uno es una
// seccion independiente de la pantalla y ninguno comparte estado con los demas. Lo que queda en
// SettingsScreen.kt es el composable grande, que es otra conversacion.
//
// Las funciones movidas pasaron de private a internal: en Kotlin un private de nivel superior
// es privado *del fichero*, asi que moverlas sin mas las habria hecho invisibles para la pantalla
// que las llama.

@Composable
internal fun AndroidAutoPreviewSection(context: Context) {
    val prefs = remember { context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("debug_auto_preview", false)) }
    val ytmRepo = remember { YtMusicRepository(context.filesDir) }
    var path by remember { mutableStateOf(listOf("root")) }

    Spacer(modifier = Modifier.height(24.dp))
    Text(stringResource(R.string.settings_debug), color = LightText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
    Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), shape = AppShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(stringResource(R.string.settings_auto_preview), color = LightText, fontSize = 14.sp)
                    Text(stringResource(R.string.settings_auto_preview_hint), color = SecondaryText, fontSize = 12.sp)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it; prefs.edit { putBoolean("debug_auto_preview", it) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Accent))
            }
            if (enabled) {
                Spacer(Modifier.height(12.dp))
                // Async load (as in the car): also resolves Spotify playlists and albums.
                var nodes by remember { mutableStateOf<List<com.sahur.app.player.AndroidAutoBrowse.Node>>(emptyList()) }
                var loadingNodes by remember { mutableStateOf(false) }
                LaunchedEffect(path) {
                    loadingNodes = true
                    nodes = com.sahur.app.player.AndroidAutoBrowse.childrenAsync(context, path.last(), ytmRepo)
                    loadingNodes = false
                }
                if (path.size > 1) {
                    Text("← " + stringResource(R.string.settings_back), color = Accent, fontSize = 13.sp,
                        modifier = Modifier.clickable { path = path.dropLast(1) }.padding(vertical = 6.dp))
                }
                if (loadingNodes && nodes.isEmpty()) {
                    CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp).padding(vertical = 4.dp))
                } else if (nodes.isEmpty()) {
                    Text(stringResource(R.string.settings_auto_preview_empty), color = SecondaryText, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                } else nodes.take(60).forEach { node ->
                    val art = node.imageUrl ?: node.track?.album?.images?.firstOrNull()?.url
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .let { m -> if (node.browsable) m.clickable { path = path + node.id } else m }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cover art (as it would appear in the car); falls back to a ▸/♪ icon.
                        Box(
                            modifier = Modifier.size(40.dp).clip(AppShape(6.dp)).background(DarkSurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!art.isNullOrBlank()) {
                                coil3.compose.AsyncImage(
                                    model = art, contentDescription = null,
                                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(if (node.browsable) "▸" else "♪", color = SecondaryText, fontSize = 16.sp)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(node.title, color = LightText, fontSize = 14.sp, maxLines = 1)
                            if (node.subtitle.isNotBlank()) Text(node.subtitle, color = SecondaryText, fontSize = 12.sp, maxLines = 1)
                        }
                        if (node.browsable) Text("›", color = SecondaryText, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TravelMapSection(context: Context) {
    val prefs = remember { context.getSharedPreferences("sahur_settings", Context.MODE_PRIVATE) }
    var mapTilerKey by remember {
        mutableStateOf(
            prefs.getString(com.sahur.app.travel.TravelSettings.KEY_MAPTILER_KEY, "") ?: ""
        )
    }
    val green = Accent

    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = stringResource(R.string.travel_title),
        color = green, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.travel_maptiler_key),
                color = LightText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.travel_maptiler_key_desc),
                color = SecondaryText, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mapTilerKey,
                onValueChange = {
                    mapTilerKey = it.trim()
                    prefs.edit { putString(com.sahur.app.travel.TravelSettings.KEY_MAPTILER_KEY, mapTilerKey) }
                },
                singleLine = true,
                placeholder = { Text("abcDEF123456", color = DarkSurfaceVariant, fontSize = 13.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = LightText, unfocusedTextColor = LightText,
                    focusedContainerColor = DarkSurfaceHigh, unfocusedContainerColor = DarkSurfaceHigh,
                    focusedIndicatorColor = green, focusedLabelColor = green, cursorColor = green
                )
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(if (mapTilerKey.isBlank()) R.string.travel_maptiler_key_off else R.string.travel_maptiler_key_on),
                color = SecondaryText, fontSize = 11.sp
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.travel_google_key),
                color = LightText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.travel_google_key_desc),
                color = SecondaryText, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            var googleKey by remember {
                mutableStateOf(
                    prefs.getString(com.sahur.app.travel.TravelSettings.KEY_GEOCODING_API_KEY, "") ?: ""
                )
            }
            OutlinedTextField(
                value = googleKey,
                onValueChange = {
                    googleKey = it.trim()
                    prefs.edit { putString(com.sahur.app.travel.TravelSettings.KEY_GEOCODING_API_KEY, googleKey) }
                },
                singleLine = true,
                placeholder = { Text("AIzaSy...", color = DarkSurfaceVariant, fontSize = 13.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = LightText, unfocusedTextColor = LightText,
                    focusedContainerColor = DarkSurfaceHigh, unfocusedContainerColor = DarkSurfaceHigh,
                    focusedIndicatorColor = green, focusedLabelColor = green, cursorColor = green
                )
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (googleKey.isBlank())
                    stringResource(R.string.travel_google_key_off)
                else
                    stringResource(R.string.travel_google_key_on),
                color = SecondaryText, fontSize = 11.sp
            )
        }
    }
}


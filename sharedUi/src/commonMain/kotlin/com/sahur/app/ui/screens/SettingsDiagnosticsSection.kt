// sharedUi/src/commonMain/kotlin/com/sahur/app/ui/screens/SettingsDiagnosticsSection.kt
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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sahur.app.ui.design.Button
import androidx.compose.material3.ButtonDefaults
import com.sahur.app.ui.design.FlatCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.desktop_logs_desc
import com.sahur.app.ui.resources.settings_diagnostics
import com.sahur.app.ui.resources.settings_view_logs
import org.jetbrains.compose.resources.stringResource

/**
 * Diagnostics section (log viewer) in Settings' Advanced slot.
 * Shows what Sahur has logged in memory and offers a button to open [com.sahur.app.Navigation.Screen.LogViewer].
 */
@Composable
fun DiagnosticsSection(onViewLogs: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text(
        stringResource(Res.string.settings_diagnostics),
        color = LightText,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    FlatCard(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = AppShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(Res.string.desktop_logs_desc), color = SecondaryText, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onViewLogs,
                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.settings_view_logs), color = LightText)
            }
        }
    }
}

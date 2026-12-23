package com.sahur.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.sahur.app.ui.LocalAppPlatform

@Composable
fun SahurTheme(content: @Composable () -> Unit) {

	val Platform = LocalAppPlatform.current
	remember(Platform) { Appearance.Load(Platform.prefs()) }

	val Base = LocalDensity.current
	val Scale = Appearance.InterfaceScale
	val Palette = Appearance.CurrentPalette
	val Main = Accent

	val Colors = remember(Palette, Main) {
		darkColorScheme(
			primary = Main,
			secondary = Main,
			tertiary = Main,
			secondaryContainer = Main.copy(alpha = .2f),
			onSecondaryContainer = Color(0xFFEEF0F3),
			background = Palette.Background,
			surface = Palette.Surface,
			surfaceVariant = Palette.SurfaceHighest,
			surfaceContainerLowest = Palette.Background,
			surfaceContainerLow = Palette.Surface,
			surfaceContainer = Palette.Surface,
			surfaceContainerHigh = Palette.SurfaceHigh,
			surfaceContainerHighest = Palette.SurfaceHighest,
			outline = Palette.SurfaceHighest,
			outlineVariant = Palette.SurfaceHigh,
			onPrimary = Color(0xFF101216),
			onSecondary = Color(0xFF101216),
			onTertiary = Color(0xFF101216),
			onBackground = Color(0xFFEEF0F3),
			onSurface = Color(0xFFEEF0F3),
			onSurfaceVariant = Color(0xFF9BA2AE),
		)
	}

	CompositionLocalProvider(LocalDensity provides Density(Base.density * Scale, Base.fontScale)) {
		MaterialTheme(colorScheme = Colors, typography = appTypography(), content = content)
	}

}

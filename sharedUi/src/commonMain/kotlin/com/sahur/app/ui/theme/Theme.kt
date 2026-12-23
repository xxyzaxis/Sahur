package com.sahur.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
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

	val Sofia = AppFamily()
	val Family = when (Appearance.FontChoice) {
		"system" -> androidx.compose.ui.text.font.FontFamily.Default
		"serif" -> androidx.compose.ui.text.font.FontFamily.Serif
		"mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
		else -> Sofia
	}
	val SystemDark = isSystemInDarkTheme()
	androidx.compose.runtime.SideEffect { Appearance.IsSystemDark = SystemDark }

	val Colors = remember(Palette, Main) {
		darkColorScheme(
			primary = Main,
			secondary = Main,
			tertiary = Main,
			secondaryContainer = Main.copy(alpha = .2f),
			onSecondaryContainer = Palette.Text,
			background = Palette.Background,
			surface = Palette.Surface,
			surfaceVariant = Palette.SurfaceHighest,
			surfaceContainerLowest = Palette.Background,
			surfaceContainerLow = Palette.Surface,
			surfaceContainer = Palette.Surface,
			surfaceContainerHigh = Palette.SurfaceHigh,
			surfaceContainerHighest = Palette.SurfaceHighest,
			outline = Palette.TextFaint,
			outlineVariant = Palette.SurfaceHigh,
			onPrimary = Appearance.OnAccentColor,
			onSecondary = Appearance.OnAccentColor,
			onTertiary = Appearance.OnAccentColor,
			onBackground = Palette.Text,
			onSurface = Palette.Text,
			onSurfaceVariant = Palette.TextMuted,
		)
	}

	CompositionLocalProvider(LocalDensity provides Density(Base.density * Scale, Base.fontScale), com.sahur.app.ui.design.LocalFamily provides Family) {
		MaterialTheme(
			colorScheme = Colors, typography = appTypography(Family), content = content,
			shapes = Shapes(extraSmall = AppShape(8.dp), small = AppShape(8.dp), medium = AppShape(12.dp), large = AppShape(12.dp), extraLarge = AppShape(12.dp)),
		)
	}

}

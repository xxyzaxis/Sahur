package com.sahur.app.ui.theme

import androidx.compose.ui.graphics.Color

val Accent: Color get() = Appearance.AccentColor
val OnAccent: Color get() = Appearance.OnAccentColor
val DarkBackground: Color get() = Appearance.CurrentPalette.Background
val DarkSurface: Color get() = Appearance.CurrentPalette.Surface
val DarkSurfaceHigh: Color get() = Appearance.CurrentPalette.SurfaceHigh
val DarkSurfaceVariant: Color get() = Appearance.CurrentPalette.SurfaceHighest
val LightText: Color get() = Appearance.CurrentPalette.Text
val SecondaryText: Color get() = Appearance.CurrentPalette.TextMuted
val FaintText: Color get() = Appearance.CurrentPalette.TextFaint
val LineColor: Color get() = Appearance.CurrentPalette.Line

val Danger: Color get() = if (Appearance.CurrentPalette.IsLight) Color(0xFFC62A2F) else Color(0xFFF2555A)

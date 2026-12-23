package com.sahur.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import com.sahur.app.platform.KeyValueStore

data class Palette(
	val Id: String,
	val Background: Color,
	val Surface: Color,
	val SurfaceHigh: Color,
	val SurfaceHighest: Color,
)

object Appearance {

	val Palettes: List<Palette> = listOf(
		Palette("graphite", Color(0xFF0F1115), Color(0xFF171A20), Color(0xFF20242C), Color(0xFF2D323D)),
		Palette("black", Color(0xFF000000), Color(0xFF0C0C0E), Color(0xFF17171A), Color(0xFF27272C)),
		Palette("ocean", Color(0xFF0A1219), Color(0xFF111C26), Color(0xFF192836), Color(0xFF26394A)),
		Palette("forest", Color(0xFF0B1311), Color(0xFF121D1A), Color(0xFF1A2925), Color(0xFF283B35)),
		Palette("plum", Color(0xFF130E18), Color(0xFF1D1624), Color(0xFF291F33), Color(0xFF3A2D48)),
		Palette("ember", Color(0xFF15100D), Color(0xFF201814), Color(0xFF2C211B), Color(0xFF3E3028)),
	)
	val Accents: List<Color> = listOf(
		Color(0xFFFF4D57), Color(0xFFFF8A3D), Color(0xFFFFC24B), Color(0xFF9BE15D), Color(0xFF3DDBB4),
		Color(0xFF4CC2FF), Color(0xFF7C9CFF), Color(0xFFB58CFF), Color(0xFFFF7AC6), Color(0xFFEEF0F3),
	)
	val HomeSections: List<String> = listOf("hero", "shortcuts", "continue", "albums", "again", "discover")

	var CurrentPalette by mutableStateOf(Palettes.first())
		private set
	var ChosenAccent by mutableStateOf(Accents.first())
		private set
	var CoverAccent by mutableStateOf<Color?>(null)
	var IsAccentFromCover by mutableStateOf(true)
		private set
	var IsAmbient by mutableStateOf(true)
		private set
	var IsAnimated by mutableStateOf(true)
		private set
	var IsSidebarCompact by mutableStateOf(false)
		private set
	var IsPanelOpen by mutableStateOf(true)
		private set
	var CornerScale by mutableStateOf(1f)
		private set
	var InterfaceScale by mutableStateOf(1f)
		private set
	var CardSize by mutableStateOf(168)
		private set
	var ShownSections by mutableStateOf(HomeSections)
		private set
	var IsWindowActive by mutableStateOf(true)

	private var _store: KeyValueStore? = null

	val AccentColor: Color get() = CoverAccent.takeIf { IsAccentFromCover } ?: ChosenAccent
	val IsMoving: Boolean get() = IsAnimated && IsWindowActive

	fun Load(Store: KeyValueStore) {

		_store = Store
		CurrentPalette = Palettes.firstOrNull { it.Id == Store.getString("appearance_palette") } ?: Palettes.first()
		ChosenAccent = Store.getString("appearance_accent")?.toLongOrNull(16)?.let { Color(it) } ?: Accents.first()

		IsAccentFromCover = Store.getBoolean("appearance_accent_cover", true)
		IsAmbient = Store.getBoolean("appearance_ambient", true)
		IsAnimated = Store.getBoolean("appearance_animated", true)
		IsSidebarCompact = Store.getBoolean("appearance_sidebar_compact", false)
		IsPanelOpen = Store.getBoolean("appearance_panel_open", true)

		CornerScale = Store.getFloat("appearance_corners", 1f).coerceIn(0f, 2f)
		InterfaceScale = Store.getFloat("appearance_scale", 1f).coerceIn(.8f, 1.4f)
		CardSize = Store.getInt("appearance_card_size", 168).coerceIn(120, 240)

		val Saved = Store.getString("appearance_home")?.split(',')
		ShownSections = Saved?.filter { it in HomeSections } ?: HomeSections

	}

	fun SetPalette(Value: Palette) {

		CurrentPalette = Value
		_store?.putString("appearance_palette", Value.Id)

	}

	fun SetAccent(Value: Color) {

		ChosenAccent = Value
		SetAccentFromCover(false)
		_store?.putString("appearance_accent", (Value.toArgb().toLong() and 0xFFFFFFFF).toString(16))

	}

	fun SetAccentFromCover(Value: Boolean) {

		IsAccentFromCover = Value
		_store?.putBoolean("appearance_accent_cover", Value)

	}

	fun SetAmbient(Value: Boolean) {

		IsAmbient = Value
		_store?.putBoolean("appearance_ambient", Value)

	}

	fun SetAnimated(Value: Boolean) {

		IsAnimated = Value
		_store?.putBoolean("appearance_animated", Value)

	}

	fun SetSidebarCompact(Value: Boolean) {

		IsSidebarCompact = Value
		_store?.putBoolean("appearance_sidebar_compact", Value)

	}

	fun SetPanelOpen(Value: Boolean) {

		IsPanelOpen = Value
		_store?.putBoolean("appearance_panel_open", Value)

	}

	fun SetCornerScale(Value: Float) {

		CornerScale = Value
		_store?.putFloat("appearance_corners", Value)

	}

	fun SetInterfaceScale(Value: Float) {

		InterfaceScale = Value
		_store?.putFloat("appearance_scale", Value)

	}

	fun SetCardSize(Value: Int) {

		CardSize = Value
		_store?.putInt("appearance_card_size", Value)

	}

	fun SetShownSections(Value: List<String>) {

		ShownSections = Value
		_store?.putString("appearance_home", Value.joinToString(","))

	}

	fun Reset() {

		val Store = _store ?: return
		listOf(
			"appearance_palette", "appearance_accent", "appearance_accent_cover", "appearance_ambient",
			"appearance_animated", "appearance_sidebar_compact", "appearance_panel_open", "appearance_corners",
			"appearance_scale", "appearance_card_size", "appearance_home",
		).forEach { Store.remove(it) }
		Load(Store)

	}

}

fun AppShape(Size: Dp): RoundedCornerShape = RoundedCornerShape(Size * Appearance.CornerScale)

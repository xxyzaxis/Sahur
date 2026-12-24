package com.sahur.app.ui.theme

import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import com.sahur.app.platform.KeyValueStore

data class Palette(
	val Id: String,
	val IsLight: Boolean,
	val Background: Color,
	val Surface: Color,
	val SurfaceHigh: Color,
	val SurfaceHighest: Color,
	val Text: Color,
	val TextMuted: Color,
	val TextFaint: Color,
	val Line: Color,
)

data class Look(val Name: String, val Background: Color, val Surface: Color, val Text: Color, val Accent: Color) {

	val Code: String get() = "SAHUR-" + listOf(Background, Surface, Text, Accent).joinToString("-") { HexOf(it) }

	fun ToPalette(): Palette = Palette(
		"custom", Surface.luminance() > .4f, Background, Surface, lerp(Surface, Text, .065f), lerp(Surface, Text, .15f),
		Text, lerp(Text, Surface, .34f), lerp(Text, Surface, .5f), Text.copy(alpha = .1f),
	)

}

fun HexOf(Value: Color): String = (Value.toArgb().toLong() and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

fun ColorOf(Hex: String): Color? = Hex.trim().removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }

fun LookOf(Name: String, Code: String): Look? {

	val Parts = Code.trim().split('-')
	if (Parts.size != 5 || Parts[0] != "SAHUR") return null
	val Colors = Parts.drop(1).map { ColorOf(it) ?: return null }
	return Look(Name, Colors[0], Colors[1], Colors[2], Colors[3])

}

object Appearance {

	val Dark = Palette(
		"dark", false, Color(0xFF0D0D0E), Color(0xFF141415), Color(0xFF1D1D1F), Color(0xFF2B2B2E),
		Color(0xFFF5F4F2), Color(0xFFA4A29E), Color(0xFF75736F), Color(0x14FFFFFF),
	)
	val Light = Palette(
		"light", true, Color(0xFFF3F3F4), Color(0xFFFFFFFF), Color(0xFFEFEFF1), Color(0xFFDDDDE0),
		Color(0xFF151517), Color(0xFF56565B), Color(0xFF7D7D83), Color(0x17000000),
	)
	val Palettes: List<Palette> = listOf(
		Dark,
		Palette(
			"graphite", false, Color(0xFF17181A), Color(0xFF1E1F22), Color(0xFF292A2E), Color(0xFF383A3F),
			Color(0xFFF4F4F3), Color(0xFFABABA9), Color(0xFF7D7D7C), Color(0x17FFFFFF),
		),
		Palette(
			"black", false, Color(0xFF000000), Color(0xFF000000), Color(0xFF131314), Color(0xFF242426),
			Color(0xFFF6F5F3), Color(0xFFA09E9A), Color(0xFF75736F), Color(0x26FFFFFF),
		),
		Light,
	)
	val Accents: List<Color> = listOf(
		Color(0xFFFF4D57), Color(0xFFFF8A3D), Color(0xFFFFC24B), Color(0xFF9BE15D), Color(0xFF3DDBB4),
		Color(0xFF4CC2FF), Color(0xFF7C9CFF), Color(0xFFB58CFF), Color(0xFFFF7AC6), Color(0xFFEEF0F3),
	)
	val HomeSections: List<String> = listOf("hero", "recent", "playlists", "artists", "albums", "rediscover", "releases", "discover", "liked")

	var PaletteId by mutableStateOf("dark")
		private set
	var IsSystemDark by mutableStateOf(true)
	val CurrentPalette: Palette get() = when (PaletteId) {
		"system" -> if (IsSystemDark) Dark else Light
		"custom" -> _custom_palette
		else -> Palettes.firstOrNull { it.Id == PaletteId } ?: Dark
	}
	var Custom by mutableStateOf(Look("", Dark.Background, Dark.Surface, Dark.Text, Color(0xFFFF4D57)))
		private set
	private val _custom_palette: Palette by derivedStateOf { Custom.ToPalette() }
	var SavedLooks by mutableStateOf(emptyList<Look>())
		private set
	var FontChoice by mutableStateOf("sofia")
		private set
	var RowHeight by mutableStateOf(54)
		private set
	var IsSidebarRight by mutableStateOf(false)
		private set
	var IsPlayerOnTop by mutableStateOf(false)
		private set
	var LibraryView by mutableStateOf("grid")
		private set
	var SongView by mutableStateOf("detailed")
		private set
	var LibraryOrder by mutableStateOf("recent")
		private set
	var HiddenLinks by mutableStateOf(emptySet<String>())
		private set
	var ChosenAccent by mutableStateOf(Accents.first())
		private set
	var CoverAccent by mutableStateOf<Color?>(null)
	var IsAccentFromCover by mutableStateOf(false)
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
	var CardSize by mutableStateOf(176)
		private set
	var ShownSections by mutableStateOf(HomeSections - "liked")
		private set
	var IsWindowActive by mutableStateOf(true)

	private var _store: KeyValueStore? = null

	val AccentColor: Color by derivedStateOf {

		val Base = CoverAccent.takeIf { IsAccentFromCover } ?: ChosenAccent
		var Tone = Base
		var Depth = 0f
		while (CurrentPalette.IsLight && Tone.luminance() > .18f && Depth < 1f) {

			Depth += .04f
			Tone = lerp(Base, Color.Black, Depth)

		}
		Tone

	}
	val OnAccentColor: Color get() = if (AccentColor.luminance() > .24f) Color(0xFF121110) else Color.White
	val IsMoving: Boolean get() = IsAnimated && IsWindowActive

	fun Load(Store: KeyValueStore) {

		_store = Store
		PaletteId = Store.getString("appearance_theme")?.takeIf { Id -> Id == "system" || Id == "custom" || Palettes.any { it.Id == Id } } ?: "dark"
		LibraryView = Store.getString("library_view") ?: "grid"
		SongView = Store.getString("song_view") ?: "detailed"
		LibraryOrder = Store.getString("library_order") ?: "recent"
		HiddenLinks = Store.getStringSet("sidebar_hidden", emptySet())
		ChosenAccent = Store.getString("appearance_accent")?.toLongOrNull(16)?.let { Color(it) } ?: Accents.first()

		SavedLooks = Store.getString("look_saved").orEmpty().lines().mapNotNull { Line -> LookOf(Line.substringAfter('|'), Line.substringBefore('|')) }
		Store.getString("look_custom")?.let { LookOf("", it) }?.let { Custom = it }
		FontChoice = Store.getString("look_font") ?: "sofia"
		RowHeight = Store.getInt("look_rows", 54).coerceIn(40, 72)
		IsSidebarRight = Store.getBoolean("look_sidebar_right", false)
		IsPlayerOnTop = Store.getBoolean("look_player_top", false)

		IsAccentFromCover = Store.getBoolean("appearance_accent_cover", false)
		IsAmbient = Store.getBoolean("appearance_ambient", true)
		IsAnimated = Store.getBoolean("appearance_animated", true)
		IsSidebarCompact = Store.getBoolean("appearance_sidebar_compact", false)
		IsPanelOpen = Store.getBoolean("appearance_panel_open", true)

		CornerScale = Store.getFloat("appearance_corners", 1f).coerceIn(0f, 2f)
		InterfaceScale = Store.getFloat("appearance_scale", 1f).coerceIn(.8f, 1.4f)
		CardSize = Store.getInt("appearance_card_size", 176).coerceIn(120, 240)

		val Saved = Store.getString("home_sections")?.split(',')
		ShownSections = Saved?.filter { it in HomeSections || it.startsWith("list:") } ?: (HomeSections - "liked")

	}

	fun SetPalette(Id: String) {

		PaletteId = Id
		_store?.putString("appearance_theme", Id)

	}

	fun Customize(Change: Look, IsKept: Boolean = true) {

		Custom = Change.copy(Name = "")
		ChosenAccent = Change.Accent
		PaletteId = "custom"
		if (!IsKept) return

		IsAccentFromCover = false
		_store?.putBoolean("appearance_accent_cover", false)
		_store?.putString("look_custom", Change.Code)
		_store?.putString("appearance_theme", "custom")
		_store?.putString("appearance_accent", (Change.Accent.toArgb().toLong() and 0xFFFFFFFF).toString(16))

	}

	fun CurrentLook(): Look = CurrentPalette.run { Look("", Background, Surface, Text, ChosenAccent) }

	fun SaveLook(Value: Look) = StoreLooks(SavedLooks.filter { it.Name != Value.Name } + Value.copy(Name = Value.Name.replace("\n", " ")))

	fun RemoveLook(Value: Look) = StoreLooks(SavedLooks - Value)

	private fun StoreLooks(Value: List<Look>) {

		SavedLooks = Value
		_store?.putString("look_saved", Value.joinToString("\n") { it.Code + "|" + it.Name })

	}

	fun SetFont(Value: String) {

		FontChoice = Value
		_store?.putString("look_font", Value)

	}

	fun SetRowHeight(Value: Int) {

		RowHeight = Value
		_store?.putInt("look_rows", Value)

	}

	fun SetSidebarRight(Value: Boolean) {

		IsSidebarRight = Value
		_store?.putBoolean("look_sidebar_right", Value)

	}

	fun SetPlayerOnTop(Value: Boolean) {

		IsPlayerOnTop = Value
		_store?.putBoolean("look_player_top", Value)

	}

	fun SetLibraryView(Value: String) {

		LibraryView = Value
		_store?.putString("library_view", Value)

	}

	fun SetSongView(Value: String) {

		SongView = Value
		_store?.putString("song_view", Value)

	}

	fun SetLibraryOrder(Value: String) {

		LibraryOrder = Value
		_store?.putString("library_order", Value)

	}

	fun SetLinkShown(Id: String, IsShown: Boolean) {

		HiddenLinks = if (IsShown) HiddenLinks - Id else HiddenLinks + Id
		_store?.putStringSet("sidebar_hidden", HiddenLinks)

	}

	fun SetAccent(Value: Color) {

		ChosenAccent = Value
		SetAccentFromCover(false)
		if (PaletteId == "custom") Customize(Custom.copy(Accent = Value))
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
		_store?.putString("home_sections", Value.joinToString(","))

	}

	fun Reset() {

		val Store = _store ?: return
		listOf(
			"appearance_theme", "appearance_accent", "appearance_accent_cover", "appearance_ambient",
			"appearance_animated", "appearance_sidebar_compact", "appearance_panel_open", "appearance_corners",
			"appearance_scale", "appearance_card_size", "home_sections", "sidebar_hidden", "library_view", "song_view", "library_order",
			"look_custom", "look_font", "look_rows", "look_sidebar_right", "look_player_top",
		).forEach { Store.remove(it) }
		Load(Store)

	}

}

fun AppShape(Size: Dp): RoundedCornerShape = RoundedCornerShape(Size * Appearance.CornerScale)

package com.sahur.app.platform

import java.io.File
import java.nio.file.Files
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DataMoveTest {

	private val _root = Files.createTempDirectory("sahur-move").toFile()
	private val _registry = Preferences.userRoot().node("sahur-test-${System.nanoTime()}")

	@AfterTest
	fun CleanUp() {

		_root.deleteRecursively()
		_registry.removeNode()

	}

	@Test
	fun everythingEndsUpInOneFolderAndNothingIsLost() {

		val Data = File(_root, "AppData/Sahur").apply { mkdirs() }
		File(Data, "history.json").writeText("installed")
		_registry.node("com/sahur/app/sahur_settings").put("theme", "black")

		val Old = File(_root, "Downloads/some folder/Sahur").apply { mkdirs() }
		File(Old, "portable").writeText("")
		File(Old, "data/settings/sahur_settings").mkdirs()
		File(Old, "data/settings/sahur_settings/theme.json").writeText("light")
		File(Old, "data/settings/sahur_settings/font.json").writeText("serif")
		File(Old, "data/history.json").writeText("zip")
		File(Old, "data/instance.lock").writeText("")
		File(Old, "data/player").mkdirs()
		File(Old, "data/player/queue.json").writeText("[1]")

		DataMove.Run(Data, _registry, listOf(File(_root, "Downloads")))

		val Settings = SettingsFile(File(Data, "settings/sahur_settings.json"))
		assertEquals("black", Settings.getString("theme"))
		assertEquals("serif", Settings.getString("font"))
		assertEquals("installed", File(Data, "history.json").readText())
		assertEquals("[1]", File(Data, "player/queue.json").readText())
		assertFalse(File(Data, "instance.lock").exists())
		assertTrue(File(Old, "data/history.json").isFile)

		Settings.putString("theme", "dark")
		Settings.Save()
		DataMove.Run(Data, _registry, listOf(File(_root, "Downloads")))
		assertEquals("dark", SettingsFile(File(Data, "settings/sahur_settings.json")).getString("theme"))

	}

	@Test
	fun aBrokenSettingsFileIsSetAsideInsteadOfCrashing() {

		val Broken = File(_root, "root.json").apply { writeText("{ nope") }
		val Store = SettingsFile(Broken)
		assertEquals(null, Store.getString("theme"))
		assertTrue(File(_root, "root.json.bad").isFile)

		Store.putBoolean("on", true)
		Store.SaveIfWaiting()
		assertTrue(SettingsFile(Broken).getBoolean("on", false))

	}

}

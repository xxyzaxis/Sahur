package com.sahur.app.platform

import java.io.File
import java.util.prefs.Preferences

object DataMove {

	fun Run(Data: File, Registry: Preferences, Places: List<File>) {

		val Settings = File(Data, "settings")
		if (File(Settings, "root.json").isFile) return

		val Stores = HashMap<String, SettingsFile>()
		fun Fill(Name: String, Key: String, Value: String) {

			val Store = Stores.getOrPut(Name) { SettingsFile(File(Settings, "$Name.json")) }
			if (!Store.contains(Key)) Store.putString(Key, Value)

		}

		runCatching {
			if (Registry.nodeExists("com/sahur/app")) {

				val Root = Registry.node("com/sahur/app")
				Root.keys().forEach { Key -> Root.get(Key, null)?.let { Fill("root", Key, it) } }
				Root.childrenNames().forEach { Name ->

					val Node = Root.node(Name)
					Node.keys().forEach { Key -> Node.get(Key, null)?.let { Fill(Name, Key, it) } }

				}

			}
		}.onFailure { Log.w("[DataMove]", "the old settings could not be read: ${it.message}") }

		FindCopies(Places).sortedByDescending { File(it, "player").lastModified() }.forEach { Old ->
			runCatching {

				File(Old, "settings").listFiles { Item -> Item.isDirectory }?.forEach { Store ->
					Store.listFiles { Item -> Item.extension == "json" }?.forEach { Fill(Store.name, it.nameWithoutExtension, it.readText()) }
				}
				Old.walkTopDown().onEnter { it != File(Old, "settings") }.filter { it.isFile && !it.name.startsWith("instance.") }.forEach {

					val Target = File(Data, it.relativeTo(Old).path)
					if (!Target.exists()) it.copyTo(Target)

				}
				Log.i("[DataMove]", "brought over ${Old.path}")

			}.onFailure { Log.w("[DataMove]", "${Old.path} was not brought over completely: ${it.message}") }
		}

		Stores.getOrPut("root") { SettingsFile(File(Settings, "root.json")) }
		Stores.entries.sortedBy { it.key == "root" }.forEach { it.value.Save() }

	}

	private fun FindCopies(Places: List<File>): List<File> {

		val Found = LinkedHashSet<File>()
		var Level = Places.distinct()
		var Seen = 0

		repeat(4) {

			val Next = mutableListOf<File>()
			for (Folder in Level) {

				if (Seen++ > 3000) return Found.toList()
				if (File(Folder, "portable").isFile && File(Folder, "data").isDirectory) {
					Found += File(Folder, "data")
					continue
				}
				Folder.listFiles { Item -> Item.isDirectory && !Item.isHidden }?.let { Next += it }

			}
			Level = Next

		}

		return Found.toList()

	}

}

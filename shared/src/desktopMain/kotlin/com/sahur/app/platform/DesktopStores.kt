package com.sahur.app.platform

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

object DesktopStores {

	private val _open = ConcurrentHashMap<String, SettingsFile>()

	init {
		Runtime.getRuntime().addShutdownHook(thread(start = false) { _open.values.forEach { it.SaveIfWaiting() } })
	}

	fun named(name: String?): KeyValueStore = _open.computeIfAbsent(name ?: "root") { SettingsFile(File(AppDirs.data, "settings/$it.json")) }

}

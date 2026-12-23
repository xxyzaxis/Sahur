package com.sahur.app.engine

import com.sahur.app.bridge.NativeLibrary
import com.sahur.app.platform.Log
import kotlinx.serialization.json.Json

object MusicFolders {

	private external fun askNative(what: Int): String

	fun Ask(What: Int): List<String> = runCatching {

		NativeLibrary.load()
		Json.decodeFromString<List<String>>(askNative(What))

	}.onFailure { Log.w("[MusicFolders]", "no answer: ${it.message}") }.getOrDefault(emptyList())

}

package com.sahur.app.engine

import com.sahur.app.bridge.NativeLibrary
import com.sahur.app.platform.Log

object WindowStyle {

	private external fun frameNative(hwnd: Long, caption: Int, text: Int, isDark: Boolean): Boolean

	fun Frame(Handle: Long, Caption: Int, Text: Int, IsDark: Boolean) {

		if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return

		val IsPainted = runCatching {
			NativeLibrary.load()
			frameNative(Handle, Caption, Text, IsDark)
		}.onFailure { Log.w("[WindowStyle]", "no frame color: ${it.message}") }.getOrDefault(false)

		if (!IsPainted) Log.i("[WindowStyle]", "the system kept its own frame")

	}

}

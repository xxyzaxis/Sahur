package com.sahur.app.engine

import com.sahur.app.bridge.NativeLibrary
import com.sahur.app.platform.Log

object WindowStyle {

	private external fun frameNative(hwnd: Long, caption: Int, text: Int, isDark: Boolean): Boolean

	private external fun installNative(hwnd: Long): Boolean
	private external fun grabNative(hwnd: Long, action: Int)

	val IsWindows: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows")

	fun Install(Handle: Long): Boolean = IsWindows && runCatching {

		NativeLibrary.load()
		installNative(Handle)

	}.onFailure { Log.w("[WindowStyle]", "the system bar stays: ${it.message}") }.getOrDefault(false)

	fun Drag(Handle: Long) = grabNative(Handle, 0xF012)

	fun ResizeTop(Handle: Long) = grabNative(Handle, 0xF003)

	fun Frame(Handle: Long, Caption: Int, Text: Int, IsDark: Boolean) {

		if (!IsWindows) return

		val IsPainted = runCatching {
			NativeLibrary.load()
			frameNative(Handle, Caption, Text, IsDark)
		}.onFailure { Log.w("[WindowStyle]", "no frame color: ${it.message}") }.getOrDefault(false)

		if (!IsPainted) Log.i("[WindowStyle]", "the system kept its own frame")

	}

}

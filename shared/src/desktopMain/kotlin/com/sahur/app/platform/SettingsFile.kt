package com.sahur.app.platform

import com.sahur.app.bridge.SahurJson
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

class SettingsFile(private val _file: File) : KeyValueStore {

	private val _values = ConcurrentHashMap<String, String>()
	private val _changed = MutableSharedFlow<String>(extraBufferCapacity = 64)
	private val _is_waiting = AtomicBoolean(false)

	init {

		_file.parentFile?.mkdirs()
		if (_file.isFile) runCatching { _values.putAll(SahurJson.decodeFromString<Map<String, String>>(_file.readText())) }.onFailure {

			Log.w("[SettingsFile]", "${_file.name} could not be read and was set aside: ${it.message}")
			runCatching { Files.copy(_file.toPath(), File(_file.path + ".bad").toPath(), StandardCopyOption.REPLACE_EXISTING) }

		}

	}

	val Values: Map<String, String> get() = _values

	override fun getString(key: String): String? = _values[key]

	override fun putString(key: String, value: String?) {

		val Before = if (value == null) _values.remove(key) else _values.put(key, value)
		if (Before != value && _is_waiting.compareAndSet(false, true)) Writer.schedule(::Save, 200, TimeUnit.MILLISECONDS)
		_changed.tryEmit(key)

	}

	override fun getBoolean(key: String, default: Boolean): Boolean = getString(key)?.toBooleanStrictOrNull() ?: default

	override fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())

	override fun getLong(key: String, default: Long): Long = getString(key)?.toLongOrNull() ?: default

	override fun putLong(key: String, value: Long) = putString(key, value.toString())

	override fun remove(key: String) = putString(key, null)

	override fun contains(key: String): Boolean = _values.containsKey(key)

	override fun changes(key: String): Flow<Unit> = _changed.filter { it == key }.map { }

	@Synchronized
	fun Save() {

		_is_waiting.set(false)
		val Text = SahurJson.encodeToString<Map<String, String>>(_values.toSortedMap())

		repeat(3) { Attempt ->
			runCatching {

				val Partial = File(_file.path + ".tmp")
				Partial.writeText(Text)
				Files.move(Partial.toPath(), _file.toPath(), StandardCopyOption.REPLACE_EXISTING)
				return

			}.onFailure { if (Attempt == 2) Log.w("[SettingsFile]", "${_file.name} was not saved: ${it.message}") }
			Thread.sleep(40)
		}

	}

	fun SaveIfWaiting() {

		if (_is_waiting.get()) Save()

	}

	private companion object {
		val Writer = Executors.newSingleThreadScheduledExecutor { thread(start = false, isDaemon = true, name = "settings-writer") { it.run() } }
	}

}

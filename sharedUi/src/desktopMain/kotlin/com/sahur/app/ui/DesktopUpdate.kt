// sharedUi/src/desktopMain/kotlin/com/sahur/app/ui/DesktopUpdate.kt
package com.sahur.app.ui

import com.sahur.app.platform.AppDirs
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * The phone's update check (`app/.../update/AppUpdate.kt`) for the desktop: the same two GitHub
 * endpoints, merged for the same reason, and the same numeric comparison. What differs is the end:
 * no download and no install — the release page opens in the browser, and the dialog names the
 * package for this computer, by the names the release workflow gives them
 * (`Sahur-<version>-<os>-<arch>.msi`, `sahur-<version>-linux-x86_64.deb`, …).
 *
 * A release counts only if it carries a package for this computer: the APKs are often published on
 * their own, and "update available" with nothing to install would be noise.
 */
object DesktopUpdate {
    const val OWNER = "xxyzaxis"
    const val REPO = "Sahur"
    const val RELEASES_PAGE = "https://github.com/$OWNER/$REPO/releases/latest"
    private const val LATEST_API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val RELEASES_API = "https://api.github.com/repos/$OWNER/$REPO/releases?per_page=30"

    /** A published release, as much of it as the check reads. */
    data class Release(
        val tag: String,
        val title: String,
        val body: String,
        val htmlUrl: String,
        val assets: List<String>,
        val Files: Map<String, AssetFile> = emptyMap(),
    )

	data class AssetFile(val Url: String, val Digest: String, val Size: Long)

	class NotPublic : Exception("The releases are not public")

    /** A newer release with a package for this computer. */
    data class UpdateInfo(
        val tag: String,
        val title: String,
        /** Every missed release's notes, newest first. */
        val body: String,
        val htmlUrl: String,
        /** The file to download from the page, for this system and architecture. */
        val asset: String?,
        val File: AssetFile? = null,
    )

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /**
     * The newest release past [installed] with a package for this computer, or `null` when there is
     * none. An unknown [installed] (a run from Gradle) answers the newest release there is. Throws
     * when neither endpoint answers.
     */
    suspend fun check(installed: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val Listing = runCatching { JSONArray(getJson(RELEASES_API)).let { array -> (0 until array.length()).map { array.getJSONObject(it) } } }
        val listed = Listing.getOrDefault(emptyList())
        val newest = runCatching { JSONObject(getJson(LATEST_API)) }.getOrNull()
        if (Listing.exceptionOrNull()?.message == "GitHub HTTP 404") throw NotPublic()
        if (Listing.isFailure && newest == null) error("Could not reach the GitHub releases API")
        val releases = (listOfNotNull(newest) + listed).mapNotNull { release(it) }
        pick(releases, installed, platformName(), packagePreference())
    }

    private fun getJson(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Sahur-Updater")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("GitHub HTTP ${response.code}")
            return response.body.string()
        }
    }

	val Launcher: File? by lazy {
		System.getProperty("jpackage.app-path")?.let { File(it).resolveSibling("sahur-launcher") }?.takeIf { it.canExecute() }
	}

	fun CanInstall(Info: UpdateInfo): Boolean {

		if (Launcher != null) return Info.asset?.endsWith(".pack") == true


		val File = Info.File ?: return false
		val IsSetup = Info.asset?.endsWith("-setup.exe", ignoreCase = true) == true
		return IsSetup && File.Digest.startsWith("sha256:") && File.Url.startsWith("https://github.com/")

	}

	suspend fun Download(Info: UpdateInfo, OnProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {

		val Asset = Info.File ?: error("The release has no package for this computer")
		val Folder = File(AppDirs.cache, "updates").apply { mkdirs() }
		Folder.listFiles()?.forEach { it.delete() }

		val Partial = File(Folder, "sahur-setup.part")
		val Hash = java.security.MessageDigest.getInstance("SHA-256")
		val Slow = client.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()

		Slow.newCall(Request.Builder().url(Asset.Url).header("User-Agent", "Sahur-Updater").build()).execute().use { Response ->

			if (!Response.isSuccessful) error("GitHub HTTP ${Response.code}")
			val Buffer = ByteArray(1 shl 16)
			var Done = 0L

			Partial.outputStream().use { Output ->
				Response.body.byteStream().use { Input ->
					while (true) {

						kotlin.coroutines.coroutineContext.let { if (!it.isActive) throw kotlinx.coroutines.CancellationException() }
						val Count = Input.read(Buffer)
						if (Count < 0) break

						Output.write(Buffer, 0, Count)
						Hash.update(Buffer, 0, Count)
						Done += Count
						if (Asset.Size > 0) OnProgress((Done.toFloat() / Asset.Size).coerceIn(0f, 1f))

					}
				}
			}

		}

		val Found = "sha256:" + Hash.digest().joinToString("") { "%02x".format(it) }
		if (!Found.equals(Asset.Digest, ignoreCase = true)) {
			Partial.delete()
			error("The download does not match its checksum")
		}

		val Setup = File(Folder, "sahur-setup.exe")
		if (!Partial.renameTo(Setup)) error("The download could not be saved")
		Setup

	}

	fun StartLauncher() {

		val Folder = generateSequence(Launcher?.parentFile) { it.parentFile }.firstOrNull { File(it, "sahur-install.json").isFile }
		val Arguments = listOfNotNull(Launcher?.path, "--update", "--launch", Folder?.let { "--dir=${it.path}" })
		ProcessBuilder(Arguments).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()

	}

	fun Install(Setup: File) {

		val Launcher = System.getProperty("jpackage.app-path")?.let { File(it) }
		val Arguments = listOfNotNull(Setup.path, "--update", "--launch", Launcher?.parentFile?.takeIf { File(it, "sahur-install.json").isFile }?.let { "--dir=${it.path}" })
		ProcessBuilder(Arguments).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()

	}

    private fun release(json: JSONObject): Release? {
        if (json.optBoolean("draft", false)) return null
        val tag = json.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
        val assets = json.optJSONArray("assets")
        return Release(
            tag = tag,
            title = json.optString("name").ifBlank { tag },
            body = json.optString("body").trim(),
            htmlUrl = json.optString("html_url").ifBlank { RELEASES_PAGE },
            assets = if (assets == null) emptyList() else (0 until assets.length()).mapNotNull {
                assets.optJSONObject(it)?.optString("name")?.takeIf { name -> name.isNotBlank() }
            },
			Files = if (assets == null) emptyMap() else (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
				.associate { it.optString("name") to AssetFile(it.optString("browser_download_url"), it.optString("digest"), it.optLong("size")) },
        )
    }

    /**
     * The decision, apart from the network: [releases] in any order and with repeats, [platform] as
     * the workflow names it (`windows-x86_64`; `null` when this computer has no name there, and then
     * any release counts), [preference] the package endings in the order to offer them.
     */
    fun pick(releases: List<Release>, installed: String, platform: String?, preference: List<String>): UpdateInfo? {
        val sorted = releases.distinctBy { it.tag }.sortedByDescending { versionKey(it.tag) }
        val missed = if (parseVersion(installed).isEmpty()) sorted.take(1) else sorted.filter { isNewer(it.tag, installed) }
        val latest = missed.firstOrNull { platform == null || packageFor(it.assets, platform, preference) != null } ?: return null
        val notes = missed.dropWhile { it !== latest }
        val Asset = platform?.let { packageFor(latest.assets, it, preference) }
        return UpdateInfo(
            tag = latest.tag,
            title = latest.title,
            body = if (notes.size == 1) latest.body else notes.joinToString("\n\n\n") { r ->
                if (r.body.isBlank()) "## ${r.title}" else "## ${r.title}\n\n${r.body}"
            }.trim(),
            htmlUrl = latest.htmlUrl,
            asset = Asset,
            File = Asset?.let { latest.Files[it] },
        )
    }

    /** This computer as the release workflow names it, or `null` when it builds nothing for it. */
    fun platformName(
        osName: String = System.getProperty("os.name").orEmpty(),
        osArch: String = System.getProperty("os.arch").orEmpty(),
    ): String? {
        val os = osName.lowercase()
        val arm = osArch.lowercase().let { it == "aarch64" || it == "arm64" }
        val x64 = osArch.lowercase().let { it == "amd64" || it == "x86_64" || it == "x64" }
        return when {
            os.contains("win") -> if (x64) "windows-x86_64" else null
            os.contains("mac") -> if (arm) "macos-arm64" else if (x64) "macos-x86_64" else null
            os.contains("linux") -> if (arm) "linux-aarch64" else if (x64) "linux-x86_64" else null
            else -> null
        }
    }

    /** How this copy was installed, as the package endings to offer, best first. */
    private fun packagePreference(): List<String> {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> listOf("-setup.exe", ".msi")
			Launcher != null -> listOf(".pack")
            os.contains("mac") -> listOf(".dmg")
            !System.getenv("APPIMAGE").isNullOrBlank() -> listOf(".AppImage")
            // A system with rpm and no dpkg (Fedora, openSUSE) installed the .rpm.
            !File("/usr/bin/dpkg").exists() && File("/usr/bin/rpm").exists() -> listOf(".rpm", ".AppImage")
            else -> listOf(".deb", ".rpm", ".AppImage")
        }
    }

    /** The package in [assets] for [platform], the first ending of [preference] that has one. */
    fun packageFor(assets: List<String>, platform: String, preference: List<String>): String? {
        val mine = assets.filter { it.contains("-$platform.") || it.contains("-$platform-") }
        return preference.firstNotNullOfOrNull { ending -> mine.firstOrNull { it.endsWith(ending, ignoreCase = true) } }
    }

    /** `[major, minor, patch]` from "v5.0.0b", "v2.11.4-beta" or "5.1"; empty when there is no number. */
    fun parseVersion(s: String): List<Int> {
        val start = s.indexOfFirst { it.isDigit() }
        if (start < 0) return emptyList()
        val parts = s.substring(start).takeWhile { it.isDigit() || it == '.' }.split('.').filter { it.isNotEmpty() }.take(3)
        if (parts.size < 2) return emptyList()
        val numbers = parts.map { it.toIntOrNull() ?: return emptyList() }
        return numbers + List(3 - numbers.size) { 0 }
    }

    private fun versionKey(s: String): Long {
        val v = parseVersion(s)
        if (v.isEmpty()) return -1L
        return v[0] * 1_000_000L + v[1] * 1_000L + v[2]
    }

    /** True when [latest] is strictly greater than [current], number by number. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until 3) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    /** The release notes as plain text: comments gone, heading marks and emphasis dropped. */
    fun plainNotes(markdown: String): String {
        var text = markdown
        while (true) {
            val open = text.indexOf("<!--")
            if (open < 0) break
            val close = text.indexOf("-->", open + 4)
            text = if (close < 0) text.substring(0, open) else text.substring(0, open) + text.substring(close + 3)
        }
        return text.lineSequence()
            .map { line -> line.trimEnd().trimStart('#').let { if (it.length < line.trimEnd().length) it.trimStart() else it } }
            .map { it.replace("**", "").replace("`", "") }
            .joinToString("\n")
            .replace("\n\n\n", "\n\n")
            .trim()
    }
}

// sharedUi/src/androidMain/kotlin/com/sahur/app/ui/AndroidAppPlatform.kt
package com.sahur.app.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.sahur.app.platform.KeyValueStore
import com.sahur.app.platform.KeystoreSecrets
import java.io.File

/** [AppPlatform] over the application's `Context`: the same preference files and folders as before. */
class AndroidAppPlatform(context: Context) : AppPlatform {
    private val app = context.applicationContext

    override val kind = AppPlatform.Kind.ANDROID

	override val DefaultMusicFolders: Set<String> = setOf("phone:music")

    override val isTelevision: Boolean by lazy {
        (app.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    }

    override val appVersion: String by lazy {
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: ""
    }

    // The system's resources keep the device's locale; the app's own configuration and the JVM's
    // default carry the language picked in Settings.
    override val systemCountry: String
        get() = runCatching { android.content.res.Resources.getSystem().configuration.locales[0].country }.getOrNull() ?: ""

    // Once per name: opening one looks for secrets still in clear to move.
    private val stores = java.util.concurrent.ConcurrentHashMap<String, KeyValueStore>()

    override fun prefs(name: String): KeyValueStore = stores.getOrPut(name) { KeystoreSecrets.prefs(app, name) }

    override val filesDir: File get() = app.filesDir
    override val cacheDir: File get() = app.cacheDir

    override fun toast(message: String, long: Boolean) {
        Toast.makeText(app, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    override fun openUrl(url: String) {
        runCatching {
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // FLAG_ACTIVITY_NEW_TASK and a wide catch: started from a bottom sheet's window, startActivity throws
    // AndroidRuntimeException, and a share must never take the app down.
    override fun share(text: String, subject: String?): Boolean {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        if (subject != null) send.putExtra(Intent.EXTRA_SUBJECT, subject)
        return runCatching {
            app.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    override fun shareImage(file: File, text: String, mimeType: String): Boolean =
        shareImageFrom(app, file, text, mimeType)

    override fun copyToClipboard(label: String, text: String) {
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
            ?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

	override val CanCopyImages get() = true

	override suspend fun CopyImage(Image: androidx.compose.ui.graphics.ImageBitmap): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
		runCatching {

			val Target = File(app.cacheDir, "share/copied.png").apply { parentFile?.mkdirs() }
			Target.outputStream().use { Image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
			val Uri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", Target)
			app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(app.contentResolver, "Sahur", Uri))

		}.isSuccess
	}

    override fun isOnline(): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun isMetered(): Boolean =
        (app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager)?.isActiveNetworkMetered ?: true

    override fun readClipboard(): String? = runCatching {
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
            ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(app)?.toString()
    }.getOrNull()

    override suspend fun ensureLocalNetwork(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 37) return true
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                app,
                "android.permission.ACCESS_LOCAL_NETWORK"
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return true
        return localNetworkPermissionRequester?.invoke() ?: false
    }

    override fun openAppSettings() {
        runCatching {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", app.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }
    }

    companion object {
        @kotlin.concurrent.Volatile
        var localNetworkPermissionRequester: (suspend () -> Boolean)? = null
    }
}

/**
 * Offers [file] to the share sheet, started from [from]. From an `Activity` the sheet opens in its
 * task, as a screen's share always did; from anything else it needs `FLAG_ACTIVITY_NEW_TASK`. The
 * caption goes only when there is one: an empty `EXTRA_TEXT` is still a text some targets paste.
 */
internal fun shareImageFrom(from: Context, file: File, text: String, mimeType: String): Boolean = runCatching {
    val uri = androidx.core.content.FileProvider.getUriForFile(from, "${from.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
        // Some targets read the payload from clipData rather than the extra.
        clipData = ClipData.newUri(from.contentResolver, "cover", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (from !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    from.startActivity(chooser)
}.isSuccess

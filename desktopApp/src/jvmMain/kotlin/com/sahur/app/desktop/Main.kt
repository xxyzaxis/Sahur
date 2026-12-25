@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

// desktopApp/src/jvmMain/kotlin/com/sahur/app/desktop/Main.kt
package com.sahur.app.desktop

import kotlinx.coroutines.launch
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import com.sahur.app.ui.toast
import com.sahur.app.ui.resources.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sahur.app.bridge.NativeEngine
import com.sahur.app.ui.theme.SahurTheme
import com.sahur.app.engine.JvmPlayerBackend
import com.sahur.app.engine.QueuePlayer
import com.sahur.app.jam.JamSession
import com.sahur.app.jam.JvmJamCore
import com.sahur.app.platform.AppDirs
import com.sahur.app.platform.FileStore
import com.sahur.app.platform.DesktopStores
import com.sahur.app.platform.Log
import com.sahur.app.platform.defaultLanguage
import com.sahur.app.ui.DesktopLinks
import com.sahur.app.ui.DesktopSettings
import com.sahur.app.ui.DesktopTray
import com.sahur.app.ui.SingleInstance
import com.sahur.app.ui.UrlScheme
import java.io.File
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

// The computer's locale, before Settings' language replaces the JVM's default.
private val systemLocale: java.util.Locale = java.util.Locale.getDefault()

private fun applyLocale(code: String) {
    java.util.Locale.setDefault(if (code == "system") systemLocale else java.util.Locale.forLanguageTag(code))
}

// The app itself, started by the MCP relay when it was not running: its own process, not holding the
// agent's pipes, outliving the relay. Only from an installed launcher; a Gradle run has none.
private fun launchDetached() {
    val launcher = System.getProperty("jpackage.app-path") ?: return
    ProcessBuilder(launcher)
        .redirectInput(ProcessBuilder.Redirect.from(File(if (System.getProperty("os.name").startsWith("Windows")) "NUL" else "/dev/null")))
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
}

/** What the MCP tools act on: the window's own player and repository (docs serie-4.x/34). */
private class DesktopMcpHost(
    override val player: com.sahur.app.player.PlayerController,
    private val queuePlayer: QueuePlayer,
) : com.sahur.app.mcp.McpHost {
    val repo = java.util.concurrent.atomic.AtomicReference<com.sahur.app.bridge.SpotifyRepository?>(null)
    override fun repository() = repo.get()
    override val filesDir: java.io.File get() = AppDirs.data
    override fun openLink(url: String): Boolean = DesktopLinks.offer(url).also { if (it) DesktopLinks.raise() }
    override val volume: Float get() = queuePlayer.ui.value.volume
    override fun setVolume(level: Float): Boolean {
        queuePlayer.setVolume(level)
        return true
    }
}

fun main(args: Array<String>) {
    // `--mcp`: the stdio relay an AI agent starts (docs serie-4.x/34). It talks to the Sahur already
    // running — starting it if need be — and loads neither the core nor a window of its own.
    if ("--mcp" in args) {
        com.sahur.app.mcp.StdioBridge(AppDirs.data, launchApp = ::launchDetached)
            .run(System.`in`.bufferedReader(Charsets.UTF_8), java.io.PrintStream(java.io.FileOutputStream(java.io.FileDescriptor.out), true, Charsets.UTF_8))
        exitProcess(0)
    }

    // One Sahur per data folder. A second launch (the browser opening a sahur:// link, a link on
    // the command line) hands its arguments to the first and leaves, before loading anything.
    val instance = SingleInstance.claim(AppDirs.data)
    if (instance == null && !SingleInstance.unlockable) {
        val forwarded = SingleInstance.forward(AppDirs.data, args.toList())
        if (!forwarded) System.err.println("Sahur is already running for ${AppDirs.data} and did not answer.")
        exitProcess(if (forwarded) 0 else 1)
    }

	val UserFolder = File(System.getProperty("user.home").orEmpty())
	com.sahur.app.platform.DataMove.Run(
		AppDirs.data, java.util.prefs.Preferences.userRoot(),
		listOfNotNull(System.getProperty("jpackage.app-path")?.let { File(it).parentFile }) + listOf("Downloads", "Desktop", "Documents").map { File(UserFolder, it) },
	)

    // Before anything names NativeEngine: on the desktop the library is not on java.library.path.
    CoreLoader.install()
    // The log viewer's buffer, from the first line on.
    com.sahur.app.util.DesktopLogBook.install()
    // The macOS title bar in dark, as Windows' (WindowStyle): AWT reads it before the first window.
    System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua")

    coil3.SingletonImageLoader.setSafe {
        com.sahur.app.ui.newSahurImageLoader(
            coil3.PlatformContext.INSTANCE,
            AppDirs.cache,
            DesktopStores.named(com.sahur.app.ui.AppPlatform.SETTINGS),
        )
    }

    // The links this launch was for, and the ones later launches and macOS hand over, in the
    // phone's `intentFlow`: the root opens them once it is up (DesktopLinks).
    DesktopLinks.installSystemHandlers()
    args.forEach { DesktopLinks.offer(it) }
    instance?.let {
        runCatching {
            it.listen { forwarded ->
                forwarded.forEach { link -> DesktopLinks.offer(link) }
                DesktopLinks.raise()
            }
        }.onFailure { e -> Log.w("Main", "a second launch will not reach this one", e) }
    }
    // sahur:// for this user where the installer could not register it (Windows, Linux).
    thread(name = "sahur-url-scheme", isDaemon = true) { UrlScheme.registerIfNeeded() }

    application {
        val scope = rememberCoroutineScope()
        val player = remember {
            QueuePlayer(scope, JvmPlayerBackend, FileStore(File(AppDirs.data, "player"))).also { it.restore() }
        }

        // What the shared screens (docs serie-4.x/26) take from the platform: the phone has these
        // over Android; here they are over the desktop's folders, preferences and the core's engine.
        val appPlatform = remember {
            com.sahur.app.ui.DesktopAppPlatform(systemCountry = systemLocale.country).also { DesktopLinks.toasts = it }
        }
		androidx.compose.runtime.SideEffect { player.OnFailed = { Name -> appPlatform.toast(Res.string.play_failed, Name) } }
        val controller = remember { com.sahur.app.player.DesktopPlayerController(player, scope, appPlatform) }
        // AI agents' tools over the same player (off until Settings turns the endpoint on).
        val mcpHost = remember {
            DesktopMcpHost(controller, player).also { host ->
                com.sahur.app.mcp.DesktopMcp.install(AppDirs.data) {
                    com.sahur.app.mcp.sahurMcpServer(host, appPlatform.appVersion)
                }
            }
        }

        // The language picked in Settings ("system" = the computer's), the phone's `app_language`.
        // Applied as the JVM's default locale, which is what Compose's resources read; the window's
        // content is recomposed under it, as Android recreates the activity.
        var language by remember {
            mutableStateOf(appPlatform.prefs().getString("app_language") ?: "system").also { applyLocale(it.value) }
        }
        val shell = remember {
            com.sahur.app.ui.DesktopAppShell(onLanguage = { code ->
                applyLocale(code)
                NativeEngine.setLanguageNative(defaultLanguage())
                language = code
            })
        }

        // The computer's name is what the others in a Jam see, unless one is set in the Jam tab. From
        // the environment, not InetAddress.getLocalHost(): that can wait on a reverse DNS lookup, and
        // this runs on the UI thread.
        val jam = remember {
            val host = System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME")
            JamSession(scope, JvmJamCore, player, DesktopStores.named(null), host?.takeIf { it.isNotBlank() } ?: "Sahur desktop")
        }
        val appServices = remember {
            // While the DJ speaks the music goes down to about a fifth, as on the phone, and back.
            var volumeBeforeVoice = 1f
            com.sahur.app.ui.DesktopAppServices(platform = appPlatform, onVoice = { speaking ->
                if (speaking) {
                    volumeBeforeVoice = player.ui.value.volume
                    player.setVolume(volumeBeforeVoice * 0.22f)
                } else {
                    player.setVolume(volumeBeforeVoice)
                }
            }, jamRoom = jam, inJam = { jam.ui.collectAsState().value.role != JamSession.Role.NONE }, jamDialog = { onDismiss ->
                androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
                    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(560.dp, 640.dp)) {
                            com.sahur.app.ui.screens.JamSection(jam)
                        }
                    }
                }
            })
        }

        // Size, place and maximised as the last run left them (WindowMemory).
        val savedWindow = remember { WindowMemory.load() }
        val windowState = rememberWindowState(
            placement = savedWindow.placement,
            position = savedWindow.position,
            size = savedWindow.size,
        )
        // Hidden, not closed, when closing keeps the music playing: the tray brings it back.
        var windowVisible by remember { mutableStateOf(true) }
        val traySupported = remember { DesktopSettings.traySupported }

        // Closing waits, briefly, for the last listen to be stored and scrobbled and the Jam room to
        // be told: launched and then exited, all three were lost.
        fun quit() {
            runCatching { WindowMemory.save(windowState) }
            // The next launch is the first again.
            instance?.close()
            com.sahur.app.mcp.DesktopMcp.stop()
            // The DJ's model server is a child process: it goes with the window.
            appServices.close()
            runBlocking {
                withTimeoutOrNull(3_000) {
                    jam.leaveNow()
                    player.close()
                    controller.awaitScrobbles()
                }
            }
            exitApplication()
        }

        // The screens wait for the core's start-up: restoring the Spotify session before the client
        // knows its cache folder would work, and then forget what it learned.
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            // The same start-up the Android app does, with the desktop's folders.
            NativeEngine.initCacheDir(AppDirs.data.absolutePath)
            NativeEngine.initSpotifyCacheDir(AppDirs.cache.absolutePath)
            NativeEngine.setLanguageNative(defaultLanguage())
            player.start()
            ready = true
            com.sahur.app.mcp.DesktopMcp.apply(appPlatform.prefs().getBoolean(com.sahur.app.mcp.DesktopMcp.ENABLED, false))
        }

        // Closing quits, as it always did, unless Settings says to keep playing (and there is a tray
        // to come back from).
        fun closeRequested() {
            if (traySupported && appPlatform.prefs().getBoolean(DesktopSettings.CLOSE_TO_TRAY, false)) {
                runCatching { WindowMemory.save(windowState) }
                windowVisible = false
            } else {
                quit()
            }
        }

        // The phone's launcher icon, in the title bar, the taskbar and the tray.
        val icon = androidx.compose.ui.res.painterResource("sahur.png")

        // The phone's widget, as a tray icon (docs serie-4.x/27 §2.11), in the interface's language.
        if (traySupported) {
            key(language) {
                DesktopTray(icon = icon, player = controller, onShow = DesktopLinks::raise, onQuit = ::quit)
            }
        }

		androidx.compose.runtime.SideEffect {

			com.sahur.app.ui.shell.ShellState.CanFloat = true
			com.sahur.app.ui.shell.ShellState.IsTyping = { java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner?.inputMethodRequests != null }

		}
		if (com.sahur.app.ui.shell.ShellState.IsFloating) {

			val Store = appPlatform.prefs()
			val Screen = remember { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
			val Place = rememberWindowState(
				position = androidx.compose.ui.window.WindowPosition(
					Store.getInt("float_x", Screen.x + Screen.width - 380).coerceIn(Screen.x, Screen.x + Screen.width - 100).dp,
					Store.getInt("float_y", Screen.y + Screen.height - 136).coerceIn(Screen.y, Screen.y + Screen.height - 60).dp,
				),
				size = androidx.compose.ui.unit.DpSize(360.dp, 116.dp),
			)

			Window(
				onCloseRequest = { com.sahur.app.ui.shell.ShellState.IsFloating = false }, state = Place, title = "Сахур", icon = icon,
				undecorated = true, resizable = false, alwaysOnTop = true,
				onPreviewKeyEvent = com.sahur.app.ui.shell.ShellState::HandleKey, onKeyEvent = com.sahur.app.ui.shell.ShellState::HandleUnusedKey,
			) {

				LaunchedEffect(Place.position) {

					delay(400)
					Store.putInt("float_x", Place.position.x.value.toInt())
					Store.putInt("float_y", Place.position.y.value.toInt())

				}
				androidx.compose.runtime.CompositionLocalProvider(
					com.sahur.app.ui.LocalAppPlatform provides appPlatform, com.sahur.app.ui.LocalAppServices provides appServices, com.sahur.app.player.LocalPlayer provides controller,
				) {
					androidx.compose.runtime.key(language) {

						com.sahur.app.ui.RememberStringEnvironment()
						SahurTheme { WindowDraggableArea { com.sahur.app.ui.shell.FloatingPlayer(controller) { com.sahur.app.ui.shell.ShellState.IsFloating = false } } }

					}
				}

			}

		}

        Window(
            onCloseRequest = ::closeRequested,
            title = "Сахур",
            icon = icon,
            state = windowState,
            visible = windowVisible && !com.sahur.app.ui.shell.ShellState.IsFloating,
            onPreviewKeyEvent = com.sahur.app.ui.shell.ShellState::HandleKey,
			onKeyEvent = com.sahur.app.ui.shell.ShellState::HandleUnusedKey,
        ) {
			val IsFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
			androidx.compose.runtime.SideEffect {
				com.sahur.app.ui.theme.Appearance.IsWindowActive = IsFocused && !windowState.isMinimized
			}
            // Narrower or shorter than this and the tablet layout gives way to the phone's.
            LaunchedEffect(Unit) {
                window.minimumSize = java.awt.Dimension(
                    WindowMemory.MIN_SIZE.width.value.toInt(),
                    WindowMemory.MIN_SIZE.height.value.toInt(),
                )
            }
            // Kept as the user leaves it, a moment after they stop moving it.
            LaunchedEffect(windowState) {
                snapshotFlow { listOf(windowState.placement, windowState.position, windowState.size, windowState.isMinimized) }
                    .collectLatest {
                        delay(500)
                        runCatching { WindowMemory.save(windowState) }
                    }
            }
            // Up and in front: a second launch, a link, the tray, the Dock, the media overlay.
            LaunchedEffect(Unit) {
                DesktopLinks.raiseRequests.collect {
                    windowVisible = true
                    window.isVisible = true
                    windowState.isMinimized = false
                    window.toFront()
                    // Windows keeps a window from taking the foreground on its own; a moment on top
                    // is what lets it come up over the browser that opened the link.
                    window.isAlwaysOnTop = true
                    window.isAlwaysOnTop = false
                    window.requestFocus()
                }
            }
            // The window's native handle is what Windows attaches the media overlay to.
            val handle = window.windowHandle
			LaunchedEffect(Unit) {

				com.sahur.app.ui.shell.ShellState.CanUseTaskbar = com.sahur.app.engine.WindowStyle.IsWindows
				com.sahur.app.ui.shell.ShellState.IsTaskbarWheelOn = appPlatform.prefs().getBoolean("taskbar_wheel", true)
				com.sahur.app.engine.WindowStyle.ListenToTaskbar { Turn ->
					scope.launch { if (Turn == Int.MAX_VALUE) controller.togglePlayPause() else controller.SetVolume(((controller.Volume?.value ?: 1f) + Turn / 120f * .05f).coerceIn(0f, 1f)) }
				}

			}
			LaunchedEffect(com.sahur.app.ui.shell.ShellState.IsTaskbarWheelOn) { com.sahur.app.engine.WindowStyle.SetTaskbarWheel(com.sahur.app.ui.shell.ShellState.IsTaskbarWheelOn) }
			LaunchedEffect(handle) {

				if (!com.sahur.app.engine.WindowStyle.Install(handle) && System.getProperty("sahur.topbar") == null) return@LaunchedEffect
				val IsMaximized = { windowState.placement == androidx.compose.ui.window.WindowPlacement.Maximized }
				com.sahur.app.ui.shell.ShellState.Window = com.sahur.app.ui.shell.WindowActions(
					IsMaximized = IsMaximized,
					Minimize = { windowState.isMinimized = true },
					ToggleSize = { windowState.placement = if (IsMaximized()) androidx.compose.ui.window.WindowPlacement.Floating else androidx.compose.ui.window.WindowPlacement.Maximized },
					Close = ::closeRequested,
					Drag = { if (com.sahur.app.engine.WindowStyle.IsWindows) com.sahur.app.engine.WindowStyle.Drag(handle) },
					ResizeTop = { if (com.sahur.app.engine.WindowStyle.IsWindows) com.sahur.app.engine.WindowStyle.ResizeTop(handle) },
				)

			}
			androidx.compose.runtime.remember { com.sahur.app.ui.theme.Appearance.Load(appPlatform.prefs()) }
			val Look = com.sahur.app.ui.theme.Appearance.CurrentPalette
			androidx.compose.runtime.remember(Look) { java.awt.Color(Look.Background.toArgb()).also { Shade -> window.background = Shade; window.contentPane.background = Shade } }
			LaunchedEffect(handle, Look) { com.sahur.app.engine.WindowStyle.Frame(handle, Look.Background.toArgb(), Look.Text.toArgb(), !Look.IsLight) }
            LaunchedEffect(handle) {
                MediaKeys.run(
                    player = player,
                    windowHandle = handle,
                    onRaise = DesktopLinks::raise,
                    onQuit = ::quit,
                )
            }
            androidx.compose.runtime.CompositionLocalProvider(
                com.sahur.app.ui.LocalAppPlatform provides appPlatform,
                com.sahur.app.ui.LocalAppServices provides appServices,
                com.sahur.app.player.LocalPlayer provides controller,
            ) {
                // The repository the phone's screens read, created once the core knows its folders.
                val repo = remember(ready) {
                    if (ready) com.sahur.app.bridge.SpotifyRepository(appPlatform, com.sahur.app.ui.DesktopLocalMusicScanner()) else null
                }
                androidx.compose.runtime.SideEffect { mcpHost.repo.set(repo) }

				var LastScan by remember { mutableStateOf(System.currentTimeMillis()) }
				LaunchedEffect(IsFocused, repo) {

					if (!IsFocused || repo == null || System.currentTimeMillis() - LastScan < 45_000) return@LaunchedEffect
					LastScan = System.currentTimeMillis()
					repo.scanLocalMusic()

				}

				var IsDropping by remember { mutableStateOf(false) }
				val Drops = remember(repo) {
					object : androidx.compose.ui.draganddrop.DragAndDropTarget {

						override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) {
							IsDropping = true
						}

						override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) {
							IsDropping = false
						}

						override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) {
							IsDropping = false
						}

						override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {

							IsDropping = false
							val Files = runCatching { (event.awtTransferable.getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as List<*>).filterIsInstance<File>() }.getOrDefault(emptyList())
							val Library = repo ?: return false
							if (Files.isEmpty()) return false

							val Folders = Files.filter { it.isDirectory }.map { it.path }.toSet()
							if (Folders.isNotEmpty()) {
								Library.AddFolders(Folders)
								appPlatform.toast(Res.string.drop_added)
							}
							scope.launch {

								val Songs = Library.ReadFiles(Files.filter { it.isFile }.map { it.path })
								if (Songs.isNotEmpty()) controller.loadPlaylist(Songs, 0) else if (Folders.isEmpty()) appPlatform.toast(Res.string.drop_nothing)

							}
							return true

						}

					}
				}
                androidx.compose.runtime.key(language) {
                    com.sahur.app.ui.RememberStringEnvironment()
                    SahurTheme {
						val Menus = androidx.compose.foundation.DefaultContextMenuRepresentation(com.sahur.app.ui.theme.DarkSurfaceHigh, com.sahur.app.ui.theme.LightText, com.sahur.app.ui.theme.LightText.copy(alpha = .09f))
						androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalContextMenuRepresentation provides Menus) {
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(com.sahur.app.ui.theme.DarkBackground)) { com.sahur.app.ui.shell.ShellState.Window?.let { com.sahur.app.ui.shell.TopBar(it) }; androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f).dragAndDropTarget({ true }, Drops)) {
                            // The phone's app, as the tablet lays it out (docs serie-4.x/26).
                            if (repo != null) {
                                com.sahur.app.ui.SahurApp(
                                    spotifyRepo = repo,
                                    shell = shell,
                                    intentFlow = DesktopLinks.intents,
                                )
                            }
							if (IsDropping) androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(com.sahur.app.ui.theme.DarkBackground.copy(alpha = .86f)).padding(20.dp).border(2.dp, com.sahur.app.ui.theme.Accent, com.sahur.app.ui.design.Corner.Menu), contentAlignment = androidx.compose.ui.Alignment.Center) {
								androidx.compose.material3.Text(org.jetbrains.compose.resources.stringResource(Res.string.drop_here), color = com.sahur.app.ui.theme.LightText, style = com.sahur.app.ui.design.Type.Display)
							}
                            com.sahur.app.ui.Toasts(appPlatform.toasts, androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
                        } }
						}
                    }
                }
            }
        }
    }
}

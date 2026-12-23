package com.sahur.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What the app writes to register `sahur://` for the user, where the installer cannot: the `.reg`
 * file `reg import` reads on Windows, and the handler entry on Linux. Running the tools is not tested
 * here; what they are given is.
 */
class UrlSchemeTest {
    private val exe = """C:\Users\Ana María\AppData\Local\Sahur\Sahur.exe"""

    @Test
    fun theCommandHandsTheLinkToTheLauncher() {
        assertEquals("\"$exe\" \"%1\"", UrlScheme.windowsCommand(exe))
    }

    @Test
    fun theRegFileEscapesBackslashesAndQuotes() {
        val reg = UrlScheme.windowsRegFile("""C:\R\Sahur.exe""")
        val lines = reg.split("\r\n")
        assertEquals("Windows Registry Editor Version 5.00", lines.first())
        assertEquals(
            listOf(
                "[HKEY_CURRENT_USER\\Software\\Classes\\sahur]",
                "@=\"URL:Sahur\"",
                "\"URL Protocol\"=\"\"",
                "",
                "[HKEY_CURRENT_USER\\Software\\Classes\\sahur\\DefaultIcon]",
                "@=\"\\\"C:\\\\R\\\\Sahur.exe\\\",0\"",
                "",
                "[HKEY_CURRENT_USER\\Software\\Classes\\sahur\\shell\\open\\command]",
                "@=\"\\\"C:\\\\R\\\\Sahur.exe\\\" \\\"%1\\\"\"",
                "",
            ),
            lines.drop(2),
        )
    }

    @Test
    fun theRegisteredCommandIsReadOutOfRegQuery() {
        val output = "\r\nHKEY_CURRENT_USER\\Software\\Classes\\sahur\\shell\\open\\command\r\n" +
            "    (Predeterminado)    REG_SZ    \"$exe\" \"%1\"\r\n\r\n"
        assertEquals("\"$exe\" \"%1\"", UrlScheme.windowsRegisteredCommand(output))
        assertNull(UrlScheme.windowsRegisteredCommand("ERROR: The system was unable to find the specified registry key or value."))
    }

    @Test
    fun theProgramIsTheCommandsFirstWord() {
        assertEquals(exe, UrlScheme.windowsCommandProgram("\"$exe\" \"%1\""))
        assertEquals("""C:\R\Sahur.exe""", UrlScheme.windowsCommandProgram("""C:\R\Sahur.exe "%1""""))
    }

    @Test
    fun theLinuxEntryOpensTheLinkWithTheLauncher() {
        val entry = UrlScheme.linuxDesktopEntry("/opt/sahur/bin/Sahur")!!
        val lines = entry.lines()
        assertEquals("[Desktop Entry]", lines.first())
        assertEquals(true, "Exec=\"/opt/sahur/bin/Sahur\" %u" in lines)
        assertEquals(true, "MimeType=x-scheme-handler/sahur;" in lines)
        assertEquals(true, "NoDisplay=true" in lines)
    }

    @Test
    fun aPathTheExecKeyCannotHoldPlainlyIsNotRegistered() {
        assertNull(UrlScheme.linuxDesktopEntry("/home/a\"b/Sahur.AppImage"))
        assertNull(UrlScheme.linuxDesktopEntry("/home/\$HOME/Sahur.AppImage"))
        assertNull(UrlScheme.linuxDesktopEntry("/home/100%/Sahur.AppImage"))
        assertEquals(true, UrlScheme.linuxDesktopEntry("/home/ana maría/Apps/Sahur.AppImage") != null)
    }
}

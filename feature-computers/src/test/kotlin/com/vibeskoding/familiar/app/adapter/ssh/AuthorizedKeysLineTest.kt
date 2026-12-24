package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.limitedKeyLine
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import com.vibeskoding.familiar.host.transport.installKeyCommand
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthorizedKeysLineTest {
    @TempDir
    lateinit var home: Path

    private val day = LocalDate.of(2026, 12, 24)

    private fun line(device: String) = authorizedKeysLine("ecdsa-sha2-nistp256", byteArrayOf(1, 2, 3), device, day)

    @Test
    fun theLineRestrictsTheKeyAndNamesDeviceAndDay() =
        assertEquals("restrict,pty ecdsa-sha2-nistp256 AQID familiar@SM-S942B 2026-12-24", line("SM-S942B"))

    @Test
    fun aDeviceNameCannotBreakOutOfTheCommand() {
        assertEquals("familiar@a-id-b 2026-12-24", line("a'\"; id `b`\n").substringAfter("AQID "))
        assertEquals("familiar@phone 2026-12-24", line("\uD83D\uDCF1 ' ").substringAfter("AQID "))
    }

    private fun install(line: String = line("Pixel")): Int {
        val command = installKeyCommand(PhonePublicKey(line))
        val process = ProcessBuilder("/bin/sh", "-c", "umask 002; $command").apply { environment()["HOME"] = "$home" }
        return process.start().waitFor()
    }

    @Test
    fun theCommandMakesFilesThatSshdAccepts() {
        assertEquals(0, install())
        val file = home.resolve(".ssh/authorized_keys")
        assertEquals(listOf(line("Pixel")), Files.readAllLines(file).filter { it.isNotEmpty() })
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file.parent)))
    }

    @Test
    fun theCommandKeepsAnExistingLineWithoutALineEnd() {
        Files.createDirectories(home.resolve(".ssh"))
        Files.writeString(home.resolve(".ssh/authorized_keys"), "ssh-ed25519 AAAA other")
        assertEquals(0, install())
        val lines = Files.readAllLines(home.resolve(".ssh/authorized_keys"))
        assertEquals(listOf("ssh-ed25519 AAAA other", line("Pixel")), lines)
    }

    @Test
    fun theLimitToNetworksArrivesAsItIsShown() {
        val limited = limitedKeyLine(line("Pixel"), listOf("192.168.1.0/24"))
        assertEquals(0, install(limited))
        val written = Files.readAllLines(home.resolve(".ssh/authorized_keys")).filter { it.isNotEmpty() }
        assertEquals(listOf(limited), written)
    }
}

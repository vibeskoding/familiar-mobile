package com.vibeskoding.familiar.app.adapter.ssh

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether an open file is the one its path names: the link that is swapped in and back out while it is opened. */
class SftpFactsTest {
    @TempDir
    lateinit var home: Path

    private fun put(name: String, text: String, seconds: Long): Path = Files.writeString(home.resolve(name), text)
        .also { Files.setLastModifiedTime(it, FileTime.fromMillis(seconds * 1000)) }

    @Test
    fun aLinkThatIsGoneAgainWhenThePathIsCheckedIsNoticed() = onSftp(home) { sftp ->
        val file = put("a.txt", "same size", seconds = 1_000)
        val secret = put("secret", "SAME SIZE", seconds = 2_000)
        val aside = home.resolve("aside")
        Files.move(file, aside)
        Files.createSymbolicLink(file, secret)
        sftp.open("$file").use { opened ->
            assertFalse(sftp.isAt(opened, "$file"), "the link itself is not the file")
            Files.delete(file)
            Files.move(aside, file)
            assertFalse(sftp.isAt(opened, "$file"), "the path is innocent again, the open file is not")
            assertTrue(sftp.isAt(opened, "$secret"))
        }
    }

    @Test
    fun anUntouchedOrGrowingFileIsItself() = onSftp(home) { sftp ->
        val file = put("a.txt", "x", seconds = 1_000)
        sftp.open("$file").use { opened ->
            assertTrue(sftp.isAt(opened, "$file"))
            Files.writeString(file, "more", StandardOpenOption.APPEND)
            assertTrue(sftp.isAt(opened, "$file"))
        }
    }
}

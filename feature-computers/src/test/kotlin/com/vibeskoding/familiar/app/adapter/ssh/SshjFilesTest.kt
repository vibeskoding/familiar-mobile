package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.OpenedFile
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.files.Saved
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private val DONE = Outcome.Success(Unit)
private val SAVED = Outcome.Success(Saved())

class SshjFilesTest {
    @TempDir
    lateinit var home: Path

    private fun files(work: suspend (RemoteFiles) -> Unit) = onLink(home) { _, link -> work(link.files) }

    private fun put(name: String, text: String): Path = Files.writeString(home.resolve(name), text)

    private fun permissions(path: Path) = PosixFilePermissions.toString(Files.getPosixFilePermissions(path))

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

    private fun assertOnly(vararg names: String) =
        assertEquals(names.toSet(), Files.list(home).use { all -> all.map { "${it.fileName}" }.toList() }.toSet())

    @Test
    fun factsFollowALinkAndAListingNamesIt() = files { remote ->
        val file = put("a \uD83D\uDC4B.txt", "12345")
        Files.createSymbolicLink(home.resolve("link"), file)
        Files.createDirectory(home.resolve("folder"))

        val facts = assertNotNull(remote.stat("$home/link").getOrNull())
        assertEquals(RemoteKind.File to 5L, facts.kind to facts.size)
        assertEquals(Files.getLastModifiedTime(file).toMillis() / 1000, facts.modifiedAtMillis / 1000)

        val listed = remote.list("$home").toList().flatMap { it.getOrNull().orEmpty() }
        assertEquals(
            mapOf("a \uD83D\uDC4B.txt" to RemoteKind.File, "link" to RemoteKind.Link, "folder" to RemoteKind.Folder),
            listed.associate { it.name to it.kind },
        )
        assertEquals("$home/link", listed.single { it.name == "link" }.path)
    }

    @Test
    fun aPathIsResolvedThroughLinksAndUpwardStepsOrNotAtAll() = files { remote ->
        val real = Files.createDirectories(home.resolve("real/sub")).toRealPath()
        Files.writeString(real.resolve("a.txt"), "x")
        Files.createSymbolicLink(home.resolve("way"), real)
        Files.createSymbolicLink(home.resolve("nowhere"), home.resolve("gone"))
        assertEquals(Outcome.Success("$real/a.txt"), remote.resolve("$home/way/../sub/a.txt"))
        assertEquals(Outcome.Success("$real"), remote.resolve("$home/way"))
        listOf("gone", "way/gone", "gone/deeper", "nowhere").forEach {
            assertEquals(FileError.NotFound, remote.resolve("$home/$it").errorOrNull(), it)
        }
    }

    @Test
    fun aFolderInThePlaceOfTheFileIsAConflict() = files { remote ->
        Files.createDirectory(home.resolve("a"))
        assertEquals(FileError.Changed, remote.replace("$home/a", ByteArray(1), sha256("mine")).errorOrNull())
        assertEquals(FileError.Changed, remote.replace("$home/a", ByteArray(1), null).errorOrNull())
        assertOnly("a")
    }

    @Test
    fun aLongFolderArrivesInPages() = files { remote ->
        repeat(450) { put("f$it", "") }
        val pages = remote.list("$home").toList().map { it.getOrNull().orEmpty() }
        assertEquals(listOf(200, 200, 50), pages.map { it.size })
        assertEquals(450, pages.flatten().distinctBy { it.name }.size)
        assertEquals(200, remote.list("$home").first().getOrNull()?.size)
        assertEquals(450, remote.list("$home").toList().sumOf { it.getOrNull().orEmpty().size })
    }

    @Test
    fun aRangeEndsWithTheFile() = files { remote ->
        val text = "0123456789".repeat(10_000)
        put("big", text)
        suspend fun read(offset: Long, length: Int) = remote.read("$home/big", offset, length).getOrNull()
        assertContentEquals(text.encodeToByteArray(), read(0, Int.MAX_VALUE))
        assertContentEquals("345".encodeToByteArray(), read(3, 3))
        assertContentEquals("89".encodeToByteArray(), read(99_998, 10))
        assertContentEquals(ByteArray(0), read(100_000, 10))
        assertContentEquals(ByteArray(0), read(100_001, 10))
        assertContentEquals(ByteArray(0), read(0, 0))
    }

    @Test
    fun aNewFileIsPrivateAndNeverReplacesOneThatAppeared() = files { remote ->
        assertEquals(SAVED, remote.replace("$home/new", "one".encodeToByteArray(), null))
        assertEquals("one", Files.readString(home.resolve("new")))
        assertEquals("rw-------", permissions(home.resolve("new")))
        assertEquals(FileError.Changed, remote.replace("$home/new", "two".encodeToByteArray(), null).errorOrNull())
        assertEquals("one", Files.readString(home.resolve("new")))
        assertOnly("new")
    }

    @Test
    fun aReplacedFileKeepsItsPermissionsAndTheLinkToIt() = files { remote ->
        val file = put("script.sh", "old")
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwxr-x---"))
        Files.createSymbolicLink(home.resolve("link"), file)
        val text = "n\u00e9w".repeat(20_000)
        assertEquals(SAVED, remote.replace("$home/link", text.encodeToByteArray(), sha256("old")))
        assertEquals(text, Files.readString(file))
        assertEquals("rwxr-x---", permissions(file))
        assertEquals(true, Files.isSymbolicLink(home.resolve("link")))
        assertOnly("script.sh", "link")
    }

    @Test
    fun aFileThatChangedOrWentAwayIsLeftAlone() = files { remote ->
        put("a", "theirs")
        assertEquals(FileError.Changed, remote.replace("$home/a", ByteArray(1), sha256("mine")).errorOrNull())
        assertEquals(FileError.Changed, remote.replace("$home/gone", ByteArray(1), sha256("mine")).errorOrNull())
        assertEquals("theirs", Files.readString(home.resolve("a")))
        assertOnly("a")
    }

    @Test
    fun foldersAreMadeForTheOwnerOnlyWithTheirParents() = files { remote ->
        assertEquals(DONE, remote.createFolder("$home/x/y/z"))
        assertEquals("rwx------", permissions(home.resolve("x/y/z")))
        assertEquals("rwx------", permissions(home.resolve("x")))
        assertEquals(DONE, remote.createFolder("$home/x/y/z/"))
    }

    @Test
    fun failuresHaveNames() = files { remote ->
        Files.setPosixFilePermissions(put("secret", "x"), emptySet())
        assertEquals(FileError.NotFound, remote.stat("$home/none").errorOrNull())
        assertEquals(FileError.NotFound, remote.list("$home/none").first().errorOrNull())
        assertEquals(FileError.NotAllowed, remote.read("$home/secret", 0, 1).errorOrNull())
        assertEquals(FileError.NotFound, remote.stat("$home\u0000/secret").errorOrNull())
    }

    @Test
    fun manyRequestsShareTheOneChannel() = files { remote ->
        repeat(20) { put("f$it", "$it") }
        coroutineScope {
            val read = List(20) { async { remote.read("$home/f$it", 0, 9).getOrNull()?.decodeToString() } }.awaitAll()
            assertEquals(List(20) { "$it" }, read)
        }
    }

    @Test
    fun aClosedLinkIsNotAMissingFile() = onLink(home) { _, link ->
        link.close()
        assertEquals(FileError.Host(HostError.NotConnected), link.files.stat("$home").errorOrNull())
    }

    @Test
    fun anOpenFileStaysTheSameFileWhereverItsPathLeadsLater() = files { remote ->
        val project = home.toRealPath()
        val file = put("a.txt", "of the project")
        val secret = put("secret", "of the computer")
        val read = remote.withFile("$home/a.txt") { opened ->
            assertEquals("$project/a.txt", opened.realPath)
            Files.delete(file)
            Files.createSymbolicLink(file, secret)
            assertEquals(14L, opened.stat().getOrNull()?.size)
            val first = assertNotNull(opened.read(0, 7).getOrNull())
            opened.read(7, 100).map { (first + it).decodeToString() }
        }
        assertEquals(Outcome.Success("of the project"), read)
    }

    @Test
    fun aFileOpenedThroughALinkIsNamedByWhatItIs() = files { remote ->
        val secret = put("secret", "x").toRealPath()
        Files.createSymbolicLink(home.resolve("innocent.txt"), secret)
        val named = remote.withFile("$home/innocent.txt") { Outcome.Success(it.realPath) }
        assertEquals(Outcome.Success("$secret"), named)
    }

    @Test
    fun onlyAPlainFileIsOpened() = files { remote ->
        Files.createDirectory(home.resolve("folder"))
        val nothing: suspend (OpenedFile) -> Outcome<Unit, FileError> = { error("must not be opened") }
        assertEquals(FileError.NotAllowed, remote.withFile("$home/folder", nothing).errorOrNull())
        assertEquals(FileError.NotFound, remote.withFile("$home/none", nothing).errorOrNull())
    }

    @Test
    fun aFailureWhileAFileIsOpenIsPassedOnAndManyOpensLeaveNoHandle() = files { remote ->
        put("a.txt", "x")
        // OpenSSH gives out at most 1,024 files or handles at a time, so a leak ends in a refusal.
        repeat(1_100) {
            val refused = remote.withFile("$home/a.txt") { Outcome.Failure(FileError.Changed) }
            assertEquals(Outcome.Failure(FileError.Changed), refused)
        }
    }

    @Test
    fun deletingTakesTheLinkAndNeverWhatItLeadsToOrAFolder() = files { remote ->
        val kept = put("kept", "x")
        put("backup", "old")
        Files.createSymbolicLink(home.resolve("link"), kept)
        Files.createDirectory(home.resolve("folder"))
        assertEquals(DONE, remote.delete("$home/backup"))
        assertEquals(DONE, remote.delete("$home/link"))
        assertNotNull(remote.delete("$home/folder").errorOrNull())
        assertEquals(FileError.NotFound, remote.delete("$home/none").errorOrNull())
        assertOnly("kept", "folder")
    }
}

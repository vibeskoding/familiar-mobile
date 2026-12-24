package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.host.files.FileError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class FakeRemoteFilesTest {
    private val files = FakeRemoteFiles(mutableMapOf("/p/a" to byteArrayOf(1, 2, 3)))

    @Test
    fun anOpenFileKeepsItsContent() = runTest {
        val read = files.withFile("/p/a") { opened ->
            files.contents["/p/a"] = byteArrayOf(9)
            assertEquals("/p/a", opened.realPath)
            opened.read(1, 5)
        }
        assertContentEquals(byteArrayOf(2, 3), (read as Outcome.Success).value)
        val missing = files.withFile("/p/b") { Outcome.Success(Unit) }
        assertEquals(FileError.NotFound, missing.errorOrNull())
    }

    @Test
    fun aDeletedFileIsGone() = runTest {
        assertEquals(Outcome.Success(Unit), files.delete("/p/a"))
        assertEquals(FileError.NotFound, files.delete("/p/a").errorOrNull())
    }
}

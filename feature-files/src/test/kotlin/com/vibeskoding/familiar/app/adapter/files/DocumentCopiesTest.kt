package com.vibeskoding.familiar.app.adapter.files

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.CopyError
import com.vibeskoding.familiar.host.files.FileError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val AUTHORITY = "documents.test"
private const val PLACE = "content://$AUTHORITY/document/copy"

/** A place of the picker with one document, [file]. */
class OneDocument : ContentProvider() {
    lateinit var file: File

    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method == "android:deleteDocument") file.delete()
        return null
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ) = null

    override fun getType(uri: Uri) = null

    override fun insert(uri: Uri, values: ContentValues?) = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class DocumentCopiesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun prepare() {
        file = folder.newFile("copy").apply { writeText("what was here before, and longer") }
        Robolectric.setupContentProvider(OneDocument::class.java, AUTHORITY).file = file
    }

    private fun TestScope.copies(): DocumentCopies {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        return DocumentCopies(resolver, UnconfinedTestDispatcher(testScheduler))
    }

    private fun bytes(vararg windows: ByteArray): Flow<Outcome<ByteArray, FileError>> =
        flow { windows.forEach { emit(Outcome.Success(it)) } }

    @Test
    fun theCopyHoldsExactlyTheBytes() = runTest {
        val all = ByteArray(600) { it.toByte() }
        val first = all.copyOf(256)
        val result = copies().write(PLACE, bytes(first, all.copyOfRange(256, 600)))
        assertEquals(Outcome.Success(Unit), result)
        assertContentEquals(all, file.readBytes())
    }

    @Test
    fun anEmptyFileIsACopyToo() = runTest {
        assertEquals(Outcome.Success(Unit), copies().write(PLACE, bytes()))
        assertEquals(0, file.length())
    }

    @Test
    fun aFileThatDidNotArriveWholeLeavesNothing() = runTest {
        val broken = flowOf(Outcome.Success(byteArrayOf(1)), Outcome.Failure(FileError.Changed))
        val result = copies().write(PLACE, broken)
        assertEquals(Outcome.Failure(CopyError.Unread(FileError.Changed)), result)
        assertFalse(file.exists())
    }

    @Test
    fun aCancelledCopyLeavesNothing() = runTest {
        val started = CompletableDeferred<Unit>()
        val endless = flow<Outcome<ByteArray, FileError>> {
            emit(Outcome.Success(byteArrayOf(1)))
            started.complete(Unit)
            CompletableDeferred<Unit>().await()
        }
        val copying = launch { copies().write(PLACE, endless) }
        started.await()
        assertTrue(file.exists())
        copying.cancel()
        copying.join()
        assertFalse(file.exists())
    }

    @Test
    fun aPlaceThatIsGoneTakesNothing() = runTest {
        file.parentFile?.deleteRecursively()
        assertEquals(Outcome.Failure(CopyError.Unwritten), copies().write(PLACE, bytes(byteArrayOf(1))))
    }
}

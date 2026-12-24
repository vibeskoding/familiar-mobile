package com.vibeskoding.familiar.app.adapter.files

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.Messenger
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.files.LocalHost
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.Located
import com.vibeskoding.familiar.host.files.PictureError
import com.vibeskoding.familiar.host.files.PictureSource
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.WINDOW_BYTES
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.Executor
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeBytes
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val FULL = 0xFF.toByte()
private val BOX = PixelSize(4, 2)

/** Plays the decoder process: [onRequest] answers, says nothing, or lets the connection drop. */
private class DecoderContext(
    base: Context,
    private val onRequest: (PictureRequest, ServiceConnection) -> PictureAnswer?,
) : ContextWrapper(base) {
    val instances = mutableListOf<String>()
    var bound = 0

    override fun bindIsolatedService(
        service: Intent,
        flags: Int,
        instanceName: String,
        executor: Executor,
        conn: ServiceConnection,
    ): Boolean {
        instances += instanceName
        bound++
        val process = Messenger(
            Handler(Looper.getMainLooper()) { message ->
                val request = checkNotNull(PictureRequest.from(message.data))
                onRequest(request, conn)?.let { message.replyTo.send(it.toMessage()) }
                true
            },
        )
        conn.onServiceConnected(ComponentName(this, PictureService::class.java), process.binder)
        return true
    }

    override fun unbindService(conn: ServiceConnection) {
        bound--
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IsolatedPictureDecoderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var context: DecoderContext

    private fun source(bytes: ByteArray = byteArrayOf(1, 2, 3), size: Long = bytes.size.toLong()) =
        PictureSource(FileFormat.Png, size, flowOf(Outcome.Success(bytes)))

    /** Decodes [source] [times] times with one decoder and returns the last result. */
    private suspend fun TestScope.decode(
        source: PictureSource = source(),
        times: Int = 1,
        onRequest: (PictureRequest, ServiceConnection) -> PictureAnswer?,
    ): Outcome<Picture, PictureError> {
        context = DecoderContext(ApplicationProvider.getApplicationContext(), onRequest)
        val decoder = IsolatedPictureDecoder(context, StandardTestDispatcher(testScheduler))
        return List(times) {
            val result = async { decoder.decode(source, BOX) }
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()
            result.await().also { assertEquals(0, context.bound) }
        }.last()
    }

    private fun problemOf(outcome: Outcome<Picture, PictureError>) =
        assertIs<PictureError.Undecoded>(outcome.errorOrNull()).problem

    @Test
    fun thePixelsOfTheAnswerBecomeThePicture() = runTest {
        var seen = byteArrayOf()
        val picture = decode { request, _ ->
            seen = ByteArray(request.length).also { request.input.mapReadOnly().get(it) }
            request.output.mapReadWrite().put(byteArrayOf(0, FULL, 0, FULL))
            PictureAnswer.Done(PixelSize(1, 1))
        }.getOrNull()
        assertEquals(listOf<Byte>(1, 2, 3), seen.toList())
        assertEquals(PixelSize(1, 1), picture?.size)
        assertEquals(Color.GREEN, assertIs<BitmapPicture>(picture).bitmap.getPixel(0, 0))
    }

    @Test
    fun aForgedSizeIsRejected() = runTest {
        listOf(PixelSize(5, 1), PixelSize(1, 3), PixelSize(0, 0), PixelSize(-4, -2)).forEach { forged ->
            assertEquals(PictureProblem.Broken, problemOf(decode { _, _ -> PictureAnswer.Done(forged) }))
        }
    }

    @Test
    fun aDecoderThatCrashesLeavesTheAppWithAnAnswer() = runTest {
        val outcome = decode { _, connection ->
            connection.onServiceDisconnected(null)
            null
        }
        assertEquals(PictureProblem.Broken, problemOf(outcome))
    }

    @Test
    fun aDecoderThatNeverAnswersIsLeft() = runTest {
        assertEquals(PictureProblem.TookTooLong, problemOf(decode { _, _ -> null }))
    }

    @Test
    fun everyPictureGetsItsOwnProcess() = runTest {
        decode(times = 3) { _, _ -> PictureAnswer.Done(PixelSize(1, 1)) }
        assertEquals(3, context.instances.distinct().size)
    }

    @Test
    fun aFileThatGrewIsCutAtItsOldSize() = runTest {
        var length = 0
        decode(source(byteArrayOf(1, 2, 3), size = 2)) { request, _ ->
            length = request.length
            PictureAnswer.Done(PixelSize(1, 1))
        }
        assertEquals(2, length)
    }

    @Test
    fun aFailedReadStartsNoDecoder() = runTest {
        val source = PictureSource(FileFormat.Png, 3, flowOf(Outcome.Failure(FileError.NotFound)))
        val outcome = decode(source) { _, _ -> null }
        assertEquals(PictureError.Unread(FileError.NotFound), outcome.errorOrNull())
        assertTrue(context.instances.isEmpty())
    }

    /** The bytes fill the block exactly, so only a decoder that listens to the end hears that they are not allowed. */
    @Test
    fun aLinkPutInPlaceWhileThePictureIsReadStartsNoDecoder() = runTest {
        listOf(1, WINDOW_BYTES, WINDOW_BYTES + 1).forEach { size ->
            val home = folder.newFolder().toPath().toRealPath()
            val picture = home.resolve("app").createDirectories().resolve("a.png").apply { writeBytes(ByteArray(size)) }
            val secret = home.resolve(".claude").createDirectories().resolve("a").apply { writeBytes(ByteArray(size)) }
            val host = LocalHost(mapOf("HOME" to home.toString()))
            val files = assertNotNull(ProjectFiles.open(host, "$home/app", CliPlaces()).getOrNull())
            val entry = assertIs<Located.Readable>(files.locate(picture.toString()).getOrNull()).entry
            host.files.beforeRead = {
                if (host.files.reads.isEmpty()) {
                    picture.deleteExisting()
                    picture.createSymbolicLinkPointingTo(secret)
                }
            }
            val source = PictureSource(FileFormat.Png, entry.node.size, files.wholeOf(entry))
            val outcome = decode(source) { _, _ -> PictureAnswer.Done(PixelSize(1, 1)) }
            assertEquals(PictureError.Unread(FileError.Changed), outcome.errorOrNull(), "$size bytes")
            assertTrue(context.instances.isEmpty())
        }
    }

    @Test
    fun aFileAboveTheLimitStartsNoDecoder() = runTest {
        val outcome = decode(source(size = MAX_PICTURE_BYTES + 1)) { _, _ -> null }
        assertEquals(PictureProblem.TooLarge, problemOf(outcome))
        assertTrue(context.instances.isEmpty())
    }
}

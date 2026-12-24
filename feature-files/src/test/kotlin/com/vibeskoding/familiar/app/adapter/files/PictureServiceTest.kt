package com.vibeskoding.familiar.app.adapter.files

import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SharedMemory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val WAIT_SECONDS = 10L
private const val LIMIT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureServiceTest {
    private val service = Robolectric.buildService(PictureService::class.java).create().get()
    private val answers = LinkedBlockingQueue<PictureAnswer>()
    private val replies = HandlerThread("replies").apply { start() }
    private var ended = 0

    @After
    fun stop() {
        service.endProcess = {}
        service.onDestroy()
        replies.quit()
    }

    private fun png(width: Int, height: Int): ByteArray = ByteArrayOutputStream().also {
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
    }.toByteArray()

    private fun request(bytes: ByteArray, box: PixelSize): PictureRequest {
        val input = SharedMemory.create(null, bytes.size)
        input.mapReadWrite().put(bytes)
        val output = SharedMemory.create(null, box.width * box.height * 4)
        return PictureRequest("image/png", input, bytes.size, output, box)
    }

    private fun ask(request: PictureRequest) {
        service.endProcess = { ended++ }
        val target = Messenger(service.onBind(Intent()))
        val message = Message.obtain().apply {
            data = request.toBundle()
            replyTo = Messenger(Handler(replies.looper) { answers.add(PictureAnswer.from(it)) })
        }
        target.send(message)
    }

    private fun answer(): PictureAnswer? = answers.poll(WAIT_SECONDS, TimeUnit.SECONDS)

    @Test
    fun aPictureIsDecodedNoLargerThanItsBox() {
        ask(request(png(40, 20), PixelSize(10, 10)))
        assertEquals(PictureAnswer.Done(PixelSize(10, 5)), answer())
        assertEquals(0, ended)
    }

    @Test
    fun aDamagedPictureIsReported() {
        val bytes = png(40, 20)
        ask(request(bytes.copyOf(bytes.size / 2), PixelSize(10, 10)))
        assertEquals(PictureAnswer.Failed(PictureProblem.Broken), answer())
    }

    @Test
    fun aDecodeThatRunsForFiveSecondsEndsItsProcess() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        service.decode = {
            started.countDown()
            release.await(WAIT_SECONDS, TimeUnit.SECONDS)
            PictureAnswer.Failed(PictureProblem.Broken)
        }
        ask(request(png(1, 1), PixelSize(1, 1)))
        started.await(WAIT_SECONDS, TimeUnit.SECONDS)
        val main = shadowOf(Looper.getMainLooper())
        main.idleFor(Duration.ofMillis(LIMIT_MILLIS - 1))
        assertEquals(0, ended)
        assertNull(answers.poll())
        main.idleFor(Duration.ofMillis(1))
        assertEquals(1, ended)
        assertEquals(PictureAnswer.Failed(PictureProblem.TookTooLong), answer())
        release.countDown()
    }

    @Test
    fun theProcessEndsWithItsPicture() {
        ask(request(png(1, 1), PixelSize(1, 1)))
        assertEquals(PictureAnswer.Done(PixelSize(1, 1)), answer())
        service.onDestroy()
        assertEquals(1, ended)
    }

    @Test
    fun anUnknownAnswerIsABrokenPicture() {
        val unknown = Message.obtain(null, 99, 1, 1)
        assertEquals(PictureAnswer.Failed(PictureProblem.Broken), PictureAnswer.from(unknown))
        PictureProblem.entries.map(PictureAnswer::Failed).forEach {
            assertEquals(it, PictureAnswer.from(it.toMessage()))
        }
    }
}

package com.vibeskoding.familiar.app.adapter.files

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.SharedMemory
import android.system.ErrnoException
import android.system.OsConstants
import androidx.core.graphics.createBitmap
import com.vibeskoding.familiar.core.document.BYTES_PER_PIXEL
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.document.fittedInto
import com.vibeskoding.familiar.core.document.isAnswerFor
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.host.files.PictureDecoder
import com.vibeskoding.familiar.host.files.PictureError
import com.vibeskoding.familiar.host.files.PictureSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Largest file that is handed to the decoder: its bytes are in the memory of the phone all at once. */
internal const val MAX_PICTURE_BYTES: Long = 100L * 1024 * 1024

/** Longest side of a decoded picture; it bounds the memory of one that is drawn on a very large window. */
private const val MAX_SIDE = 4096

/** The start of the process and [DECODE_LIMIT]; a decoder that is taken over may never answer. */
private val ANSWER_LIMIT: Duration = DECODE_LIMIT + 5.seconds

/** A decoded picture of the app's own process. */
internal class BitmapPicture(val bitmap: Bitmap) : Picture {
    override val size: PixelSize = PixelSize(bitmap.width, bitmap.height)
}

/**
 * Decodes each picture in a new process of [PictureService], one at a time. Both blocks of shared memory belong to the
 * app and have a fixed size, so the decoder can only change pixels in them.
 */
internal class IsolatedPictureDecoder(private val context: Context, private val compute: CoroutineDispatcher) :
    PictureDecoder {
    private val oneAtATime = Mutex()
    private val names = AtomicLong()

    override suspend fun decode(source: PictureSource, box: PixelSize): Outcome<Picture, PictureError> {
        if (source.size !in 1..MAX_PICTURE_BYTES) return undecoded(PictureProblem.TooLarge)
        val limits = box.fittedInto(PixelSize(MAX_SIDE, MAX_SIDE))
        return oneAtATime.withLock {
            withContext(compute) {
                try {
                    decodeShared(source, limits)
                } catch (_: ErrnoException) {
                    // The phone has no memory left for this picture.
                    undecoded(PictureProblem.TooLarge)
                }
            }
        }
    }

    private suspend fun decodeShared(source: PictureSource, box: PixelSize): Outcome<Picture, PictureError> =
        SharedMemory.create(null, source.size.toInt()).use { input ->
            input.fill(source).flatMap { length ->
                SharedMemory.create(null, (box.pixels * BYTES_PER_PIXEL).toInt()).use { output ->
                    val request = PictureRequest(source.format.mimeType, input, length, output, box)
                    when (val answer = ask(request)) {
                        is PictureAnswer.Failed -> undecoded(answer.problem)
                        is PictureAnswer.Done -> output.pictureOf(answer.size, box)
                    }
                }
            }
        }

    /**
     * Copies [source] in and locks the block; returns how many bytes came. A file that grew is cut at its old size.
     * A full block does not end it: only the end of [source] says whether the bytes may be used.
     */
    private suspend fun SharedMemory.fill(source: PictureSource): Outcome<Int, PictureError> {
        val block = mapReadWrite()
        try {
            var problem: PictureError? = null
            source.bytes.collect { window ->
                when (window) {
                    is Outcome.Success -> block.put(window.value, 0, minOf(window.value.size, block.remaining()))
                    is Outcome.Failure -> problem = PictureError.Unread(window.error)
                }
            }
            return problem?.let { Outcome.Failure(it) } ?: Outcome.Success(block.position())
        } finally {
            SharedMemory.unmap(block)
            setProtect(OsConstants.PROT_READ)
        }
    }

    private suspend fun ask(request: PictureRequest): PictureAnswer {
        val exchange = Exchange(request)
        val intent = Intent(context, PictureService::class.java)
        val name = "picture-${names.incrementAndGet()}"
        return try {
            context.bindIsolatedService(intent, Context.BIND_AUTO_CREATE, name, context.mainExecutor, exchange)
            withTimeoutOrNull(ANSWER_LIMIT) { exchange.answer.await() }
                ?: PictureAnswer.Failed(PictureProblem.TookTooLong)
        } finally {
            context.unbindService(exchange)
        }
    }

    /** The picture in this block, unless the decoder claims a size that it was not asked for (US-063.5). */
    private fun SharedMemory.pictureOf(claimed: PixelSize, box: PixelSize): Outcome<Picture, PictureError> {
        if (!claimed.isAnswerFor(box, size.toLong())) return undecoded(PictureProblem.Broken)
        val pixels = mapReadOnly()
        try {
            val bitmap = createBitmap(claimed.width, claimed.height)
            bitmap.copyPixelsFromBuffer(pixels)
            return Outcome.Success(BitmapPicture(bitmap))
        } finally {
            SharedMemory.unmap(pixels)
        }
    }

    private fun undecoded(problem: PictureProblem) = Outcome.Failure(PictureError.Undecoded(problem))
}

/** One question to one decoder process; the first answer counts, and a process that ends has answered. */
private class Exchange(private val request: PictureRequest) : ServiceConnection {
    val answer = CompletableDeferred<PictureAnswer>()

    private val replies = Messenger(
        Handler(Looper.getMainLooper()) { message -> answer.complete(PictureAnswer.from(message)) },
    )

    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        val message = Message.obtain().apply {
            data = request.toBundle()
            replyTo = replies
        }
        try {
            Messenger(service).send(message)
        } catch (_: RemoteException) {
            crashed()
        }
    }

    override fun onServiceDisconnected(name: ComponentName?) = crashed()

    override fun onBindingDied(name: ComponentName?) = crashed()

    private fun crashed() {
        answer.complete(PictureAnswer.Failed(PictureProblem.Broken))
    }
}

/** The MIME type Android knows the pictures of this format by. */
private val FileFormat.mimeType: String get() = "image/" + title.lowercase()

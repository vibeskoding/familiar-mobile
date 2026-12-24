package com.vibeskoding.familiar.app.adapter.files

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import com.vibeskoding.familiar.core.document.PictureProblem
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A decode that still runs after this long is ended with its process (US-063.4). */
internal val DECODE_LIMIT: Duration = 5.seconds

/**
 * The isolated decoder (SR-45): the manifest gives it a process without files, network, keys and permissions. Each
 * picture gets a process of its own, which ends with the picture or at [DECODE_LIMIT].
 */
class PictureService : Service() {
    private val worker = HandlerThread("pictures")
    private val main = Handler(Looper.getMainLooper())

    /** Replaced by tests, which share their process with the service. */
    internal var decode: (PictureRequest) -> PictureAnswer = ::decodePicture
    internal var endProcess: () -> Unit = { Process.killProcess(Process.myPid()) }

    override fun onBind(intent: Intent?): IBinder {
        worker.start()
        return Messenger(Handler(worker.looper, ::onRequest)).binder
    }

    override fun onDestroy() {
        worker.quit()
        endProcess()
    }

    private fun onRequest(message: Message): Boolean {
        val replyTo = message.replyTo
        val request = PictureRequest.from(message.data)
        if (replyTo != null && request != null) answerInTime(request, replyTo)
        return true
    }

    private fun answerInTime(request: PictureRequest, replyTo: Messenger) {
        val timeout = Runnable {
            replyTo.answer(PictureAnswer.Failed(PictureProblem.TookTooLong))
            endProcess()
        }
        main.postDelayed(timeout, DECODE_LIMIT.inWholeMilliseconds)
        val answer = decode(request)
        main.removeCallbacks(timeout)
        replyTo.answer(answer)
    }

    private fun Messenger.answer(answer: PictureAnswer) = try {
        send(answer.toMessage())
    } catch (_: RemoteException) {
        // The app is gone, and Android ends this process with it.
        stopSelf()
    }
}

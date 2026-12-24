package com.vibeskoding.familiar.app.adapter.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.host.update.ReleaseInstaller
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.security.DigestOutputStream
import java.security.MessageDigest

private const val ACTION_STATUS = "com.vibeskoding.familiar.UPDATE_STATUS"
private const val APK_NAME = "update.apk"

/**
 * Installs the verified file through Android's `PackageInstaller`. Android asks the person at most once; the app never
 * asks for a silent install. The bytes are hashed again while they are handed over, so a file that changed after its
 * check is not installed.
 */
class SessionInstaller(
    private val context: Context,
    private val folder: ReleaseFolder,
    private val io: CoroutineDispatcher,
) : ReleaseInstaller {
    private val installer = context.packageManager.packageInstaller

    // reason: Android refuses a session with these two; the person gets the typed reason
    @Suppress("SwallowedException")
    override suspend fun install(manifest: UpdateManifest): UpdateFailure {
        if (!context.packageManager.canRequestPackageInstalls()) return UpdateFailure.NotAllowed
        return try {
            val sessionId = runInterruptible(io) { filledSession(manifest) }
            if (sessionId == null) UpdateFailure.WrongFile else commit(sessionId)
        } catch (_: IOException) {
            UpdateFailure.NoSpace
        } catch (_: SecurityException) {
            UpdateFailure.Blocked
        }
    }

    /** The id of a session that holds exactly the file of [manifest], or null when the file is another one. */
    private fun filledSession(manifest: UpdateManifest): Int? {
        val parameters = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(manifest.file.packageName)
            setSize(manifest.file.sizeBytes)
        }
        val sessionId = installer.createSession(parameters)
        var filled = false
        try {
            filled = write(sessionId, manifest) == manifest.file.sha256
        } finally {
            if (!filled) installer.abandonSession(sessionId)
        }
        return sessionId.takeIf { filled }
    }

    private fun write(sessionId: Int, manifest: UpdateManifest): String {
        val digest = MessageDigest.getInstance("SHA-256")
        installer.openSession(sessionId).use { session ->
            session.openWrite(APK_NAME, 0, manifest.file.sizeBytes).use { output ->
                folder.finished(manifest.file).inputStream().use { it.copyTo(DigestOutputStream(output, digest)) }
                session.fsync(output)
            }
        }
        return digest.digest().toHexString()
    }

    /** Waits for Android's answer. After a success this process is gone, so only a refusal comes back. */
    private suspend fun commit(sessionId: Int): UpdateFailure {
        val answer = CompletableDeferred<UpdateFailure>()
        val receiver = StatusReceiver(sessionId, answer)
        context.registerReceiver(receiver, IntentFilter(ACTION_STATUS), Context.RECEIVER_NOT_EXPORTED)
        try {
            installer.openSession(sessionId).use { it.commit(statusIntent(sessionId).intentSender) }
            return answer.await()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    /** Mutable because Android adds the status to it; it can reach only this app. */
    private fun statusIntent(sessionId: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        sessionId,
        Intent(ACTION_STATUS).setPackage(context.packageName),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )
}

/** Shows Android's question when there is one, and completes [answer] with the reason of a refusal. */
private class StatusReceiver(private val sessionId: Int, private val answer: CompletableDeferred<UpdateFailure>) :
    BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != sessionId) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            answer.complete(installFailureOf(status))
        }
    }
}

/** What a status of `PackageInstaller` means for the person. */
internal fun installFailureOf(status: Int): UpdateFailure = when (status) {
    PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateFailure.Cancelled
    PackageInstaller.STATUS_FAILURE_BLOCKED -> UpdateFailure.Blocked
    PackageInstaller.STATUS_FAILURE_CONFLICT -> UpdateFailure.Conflict
    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> UpdateFailure.Incompatible
    PackageInstaller.STATUS_FAILURE_INVALID -> UpdateFailure.WrongFile
    PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateFailure.NoSpace
    else -> UpdateFailure.Unknown
}

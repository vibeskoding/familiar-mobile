package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.FileError
import net.schmizz.sshj.sftp.Response.StatusCode
import net.schmizz.sshj.sftp.SFTPException
import java.io.IOException
import java.util.concurrent.TimeoutException

/** Maps the failures of the SFTP client to typed errors. */
internal object SftpFailures {
    /** Why a request failed; [connected] tells a broken link from a refusal. */
    fun of(failure: IOException, connected: Boolean): FileError {
        val causes = generateSequence<Throwable>(failure) { it.cause }
        return when {
            !connected -> FileError.Host(HostError.NotConnected)
            causes.any { it is TimeoutException } -> FileError.Host(HostError.TimedOut)
            else -> ofStatus((failure as? SFTPException)?.statusCode ?: StatusCode.UNKNOWN)
        }
    }

    private fun ofStatus(status: StatusCode): FileError =
        meanings[status] ?: FileError.Host(HostError.Failed("file request: $status"))

    /** The answers a person can act on; every other one is shown as it came. */
    private val meanings: Map<StatusCode, FileError> = mapOf(
        StatusCode.NO_SUCH_FILE to FileError.NotFound,
        StatusCode.NO_SUCH_PATH to FileError.NotFound,
        StatusCode.PERMISSION_DENIED to FileError.NotAllowed,
        StatusCode.WRITE_PROTECT to FileError.NotAllowed,
        StatusCode.FILE_ALREADY_EXISTS to FileError.Changed,
        StatusCode.NO_SPACE_ON_FILESYSTEM to FileError.NoSpace,
        StatusCode.QUOTA_EXCEEDED to FileError.NoSpace,
    )
}

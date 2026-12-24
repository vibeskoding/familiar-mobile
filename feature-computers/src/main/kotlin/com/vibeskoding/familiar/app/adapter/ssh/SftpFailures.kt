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

    private fun ofStatus(status: StatusCode): FileError = when (status) {
        StatusCode.NO_SUCH_FILE, StatusCode.NO_SUCH_PATH -> FileError.NotFound
        StatusCode.PERMISSION_DENIED, StatusCode.WRITE_PROTECT -> FileError.NotAllowed
        StatusCode.FILE_ALREADY_EXISTS -> FileError.Changed
        StatusCode.NO_SPACE_ON_FILESYSTEM, StatusCode.QUOTA_EXCEEDED -> FileError.NoSpace
        else -> FileError.Host(HostError.Failed("file request: $status"))
    }
}

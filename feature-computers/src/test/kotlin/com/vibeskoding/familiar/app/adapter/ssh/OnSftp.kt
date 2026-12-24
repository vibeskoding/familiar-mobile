package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.sftp.SFTPEngine
import java.nio.file.Path
import kotlin.test.assertNotNull

/** Runs [work] on the bare SFTP channel of a test computer whose home is [home]. */
internal fun onSftp(
    home: Path,
    sftpOptions: String = "",
    io: CoroutineDispatcher = Dispatchers.IO,
    work: (SFTPEngine) -> Unit,
) {
    val phone = ecKey()
    val hostKey = ecKey()
    TestComputer(home, listOf(hostKey), phone, sftpOptions = sftpOptions).use { computer ->
        var client: SSHClient? = null
        val connector = SshjConnector(
            identity = { Outcome.Success(phone) },
            io = io,
            linkOf = { opened, dispatcher -> SshjLink(opened, dispatcher).also { client = opened } },
        )
        runBlocking {
            val link = assertNotNull(connector.connect(computer.address, hostKey.asHostKey()).getOrNull())
            try {
                SFTPEngine(client).init().use(work)
            } finally {
                link.close()
            }
        }
    }
}

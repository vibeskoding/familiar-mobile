package com.vibeskoding.familiar.app.journey

import com.vibeskoding.familiar.app.AndroidPlatform
import com.vibeskoding.familiar.app.presentation.terminal.PhoneActions
import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalDisplay
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.MutableStateFlow
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import java.nio.file.Path
import java.util.Base64

private const val COLUMNS = 80
private const val ROWS = 24

/** A fake host that lets in the key of the software store, which stands in for the key store of the phone. */
internal fun startFakeHost(): FakeHost {
    SoftwareKeyStore.install()
    val public = SoftwareKeyStore.pair.public
    val blob = Base64.getEncoder().encodeToString(Buffer.PlainBuffer().putPublicKey(public).compactData)
    val root = checkNotNull(System.getProperty("familiar.repository")) { "the build names the repository" }
    return FakeHost.start(Path.of(root), "${KeyType.fromKey(public)} $blob familiar-test")
}

/** Adds [host] as a computer whose key the person accepted, and returns its id. */
internal suspend fun AndroidPlatform.addComputer(host: FakeHost): Long {
    val (type, key) = host.hostKey.trim().split(' ')
    val address = SshAddress("127.0.0.1", host.port, FakeHost.USER)
    val saved = computers.add(NewComputer("Desk", address)) as Outcome.Success
    computers.pin(saved.value.id, HostKey(type, Base64.getDecoder().decode(key)))
    return saved.value.id
}

/** What the person types on the keyboard. */
internal fun TerminalModel.typed(text: String) = typed(text.encodeToByteArray())

/** Draws nothing: the state holder reads the question on a screen of its own. */
internal class BlindDisplay(events: DisplayEvents) : TerminalDisplay {
    init {
        events.resized(TerminalSize(COLUMNS, ROWS))
    }

    override val isCtrlHeld = MutableStateFlow(false)

    override fun draw(bytes: ByteArray) = Unit

    override fun press(key: TerminalKey) = Unit

    override fun toggleCtrl() = Unit

    override fun paste(text: String) = Unit

    override fun copySelection() = Unit

    override fun close() = Unit
}

/** A phone without a clipboard and without a browser. */
internal object NoPhone : PhoneActions {
    override fun clipboardText(): String? = null

    override fun copy(text: String) = false

    override fun openLink(address: String) = false
}

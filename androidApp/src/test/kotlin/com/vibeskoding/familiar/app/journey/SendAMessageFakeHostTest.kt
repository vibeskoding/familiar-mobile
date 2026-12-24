package com.vibeskoding.familiar.app.journey

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.AndroidPlatform
import com.vibeskoding.familiar.app.AppGraph
import com.vibeskoding.familiar.app.shell.Shell
import com.vibeskoding.familiar.app.shell.ShellModel
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.nio.file.Path
import java.util.Base64
import kotlin.test.assertEquals

private const val MESSAGE = "say hello to the phone ✓"
private const val WAIT_MILLIS = 60_000L

/**
 * The whole way of a message (US-027, US-051): the screens and every feature of the app, a real SSH connection, and
 * the fake host. Only the key store is a stand-in. It needs docker and the images of
 * `fakehost/`, so it runs only with `-PfakeHost`.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp", application = android.app.Application::class)
class SendAMessageFakeHostTest {
    @get:Rule
    val compose = createComposeRule()

    private val phone by lazy { AndroidPlatform(ApplicationProvider.getApplicationContext()) }
    private lateinit var host: FakeHost

    @Before
    fun start() {
        SoftwareKeyStore.install()
        val public = SoftwareKeyStore.pair.public
        val blob = Base64.getEncoder().encodeToString(Buffer.PlainBuffer().putPublicKey(public).compactData)
        val root = checkNotNull(System.getProperty("familiar.repository")) { "the build names the repository" }
        host = FakeHost.start(Path.of(root), "${KeyType.fromKey(public)} $blob familiar-test")
    }

    @After
    fun stop() {
        phone.scope.cancel()
        host.close()
    }

    /** The app with [host] as its one computer, on the screen. */
    private fun open() {
        val (type, key) = host.hostKey.trim().split(' ')
        runBlocking {
            val address = SshAddress("127.0.0.1", host.port, FakeHost.USER)
            val saved = phone.computers.add(NewComputer("Desk", address)) as Outcome.Success
            phone.computers.pin(saved.value.id, HostKey(type, Base64.getDecoder().decode(key)))
        }
        val graph = AppGraph(phone)
        val shell = ShellModel(SavedStateHandle())
        compose.setContent {
            FamiliarTheme { Shell(shell, graph.features, graph.notices, graph::placesOnScreen) }
        }
    }

    private fun waitFor(text: String) = try {
        compose.waitUntil("\"$text\" is shown", WAIT_MILLIS) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (late: ComposeTimeoutException) {
        val computer = host.sh("tail -n 20 ~/.fake-claude/tui-events.jsonl; claude agents --json --all")
        throw AssertionError("${shown()}\n$computer", late)
    }

    /** Every text on the screen, for the report of a failure. */
    private fun shown(): List<String> = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .fetchSemanticsNodes().flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }

    private fun typeAndSend(text: String) {
        compose.waitUntil("the message box is there", WAIT_MILLIS) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Message").performTextInput(text)
        compose.onNodeWithContentDescription("Send").performClick()
    }

    private fun jobs(): String = host.sh("claude agents --json --all")

    /** Starts the session "demo" on the computer and returns the id of its job. */
    private fun startSession(): String {
        host.answers("The computer read: {{prompt}}")
        host.sh("cd ~/work && claude --bg --name=demo -- 'first words'")
        return FakeHost.eventually("the session") { Regex(""""id":\s*"(\w+)"""").find(jobs())?.groupValues?.get(1) }
    }

    private fun openSession() {
        open()
        waitFor("demo")
        compose.onAllNodes(hasText("demo", substring = true))[0].performClick()
        waitFor("The computer read: first words")
    }

    /** What the program on the computer received, in order. */
    private fun received(): List<String> = host.sh("cat ~/.fake-claude/received.txt").trim().lines()

    @Test
    fun aMessageToARunningSessionIsAnsweredInTheChat() {
        startSession()
        openSession()
        typeAndSend(MESSAGE)
        waitFor("The computer read: $MESSAGE")
        assertEquals(listOf("first words", MESSAGE), received())
    }

    @Test
    fun aMessageToAStoppedSessionStartsItAndIsAnswered() {
        val job = startSession()
        host.sh("claude stop $job")
        openSession()
        typeAndSend(MESSAGE)
        waitFor("The computer read: $MESSAGE")
        typeAndSend("and again")
        waitFor("The computer read: and again")
        assertEquals(listOf("first words", MESSAGE, "and again"), received())
        assertEquals(1, Regex(""""sessionId"""").findAll(jobs()).count(), "no copy was made")
    }
}

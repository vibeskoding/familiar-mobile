package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.adapter.files.FileDrafts
import com.vibeskoding.familiar.app.adapter.files.JvmTextCodec
import com.vibeskoding.familiar.app.adapter.files.sha256Of
import com.vibeskoding.familiar.app.files.LocalHost
import com.vibeskoding.familiar.core.document.MAX_EDIT_BYTES
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import com.vibeskoding.familiar.host.files.GitReader
import com.vibeskoding.familiar.host.files.ProjectFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createLinkPointingTo
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val NOW = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
class EditorModelTest {
    @TempDir
    lateinit var folder: Path

    private val dispatcher = StandardTestDispatcher()
    private val consents = Consents()
    private lateinit var home: Path
    private lateinit var file: Path
    private lateinit var host: LocalHost
    private lateinit var drafts: FileDrafts

    @BeforeTest
    fun prepare() {
        Dispatchers.setMain(dispatcher)
        home = folder.toRealPath()
        file = home.resolve("app").createDirectories().resolve("a.txt")
        host = LocalHost(mapOf("HOME" to home.toString()))
        drafts = FileDrafts(home.resolve("drafts").toFile(), dispatcher)
    }

    @AfterTest
    fun restore() = Dispatchers.resetMain()

    private fun keyOf(path: Path) = DraftKey(1, path.toString())

    private fun TestScope.open(path: Path = file): EditorModel {
        val tools = EditorTools(
            open = {
                ProjectFiles.open(host, "$home/app", CliPlaces()).map { OpenProject(it, GitReader(host)) }
            },
            text = TextTools(JvmTextCodec(), ::sha256Of),
            drafts = drafts,
            clock = { NOW },
            consents = consents,
            agentWorks = { true },
        )
        return EditorModel(keyOf(path), null, tools).also { runCurrent() }
    }

    private val EditorModel.field: TextFieldState get() = assertIs<EditorPhase.Ready>(state.value.phase).field

    private fun TestScope.type(model: EditorModel, text: String) {
        model.field.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun TestScope.send(model: EditorModel, event: EditorEvent) {
        model.onEvent(event)
        runCurrent()
    }

    private fun TestScope.waitForDraft() {
        advanceTimeBy(501)
        runCurrent()
    }

    @Test
    fun aSaveWritesOnlyTheChangedLine() = runTest(dispatcher) {
        file.writeText("a\r\nb\nc")
        val model = open()
        assertTrue(model.state.value.agentWorks)
        assertFalse(model.state.value.changed)
        type(model, "a\nX\nc")
        assertTrue(model.state.value.changed)
        send(model, EditorEvent.Save)
        assertEquals("a\r\nX\nc", file.readText())
        assertEquals(EditorNotice.Saved, model.state.value.notice)
        assertFalse(model.state.value.changed)
        type(model, "a\nY\nc")
        send(model, EditorEvent.Save)
        assertEquals("a\r\nY\nc", file.readText())
    }

    @Test
    fun theLimitIsExact() = runTest(dispatcher) {
        file.writeBytes(ByteArray(MAX_EDIT_BYTES.toInt()) { 'a'.code.toByte() })
        assertIs<EditorPhase.Ready>(open().state.value.phase)
        file.writeBytes(ByteArray(MAX_EDIT_BYTES.toInt() + 1) { 'a'.code.toByte() })
        assertEquals(EditorPhase.Blocked(EditBlock.TooLarge(MAX_EDIT_BYTES + 1)), open().state.value.phase)
    }

    @Test
    fun aFileThatASaveCouldDamageStaysReadOnly() = runTest(dispatcher) {
        file.writeBytes(byteArrayOf(0x61, 0x62, 0xFF.toByte(), 0x00, 0x61))
        assertEquals(EditorPhase.Blocked(EditBlock.Lossy), open().state.value.phase)
        file.writeText("text")
        assertTrue(file.toFile().setReadOnly())
        assertEquals(EditorPhase.Blocked(EditBlock.NotWritable), open().state.value.phase)
    }

    @Test
    fun aSecretNeverOpensAndLeavesNoDraft() = runTest(dispatcher) {
        val secret = home.resolve("app/.env").apply { writeText("KEY=1") }
        assertEquals(EditorPhase.Problem(FolderProblem.NotAllowed), open(secret).state.value.phase)
        drafts.keep(keyOf(secret), Draft("KEY=1", "", NOW))
        assertNull(drafts.find(keyOf(secret)))
        assertTrue(host.files.reads.none { it.endsWith(".env") })
    }

    @Test
    fun aChangeOnTheComputerIsAConflict() = runTest(dispatcher) {
        file.writeText("one\ntwo")
        val model = open()
        type(model, "one\nmine")
        file.writeText("one\nabc")
        send(model, EditorEvent.Save)
        val conflict = assertIs<EditorQuestion.Conflict>(model.state.value.question)
        assertTrue("-abc" in conflict.difference && "+mine" in conflict.difference)
        assertEquals("one\nabc", file.readText())
        send(model, EditorEvent.Overwrite)
        assertEquals("one\nmine", file.readText())
        assertEquals(EditorNotice.Saved, model.state.value.notice)
    }

    @Test
    fun overwriteReplacesOnlyTheVersionThatWasShown() = runTest(dispatcher) {
        file.writeText("one")
        val model = open()
        type(model, "mine")
        file.writeText("second")
        send(model, EditorEvent.Save)
        file.writeText("third")
        send(model, EditorEvent.Overwrite)
        assertIs<EditorQuestion.Conflict>(model.state.value.question)
        assertEquals("third", file.readText())
    }

    @Test
    fun theSameContentWrittenAgainIsNoConflict() = runTest(dispatcher) {
        file.writeText("one")
        val model = open()
        type(model, "mine")
        file.writeText("one")
        send(model, EditorEvent.Save)
        assertNull(model.state.value.question)
        assertEquals("mine", file.readText())
    }

    @Test
    fun aConflictCanBeSavedBesideOrReloaded() = runTest(dispatcher) {
        file.writeText("one")
        home.resolve("app/a-copy.txt").writeText("taken")
        val model = open()
        type(model, "mine")
        file.writeText("theirs")
        send(model, EditorEvent.Save)
        send(model, EditorEvent.SaveBeside)
        assertEquals("mine", home.resolve("app/a-copy-2.txt").readText())
        assertEquals("taken", home.resolve("app/a-copy.txt").readText())
        assertEquals(EditorNotice.SavedBeside("a-copy-2.txt"), model.state.value.notice)
        assertEquals("theirs", model.field.text.toString())
        type(model, "lost")
        send(model, EditorEvent.Reload)
        assertEquals("theirs", model.field.text.toString())
    }

    @Test
    fun aDeletedFileIsNotMadeAgain() = runTest(dispatcher) {
        file.writeText("one")
        val model = open()
        type(model, "mine")
        file.deleteExisting()
        send(model, EditorEvent.Save)
        assertEquals(EditorNotice.NotSaved(SaveProblem.Gone), model.state.value.notice)
        assertFalse(file.exists())
        assertEquals("mine", model.field.text.toString())
    }

    @Test
    fun afterACutTheEditorSaysWhetherTheSaveArrived() = runTest(dispatcher) {
        file.writeText("one")
        val model = open()
        type(model, "mine")
        host.online = false
        send(model, EditorEvent.Save)
        assertEquals(EditorNotice.Unknown, model.state.value.notice)
        host.online = true
        advanceTimeBy(5_001)
        assertEquals(EditorNotice.NotSaved(SaveProblem.Cut), model.state.value.notice)
        assertTrue(model.state.value.changed)
        host.online = false
        send(model, EditorEvent.Save)
        file.writeText("mine")
        host.online = true
        advanceTimeBy(5_001)
        assertEquals(EditorNotice.Saved, model.state.value.notice)
        assertFalse(model.state.value.changed)
    }

    @Test
    fun aCharacterTheEncodingLacksIsNotSaved() = runTest(dispatcher) {
        val old = "caf\u00E9 cr\u00E8me".toByteArray(Charsets.ISO_8859_1)
        file.writeBytes(old)
        val model = open()
        type(model, "\u65E5")
        send(model, EditorEvent.Save)
        assertIs<EditorNotice.NoCharacter>(model.state.value.notice)
        assertContentEquals(old, file.readBytes())
    }

    @Test
    fun aDraftOutlivesTheAppAndIsOfferedOnce() = runTest(dispatcher) {
        file.writeText("one")
        type(open(), "mine")
        waitForDraft()
        val next = open()
        assertEquals(EditorQuestion.Restore(NOW), next.state.value.question)
        assertEquals("one", next.field.text.toString())
        waitForDraft()
        send(next, EditorEvent.RestoreDraft)
        assertEquals("mine", next.field.text.toString())
        send(next, EditorEvent.Save)
        assertEquals("mine", file.readText())
        assertNull(open().state.value.question)
    }

    @Test
    fun aRestoredDraftOfAnOlderVersionIsAConflict() = runTest(dispatcher) {
        file.writeText("one")
        type(open(), "mine")
        waitForDraft()
        file.writeText("theirs")
        val next = open()
        send(next, EditorEvent.RestoreDraft)
        send(next, EditorEvent.Save)
        assertIs<EditorQuestion.Conflict>(next.state.value.question)
        assertEquals("theirs", file.readText())
    }

    @Test
    fun leavingAsksOnlyWhenSomethingChanged() = runTest(dispatcher) {
        file.writeText("one")
        val clean = open()
        send(clean, EditorEvent.Leave)
        assertTrue(clean.state.value.closed)
        val model = open()
        type(model, "mine")
        send(model, EditorEvent.Leave)
        assertEquals(EditorQuestion.Leave, model.state.value.question)
        send(model, EditorEvent.Dismiss)
        assertFalse(model.state.value.closed)
        send(model, EditorEvent.SaveAndLeave)
        assertTrue(model.state.value.closed)
        assertEquals("mine", file.readText())
    }

    @Test
    fun discardLeavesNoDraft() = runTest(dispatcher) {
        file.writeText("one")
        val model = open()
        type(model, "mine")
        waitForDraft()
        assertNotNull(drafts.find(keyOf(file)))
        send(model, EditorEvent.Discard)
        assertTrue(model.state.value.closed)
        waitForDraft()
        assertNull(drafts.find(keyOf(file)))
        assertEquals("one", file.readText())
    }

    @Test
    fun aHardLinkedFileNeedsAYesOnce() = runTest(dispatcher) {
        file.writeText("one")
        home.resolve("other").createLinkPointingTo(file)
        val model = open()
        type(model, "mine")
        send(model, EditorEvent.Save)
        assertEquals(EditorQuestion.SaveLinked(file.toString(), outside = false), model.state.value.question)
        assertEquals("one", file.readText())
        send(model, EditorEvent.SaveLinked)
        assertEquals("mine", file.readText())
        type(model, "again")
        send(model, EditorEvent.Save)
        assertEquals("again", file.readText())
    }

    @Test
    fun aFileOutsideTheProjectNeedsBothAnswers() = runTest(dispatcher) {
        val outside = home.resolve("outside.txt").apply { writeText("one") }
        file.createSymbolicLinkPointingTo(outside)
        assertEquals(EditorPhase.Problem(FolderProblem.NotAllowed), open().state.value.phase)
        consents.agree(outside.toString())
        val model = open()
        type(model, "mine")
        send(model, EditorEvent.Save)
        assertEquals(EditorQuestion.SaveLinked(outside.toString(), outside = true), model.state.value.question)
        send(model, EditorEvent.SaveLinked)
        assertEquals("mine", outside.readText())
    }

    @Test
    fun theYesForALinkedFileCountsForNoOtherOne() = runTest(dispatcher) {
        val first = home.resolve("first.txt").apply { writeText("one") }
        val second = home.resolve("second.txt").apply { writeText("other") }
        listOf(first, second).forEach { consents.agree(it.toString()) }
        file.createSymbolicLinkPointingTo(first)
        val model = open()
        type(model, "mine")
        send(model, EditorEvent.Save)
        send(model, EditorEvent.SaveLinked)
        assertEquals("mine", first.readText())

        type(model, "again")
        first.writeText("theirs")
        file.deleteExisting()
        file.createSymbolicLinkPointingTo(second)
        send(model, EditorEvent.Save)
        assertIs<EditorQuestion.Conflict>(model.state.value.question)
        send(model, EditorEvent.Overwrite)
        assertEquals(EditorQuestion.SaveLinked(second.toString(), outside = true), model.state.value.question)
        assertEquals("other", second.readText())
        assertEquals("theirs", first.readText())
    }

    @Test
    fun aFileThatMovedOutOfTheProjectAsksBeforeItIsOverwritten() = runTest(dispatcher) {
        file.writeText("one")
        val outside = home.resolve("outside.txt").apply { writeText("theirs") }
        consents.agree(outside.toString())
        val model = open()
        type(model, "mine")
        file.deleteExisting()
        file.createSymbolicLinkPointingTo(outside)
        send(model, EditorEvent.Save)
        send(model, EditorEvent.Overwrite)
        assertEquals(EditorQuestion.SaveLinked(outside.toString(), outside = true), model.state.value.question)
        assertEquals("theirs", outside.readText())
    }

    @Test
    fun theSameTextInAnotherFileIsNoSuccessfulSave() = runTest(dispatcher) {
        file.writeText("one")
        val outside = home.resolve("outside.txt").apply { writeText("mine") }
        consents.agree(outside.toString())
        val model = open()
        type(model, "mine")
        file.deleteExisting()
        file.createSymbolicLinkPointingTo(outside)
        send(model, EditorEvent.Save)
        assertIs<EditorQuestion.Conflict>(model.state.value.question)
    }
}

package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.adapter.files.JvmTextCodec
import com.vibeskoding.familiar.app.files.LocalHost
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.document.joinedText
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.CopyError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.GitReader
import com.vibeskoding.familiar.host.files.PhoneCopies
import com.vibeskoding.familiar.host.files.PictureDecoder
import com.vibeskoding.familiar.host.files.PictureError
import com.vibeskoding.familiar.host.files.ProjectFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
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
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val MIB = 1024 * 1024
private val PNG_START = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

private class TestPicture(override val size: PixelSize) : Picture

@OptIn(ExperimentalCoroutinesApi::class)
class FileModelTest {
    @TempDir
    lateinit var folder: Path

    private val dispatcher = StandardTestDispatcher()
    private val activity = MutableSharedFlow<Unit>()
    private val consents = Consents()
    private val boxes = mutableListOf<PixelSize>()
    private var decoded: Outcome<Picture, PictureError> = Outcome.Success(TestPicture(PixelSize(1, 1)))
    private val pictures = PictureDecoder { source, box ->
        source.bytes.collect { }
        boxes += box
        decoded
    }
    private val copied = mutableListOf<Byte>()
    private val copies = PhoneCopies { _, bytes ->
        var problem: FileError? = null
        bytes.collect { window ->
            window.getOrNull()?.let { copied += it.toList() }
            problem = window.errorOrNull()
            beforeNextWindow()
        }
        problem?.let { Outcome.Failure(CopyError.Unread(it)) } ?: Outcome.Success(Unit)
    }
    private var beforeNextWindow: suspend () -> Unit = {}
    private lateinit var project: Path
    private lateinit var host: LocalHost

    @BeforeTest
    fun prepare() {
        Dispatchers.setMain(dispatcher)
        project = folder.toRealPath().resolve("app").createDirectories()
        host = LocalHost(mapOf("HOME" to folder.toRealPath().toString()))
    }

    @AfterTest
    fun restore() = Dispatchers.resetMain()

    private fun TestScope.open(name: String, line: Int? = null): FileModel {
        val tools = FileTools(
            open = {
                ProjectFiles.open(host, project.toString(), CliPlaces()).map { OpenProject(it, GitReader(host)) }
            },
            activity = activity,
            decoders = Decoders(JvmTextCodec(), pictures),
            copies = copies,
            compute = dispatcher,
            consents = consents,
        )
        return FileModel("$project/$name", line, tools).also { runCurrent() }
    }

    private fun TestScope.send(model: FileModel, event: FileEvent) {
        model.onEvent(event)
        runCurrent()
    }

    private val FileModel.shown get() = state.value.text.lines.joinedText()

    @Test
    fun aMarkdownFileOpensAsAPreview() = runTest(dispatcher) {
        project.resolve("a.md").writeText("# Title\n\nText")
        val model = open("a.md")
        assertEquals(FilePhase.Open, model.state.value.phase)
        assertEquals(ViewMode.Preview, model.state.value.mode)
        assertTrue(model.state.value.canPreview)
        assertEquals("# Title\n\nText", model.shown)
        send(model, FileEvent.Show(ViewMode.Source))
        assertEquals(ViewMode.Source, model.state.value.mode)
        assertEquals(ViewMode.Source, open("a.md", line = 3).state.value.mode)
    }

    @Test
    fun theFirstMebibyteComesFirst() = runTest(dispatcher) {
        project.resolve("exact.md").writeText("a".repeat(MIB))
        assertTrue(open("exact.md").state.value.canPreview)
        project.resolve("more.md").writeText("a".repeat(MIB + 1))
        val model = open("more.md")
        assertFalse(model.state.value.text.complete)
        assertFalse(model.state.value.canPreview)
        assertEquals(MIB.toLong(), model.state.value.text.readBytes)
        send(model, FileEvent.LoadMore)
        assertTrue(model.state.value.text.complete)
        assertFalse(model.state.value.canPreview)
        assertEquals(MIB + 1, model.shown.length)
    }

    @Test
    fun aLinkToALateLineReadsThatFar() = runTest(dispatcher) {
        project.resolve("long.log").writeText("0123456789abcde\n".repeat(3 * MIB / 16))
        val text = open("long.log", line = 100_000).state.value.text
        assertTrue(text.lines.last().number > 100_000)
        assertFalse(text.complete)
    }

    @Test
    fun aBinaryShowsItsBytes() = runTest(dispatcher) {
        project.resolve("a.bin").writeBytes(ByteArray(HEX_PAGE_BYTES + 1))
        val model = open("a.bin")
        assertEquals(ViewMode.Bytes, model.state.value.mode)
        send(model, FileEvent.NeedPage(1))
        assertEquals(1, model.state.value.pages[1]?.size)
        send(model, FileEvent.ViewAs(FileFormat.PlainText))
        assertEquals(ViewMode.Source, model.state.value.mode)
        assertEquals(HEX_PAGE_BYTES + 1, model.shown.length)
    }

    @Test
    fun anotherEncodingReadsTheFileAgain() = runTest(dispatcher) {
        project.resolve("a.txt").writeBytes("\u65e5\u672c".toByteArray(charset("Shift_JIS")))
        val model = open("a.txt")
        send(model, FileEvent.Decode(TextEncoding.ShiftJis))
        assertEquals("\u65e5\u672c", model.shown)
        assertEquals(TextEncoding.ShiftJis, model.state.value.text.encoding)
    }

    @Test
    fun aChangeOnTheComputerShowsByItself() = runTest(dispatcher) {
        val file = project.resolve("a.txt").also { it.writeText("old") }
        val model = open("a.txt")
        val view = launch { model.keepFresh() }
        runCurrent()
        file.writeText("newer")
        activity.emit(Unit)
        advanceTimeBy(501)
        runCurrent()
        assertEquals("newer", model.shown)
        val reads = host.files.reads.size
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(reads, host.files.reads.size)
        host.online = false
        send(model, FileEvent.Refresh)
        assertTrue(model.state.value.stale)
        assertEquals("newer", model.shown)
        host.online = true
        file.deleteExisting()
        send(model, FileEvent.Refresh)
        assertEquals(FilePhase.Problem(FolderProblem.NotFound), model.state.value.phase)
        view.cancel()
    }

    @Test
    fun aPathOutsideAsksAndASecretNeverOpens() = runTest(dispatcher) {
        val other = folder.toRealPath().resolve("other.txt").also { it.writeText("other") }
        val link = project.resolve("out").createSymbolicLinkPointingTo(other)
        val model = open("out")
        assertEquals(FilePhase.Outside(other.toString()), model.state.value.phase)
        assertEquals(emptyList(), host.files.reads)
        send(model, FileEvent.OpenOutside)
        assertEquals("other", model.shown)
        assertFalse(model.state.value.inProject)
        assertEquals(FilePhase.Open, open("out").state.value.phase)
        link.deleteExisting()
        val elsewhere = folder.toRealPath().resolve("elsewhere.txt").also { it.writeText("x") }
        link.createSymbolicLinkPointingTo(elsewhere)
        send(model, FileEvent.Refresh)
        assertEquals(FilePhase.Outside(elsewhere.toString()), model.state.value.phase)
        project.resolve(".env").writeText("KEY=1")
        assertEquals(FilePhase.Refused, open(".env").state.value.phase)
    }

    @Test
    fun aFolderIsNotReadAsAFile() = runTest(dispatcher) {
        project.resolve("sub").createDirectories()
        assertEquals(FilePhase.Unreadable, open("sub").state.value.phase)
    }

    @Test
    fun anEmptyFileIsNoError() = runTest(dispatcher) {
        project.resolve("a.txt").writeText("")
        assertEquals(FileFormat.Empty, open("a.txt").state.value.detected?.format)
    }

    private fun aPicture() = project.resolve("a.png").writeBytes(PNG_START)

    @Test
    fun aPictureIsDecodedForTheSpaceThereIs() = runTest(dispatcher) {
        aPicture()
        val model = open("a.png")
        assertEquals(ViewMode.Preview, model.state.value.mode)
        assertEquals(PictureView.Loading, model.state.value.picture)
        val portrait = PixelSize(360, 700)
        send(model, FileEvent.Fit(portrait))
        send(model, FileEvent.Fit(portrait))
        assertEquals(listOf(portrait), boxes)
        assertIs<PictureView.Shown>(model.state.value.picture)
        send(model, FileEvent.Fit(PixelSize(700, 360)))
        assertEquals(2, boxes.size)
    }

    @Test
    fun aPictureThatCannotBeDecodedKeepsItsBytes() = runTest(dispatcher) {
        aPicture()
        decoded = Outcome.Failure(PictureError.Undecoded(PictureProblem.Broken))
        val model = open("a.png")
        send(model, FileEvent.Fit(PixelSize(1, 1)))
        assertEquals(PictureView.Failed(PictureProblem.Broken), model.state.value.picture)
        assertEquals(FilePhase.Open, model.state.value.phase)
        send(model, FileEvent.Show(ViewMode.Bytes))
        send(model, FileEvent.NeedPage(0))
        assertEquals(PNG_START.toList(), model.state.value.pages.getValue(0).toList())
    }

    @Test
    fun aTextIsNeverHandedToTheDecoder() = runTest(dispatcher) {
        project.resolve("a.png").writeText("no picture")
        send(open("a.png"), FileEvent.Fit(PixelSize(1, 1)))
        assertTrue(boxes.isEmpty())
    }

    @Test
    fun aCopyHoldsEveryByteOfTheFile() = runTest(dispatcher) {
        val content = ByteArray(200_000) { (it * 7).toByte() }
        project.resolve("a.bin").writeBytes(content)
        val model = open("a.bin")
        send(model, FileEvent.SaveCopy("place"))
        assertEquals(content.toList(), copied)
        assertEquals(CopyState.Done, model.state.value.copy)
        send(model, FileEvent.DismissCopy)
        assertEquals(CopyState.None, model.state.value.copy)
    }

    @Test
    fun aFileThatChangesWhileItIsCopiedGivesNoCopy() = runTest(dispatcher) {
        val file = project.resolve("a.bin")
        file.writeBytes(ByteArray(200_000))
        val model = open("a.bin")
        beforeNextWindow = { file.writeBytes(ByteArray(200_001)) }
        send(model, FileEvent.SaveCopy("place"))
        assertEquals(CopyState.Failed(CopyProblem.Changed), model.state.value.copy)
    }

    @Test
    fun cancelStopsACopy() = runTest(dispatcher) {
        project.resolve("a.bin").writeBytes(ByteArray(200_000))
        val model = open("a.bin")
        beforeNextWindow = { awaitCancellation() }
        send(model, FileEvent.SaveCopy("place"))
        assertEquals(CopyState.Running(65_536, 200_000), model.state.value.copy)
        send(model, FileEvent.DismissCopy)
        assertEquals(CopyState.None, model.state.value.copy)
        assertEquals(65_536, copied.size)
    }

    @Test
    fun onlyAboveAHundredMebibytesACopyIsLarge() {
        fun sized(bytes: Long) = FileNode("/p/a", "a", NodeKind.File, bytes)
        assertFalse(sized(100L * MIB).isLargeCopy)
        assertTrue(sized(100L * MIB + 1).isLargeCopy)
    }
}

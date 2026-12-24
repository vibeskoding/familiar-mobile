package com.vibeskoding.familiar.app.ui.files

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.files.CopyState
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.FilePhase
import com.vibeskoding.familiar.app.presentation.files.FileState
import com.vibeskoding.familiar.app.presentation.files.PictureView
import com.vibeskoding.familiar.app.presentation.files.ReadText
import com.vibeskoding.familiar.app.presentation.files.ViewMode
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.document.ShownLine
import com.vibeskoding.familiar.core.document.TextLines
import com.vibeskoding.familiar.core.files.Confidence
import com.vibeskoding.familiar.core.files.DetectedFile
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val MIB = 1024L * 1024

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class FileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<FileEvent>()
    private val called = mutableListOf<String>()
    private val actions = FileActions(
        onBack = { called += "back" },
        onCopy = { called += "copy $it" },
        onMention = { called += "mention ${it.path}" },
        onEdit = { called += "edit" },
        onSaveCopy = { called += "save ${it.path}" },
        onLink = { called += "link $it" },
        drawPicture = { _, label -> FamiliarText("picture $label") },
    )

    private fun show(state: FileState) = compose.setContent {
        FamiliarTheme { FileScreen("a.md", state, { events += it }, actions) }
    }

    private fun rows(count: Int) = List(count) { ShownLine(it + 1, "line ${it + 1}") }

    private fun text(count: Int, size: Long = 10L, format: FileFormat = FileFormat.Markdown) = FileState(
        phase = FilePhase.Open,
        node = FileNode("/p/a.md", "a.md", NodeKind.File, size),
        detected = DetectedFile(format, Confidence.Name, TextEncoding.Utf8),
        mode = ViewMode.Source,
        text = ReadText(TextLines.empty + rows(count), readBytes = size, complete = true),
    )

    private fun switchesTheView() {
        show(text(3))
        compose.onNodeWithText("line 3").assertIsDisplayed()
        compose.onNodeWithText("Preview").performClick()
        assertEquals(listOf<FileEvent>(FileEvent.Show(ViewMode.Preview)), events)
    }

    @Test
    fun sourceOnAPhone() = switchesTheView()

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun sourceOnATablet() = switchesTheView()

    @Test
    fun thePreviewShowsTheWholeText() {
        show(text(2).copy(mode = ViewMode.Preview))
        compose.onNodeWithText("line 1\nline 2").assertIsDisplayed()
    }

    @Test
    fun aLinkedLineScrollsIntoView() {
        show(text(500).copy(line = 400))
        compose.onNodeWithText("line 400").assertIsDisplayed()
    }

    @Test
    fun aLongFileSaysWhatIsMissing() {
        val state = text(3, size = 12 * MIB)
        show(state.copy(text = state.text.copy(readBytes = MIB, complete = false)))
        compose.onNodeWithText("Showing the first 1.0 MiB of 12 MiB").assertIsDisplayed()
        compose.onNodeWithText("Load more").performClick()
        assertEquals(listOf<FileEvent>(FileEvent.LoadMore), events)
    }

    @Test
    fun aLargeFileHasNoPreview() {
        show(text(3, size = MIB + 1).copy(mode = ViewMode.Preview))
        compose.onNodeWithText("line 1").assertIsDisplayed()
        compose.onNodeWithText("No colours or preview above 1.0 MiB").assertIsDisplayed()
    }

    @Test
    fun bytesAskForTheirPage() {
        val state = text(0, size = 6L, format = FileFormat.Unknown).copy(mode = ViewMode.Bytes)
        show(state.copy(pages = mapOf(0L to "Hello\u0000".encodeToByteArray())))
        compose.onNodeWithText("00000000  48 65 6c 6c 6f 00        Hello.").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun bytesThatAreMissingAreRequested() {
        show(text(0, size = 6L, format = FileFormat.Unknown).copy(mode = ViewMode.Bytes))
        compose.waitForIdle()
        assertEquals(listOf<FileEvent>(FileEvent.NeedPage(0)), events)
    }

    @Test
    fun loadingCanBeCancelled() {
        show(FileState())
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("back"), called)
    }

    @Test
    fun problemsSayWhatHappened() {
        show(FileState(FilePhase.Problem(FolderProblem.NotFound)))
        compose.onNodeWithText("This no longer exists on the computer.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf<FileEvent>(FileEvent.Refresh), events)
    }

    @Test
    fun aSecretShowsOnlyTheNotice() {
        show(FileState(FilePhase.Refused))
        compose.onNodeWithText("Protected file. Familiar does not open secrets or sign-in files.").assertIsDisplayed()
    }

    @Test
    fun aPathOutsideAsks() {
        show(FileState(FilePhase.Outside("/etc/hosts")))
        compose.onNodeWithText("Open").performClick()
        assertEquals(listOf<FileEvent>(FileEvent.OpenOutside), events)
    }

    @Test
    fun anEmptyFileAndAStaleOne() {
        show(text(0, size = 0L, format = FileFormat.Empty).copy(stale = true))
        compose.onNodeWithText("Empty file").assertIsDisplayed()
        compose.onNodeWithText("Not connected to the computer. This file may be old.").assertIsDisplayed()
    }

    @Test
    fun theMenuChangesTheEncodingAndTheViewer() {
        show(text(1))
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Encoding").performClick()
        compose.onNodeWithText("Shift_JIS").performClick()
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("View as\u2026").performClick()
        compose.onNodeWithText("Binary (hex)").performClick()
        assertEquals(listOf(FileEvent.Decode(TextEncoding.ShiftJis), FileEvent.ViewAs(FileFormat.Unknown)), events)
    }

    private fun picture(view: PictureView) = text(0, format = FileFormat.Png).copy(
        mode = ViewMode.Preview,
        picture = view,
    )

    @Test
    fun aPictureTellsItsSpaceAndIsDrawn() {
        val drawn = object : Picture {
            override val size = PixelSize(1, 1)
        }
        show(picture(PictureView.Shown(drawn)))
        compose.onNodeWithText("picture a.md").assertIsDisplayed()
        assertIs<FileEvent.Fit>(events.single())
    }

    @Test
    fun aPictureThatFailedOffersItsBytes() {
        show(picture(PictureView.Failed(PictureProblem.TookTooLong)))
        compose.onNodeWithText("Took too long", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Show as hex").performClick()
        assertEquals(FileEvent.Show(ViewMode.Bytes), events.last())
    }

    private fun chooseSaveCopy() {
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Save a copy").performClick()
    }

    @Test
    fun aHundredMebibytesAreSavedWithoutAQuestion() {
        show(text(1, size = 100 * MIB))
        chooseSaveCopy()
        assertEquals(listOf("save /p/a.md"), called)
    }

    @Test
    fun aLargerCopyIsAskedAboutFirst() {
        show(text(1, size = 100 * MIB + 1))
        chooseSaveCopy()
        assertEquals(emptyList(), called)
        compose.onNodeWithText("Save a large copy?").assertIsDisplayed()
        compose.onNodeWithText("Save a copy").performClick()
        assertEquals(listOf("save /p/a.md"), called)
    }

    @Test
    fun aRunningCopyCanBeStopped() {
        show(text(1).copy(copy = CopyState.Running(1024, 2048)))
        compose.onNodeWithText("Saving a copy", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf<FileEvent>(FileEvent.DismissCopy), events)
    }

    @Test
    fun onlyATextOffersTheEditor() {
        show(text(1))
        compose.onNodeWithContentDescription("Edit").performClick()
        assertEquals(listOf("edit"), called)
    }

    @Test
    fun aPictureHasNoEditor() {
        show(picture(PictureView.Loading).let { it.copy(detected = it.detected?.copy(encoding = null)) })
        compose.onNodeWithContentDescription("Edit").assertDoesNotExist()
    }
}

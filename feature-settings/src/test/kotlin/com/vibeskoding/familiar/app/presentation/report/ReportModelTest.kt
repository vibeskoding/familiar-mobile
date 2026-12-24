package com.vibeskoding.familiar.app.presentation.report

import androidx.compose.ui.graphics.ImageBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ReportFeature
import com.vibeskoding.familiar.core.report.redact.KnownName
import com.vibeskoding.familiar.core.report.redact.KnownNames
import com.vibeskoding.familiar.core.report.redact.NameKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun problem(code: ProblemCode, atMillis: Long) =
    Problem(code, state = null, error = null, count = 1, atMillis, atMillis, actions = emptyList())

private const val HOST = "studio.example.net"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ReportModelTest {
    private val send = problem(ProblemCode.SendFailed, atMillis = 1_000)
    private val lost = problem(ProblemCode.ConnectionLost, atMillis = 2_000)
    private val problems = MutableStateFlow(listOf(send, lost))
    private val isOn = MutableStateFlow(true)
    private val opened = mutableListOf<String>()
    private val copied = mutableListOf<String>()
    private var hasBrowser = true
    private var hasClipboard = true
    private var isReadable = true
    private val shown = mutableListOf<ReportUi>()

    private val ui: ReportUi get() = shown.last()

    private fun TestScope.model(): ReportModel {
        val sources = ReportSources(
            known = { KnownNames(listOf(KnownName(HOST, NameKind.Host))).takeIf { isReadable } },
            environment = { "Familiar: 1.0 (build 1)" },
            agent = "Agent",
            publicFiles = emptyList(),
            knowsChat = false,
        )
        val outlets = ReportOutlets(
            browse = {
                opened += it
                hasBrowser
            },
            copy = {
                copied += it
                hasClipboard
            },
        )
        val dispatcher = StandardTestDispatcher(testScheduler)
        val model = ReportModel(problems, isOn, sources, outlets, backgroundScope, dispatcher)
        backgroundScope.launch { model.ui.toList(shown) }
        rest()
        return model
    }

    private fun TestScope.rest() {
        advanceTimeBy(QUIET_MILLIS + 1)
        runCurrent()
    }

    private fun TestScope.checked(model: ReportModel) = assertNotNull(ui.report).also {
        model.writing.check(it, true)
        runCurrent()
    }

    @Test
    fun theNewestProblemIsPickedAndTheReportIsAboutIt() = runTest {
        model()
        assertEquals(listOf(lost, send), ui.problems)
        assertEquals(lost, ui.picked)
        assertContains(assertNotNull(ui.report).body, ProblemCode.ConnectionLost.key)
        assertTrue(ui.isCurrent)
        assertFalse(ui.isChecked)
    }

    @Test
    fun thePreviewIsOldUntilTheTypingRestsAndOldOnesCannotBeChecked() = runTest {
        val model = model()
        val before = assertNotNull(ui.report)
        model.writing.write("It broke")
        runCurrent()
        assertFalse(ui.isCurrent)
        model.writing.check(before, true)
        runCurrent()
        assertFalse(ui.isChecked)
        advanceTimeBy(QUIET_MILLIS - 1)
        runCurrent()
        assertFalse(ui.isCurrent)
        rest()
        assertTrue(ui.isCurrent)
        assertContains(assertNotNull(ui.report).body, "It broke")
    }

    @Test
    fun anyChangeTakesTheTickAway() = runTest {
        val model = model()
        val changes: List<() -> Unit> = listOf(
            // A newer problem is picked by itself while the person has picked none.
            { problems.value = problems.value + problem(ProblemCode.StartFailed, atMillis = 3_000) },
            { model.writing.write("note") },
            { model.writing.hide("note") },
            { model.writing.hideNothing() },
            { model.writing.pick(send) },
            { model.writing.pickNone() },
            { model.writing.pickFeature(ReportFeature.Files) },
            { model.pictures.add(ImageBitmap(8, 8)) },
            { model.pictures.blackOut(1, ui.pictures.single().blackout.addCentred()) },
            { model.pictures.remove(1) },
        )
        changes.forEachIndexed { index, change ->
            checked(model)
            assertTrue(ui.isChecked, "before change $index")
            change()
            rest()
            assertFalse(ui.isChecked, "after change $index")
        }
    }

    @Test
    fun noneOfTheseAsksForAFeatureAndALinkPicksItsProblem() = runTest {
        val model = model()
        model.writing.pickNone()
        model.writing.pickFeature(ReportFeature.Files)
        rest()
        assertNull(ui.picked)
        assertContains(assertNotNull(ui.report).title, "Reported by the user")
        model.writing.about(ProblemCode.SendFailed)
        rest()
        assertEquals(send, ui.picked)
        model.writing.about(ProblemCode.AppClosed)
        rest()
        assertEquals(lost, ui.picked)
    }

    @Test
    fun knownNamesAndChosenTextsAreHidden() = runTest {
        val model = model()
        model.writing.write("ssh to $HOST failed for Zephyr")
        model.writing.hide("  Zephyr ")
        model.writing.hide(" ")
        rest()
        val body = assertNotNull(ui.report).body
        assertFalse(HOST in body)
        assertFalse("Zephyr" in body)
        assertEquals(1, ui.hiddenTexts)
    }

    @Test
    fun openingNeedsTheTickAndForgetsWhatWasTyped() = runTest {
        val model = model()
        model.writing.write("secret words")
        rest()
        model.sending.open(assertNotNull(ui.report))
        assertTrue(opened.isEmpty())
        model.sending.open(checked(model))
        rest()
        assertContains(opened.single(), "https://github.com/vibeskoding/familiar-mobile/issues/new?")
        assertEquals(Paste.None, assertNotNull(ui.sent).paste)
        assertEquals("", ui.note)
        assertEquals(0, ui.hiddenTexts)
        assertTrue(copied.isEmpty())
    }

    @Test
    fun aLongReportGoesOnTheClipboardOrIsSavedAsAFile() = runTest {
        val model = model()
        model.writing.write("long ".repeat(3_000))
        rest()
        model.sending.open(checked(model))
        rest()
        assertEquals(Paste.FromClipboard, assertNotNull(ui.sent).paste)
        assertEquals(listOf(assertNotNull(ui.sent).report.body), copied)
        model.sending.forget()
        hasClipboard = false
        model.writing.write("long ".repeat(3_000))
        rest()
        model.sending.open(checked(model))
        rest()
        assertEquals(Paste.FromFile, assertNotNull(ui.sent).paste)
    }

    @Test
    fun withoutABrowserTheNoteStaysAndTheLinkCanBeCopied() = runTest {
        val model = model()
        hasBrowser = false
        model.writing.write("kept")
        rest()
        val report = checked(model)
        model.sending.open(report)
        runCurrent()
        assertEquals(ReportFailure.NoBrowser, ui.failure)
        assertNull(ui.sent)
        assertEquals("kept", ui.note)
        model.sending.copyLink(report)
        runCurrent()
        assertNull(ui.failure)
        assertContains(copied.single(), "github.com/vibeskoding/familiar-mobile")
        hasClipboard = false
        model.sending.copyReport(report)
        runCurrent()
        assertEquals(ReportFailure.NotCopied, ui.failure)
    }

    @Test
    fun aNewPictureOpensInTheEditorAndRemovingItClosesTheEditor() = runTest {
        val model = model()
        model.pictures.add(ImageBitmap(8, 8))
        model.pictures.add(ImageBitmap(8, 8))
        rest()
        assertEquals("screenshot-2.png", ui.editing?.fileName)
        model.pictures.remove(2)
        rest()
        assertNull(ui.editing)
        model.pictures.edit(1)
        model.pictures.add(ImageBitmap(8, 8))
        rest()
        // A removed number is not used again, so a saved file is never taken for another.
        assertEquals(listOf("screenshot-1.png", "screenshot-3.png"), ui.pictures.map { it.fileName })
        assertContains(assertNotNull(ui.report).body, "screenshot-3.png")
    }

    @Test
    fun aPictureAddedAfterThePageOpenedHasItsOwnName() = runTest {
        val model = model()
        model.pictures.add(ImageBitmap(8, 8))
        rest()
        model.sending.open(checked(model))
        rest()
        model.pictures.add(ImageBitmap(8, 8))
        rest()
        assertEquals(listOf("screenshot-1.png", "screenshot-2.png"), ui.pictures.map { it.fileName })
    }

    @Test
    fun withoutTheNamesOfThePhoneNoReportIsMade() = runTest {
        isReadable = false
        val model = model()
        model.writing.write("ssh $HOST")
        rest()
        assertTrue(ui.isUnsafe)
        assertNull(ui.report)
        assertFalse(ui.knowsChat)
    }

    @Test
    fun turningProblemReportsOffForgetsEverything() = runTest {
        val model = model()
        model.writing.write("note")
        model.pictures.add(ImageBitmap(8, 8))
        rest()
        isOn.value = false
        rest()
        assertEquals("", ui.note)
        assertTrue(ui.pictures.isEmpty())
    }
}

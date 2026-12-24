package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.chat.ChatProblem
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.ChatState
import com.vibeskoding.familiar.app.presentation.chat.DetailHeading
import com.vibeskoding.familiar.app.presentation.chat.Expansion
import com.vibeskoding.familiar.app.presentation.chat.GroupNow
import com.vibeskoding.familiar.app.presentation.chat.Older
import com.vibeskoding.familiar.app.presentation.chat.PointKind
import com.vibeskoding.familiar.app.presentation.chat.StepKind
import com.vibeskoding.familiar.app.presentation.chat.StepOutcome
import com.vibeskoding.familiar.app.presentation.chat.Working
import com.vibeskoding.familiar.app.presentation.chat.replyRows
import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.DiffStat
import com.vibeskoding.familiar.core.render.InlineSpan
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.PathKind
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.diffLines
import com.vibeskoding.familiar.core.render.terminalText
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolTally
import com.vibeskoding.familiar.ui.system.render.DiffText
import com.vibeskoding.familiar.ui.system.render.LocalPathLinks
import com.vibeskoding.familiar.ui.system.render.LocalProjectFolder
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import com.vibeskoding.familiar.ui.system.render.PathLinks
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

private const val MANY = 100
private const val NESTED = 30
private const val TABLE_ROWS = 51
private const val NOW = 1_798_113_600_000L
private const val HOUR = 3_600_000L

/**
 * Every state of the screen on a phone; [ChatScreenWideTest] runs the same on a wide window. The text is laid out as
 * on a device, because where a long press lands on a link depends on where its letters are.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
open class ChatScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val actions = ChatActions(
        onBack = { events += "back" },
        onRetry = { events += "retry" },
        onLoadOlder = { events += "older" },
        onToggle = { events += "toggle $it" },
        onOpenLink = { events += "open $it" },
    )

    private fun show(state: ChatState, parts: ChatParts = ChatParts(now = { NOW })) = compose.setContent {
        FamiliarTheme { ChatScreen("My session", state, actions, parts) }
    }

    private fun content(vararg rows: ChatRow) = ChatState.Content(rows.toList(), Older.None)

    private fun reply(key: String, text: String) = ChatRow.Reply(key, MarkdownBlock.Paragraph(RichLine(text)))

    private fun step(outcome: StepOutcome, expansion: Expansion) =
        ChatRow.Step("s", StepKind.Tool, "Bash", "ls -a", outcome, expansion)

    @Test
    fun loadingSaysSoUnderTheTitle() {
        show(ChatState.Loading)
        compose.onNodeWithText("My session").assertIsDisplayed()
        compose.onNodeWithText("Reading the conversation…").assertIsDisplayed()
    }

    @Test
    fun everyProblemIsNamedAndCanBeTriedAgain() {
        show(ChatState.Failed(ChatProblem.NotConnected))
        compose.onNodeWithText("The computer is not connected.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), events)
    }

    @Test
    fun anEmptyConversationInvitesAndShowsTheOtherParts() {
        show(ChatState.Empty, ChatParts({ NOW }, { BasicText("on its way") }, { BasicText("message box") }))
        for (text in listOf("No messages yet", "on its way", "message box")) {
            compose.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun messagesAreShownWithHiddenCharactersVisible() {
        show(
            content(
                ChatRow.Message("0", "do it\u202e"),
                ChatRow.Attached("0/attached", 2, listOf("notes.txt")),
                reply("1", "done"),
                ChatRow.Point("2", PointKind.Interrupted),
                ChatRow.Failure("3", "Prompt is too long"),
            ),
        )
        val texts = listOf(
            "do it\\u202E",
            "2 pictures",
            "notes.txt",
            "done",
            "You stopped the turn",
            "Prompt is too long",
        )
        for (text in texts) compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun aStepOpensByItsKey() {
        show(content(step(StepOutcome.Failed, Expansion.Closed)))
        compose.onNodeWithText("Failed").assertIsDisplayed()
        compose.onNodeWithText("ls -a").assertHasClickAction().performClick()
        assertEquals(listOf("toggle s"), events)
    }

    @Test
    fun anOpenStepShowsItsInputVerbatim() {
        show(
            content(
                step(StepOutcome.Done, Expansion.Open),
                ChatRow.Detail("s/in0", DetailHeading.Field, "command", "**ls** \u200b\u001b[8m"),
                ChatRow.Detail("s/out", DetailHeading.Result, "", "a.txt"),
            ),
        )
        for (text in listOf("command", "**ls** \\u200B\\u001B[8m", "Result", "a.txt")) {
            compose.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun theListOpensAtTheNewestMessageAndAsksForOlderOnesNearTheTop() {
        val rows = List(MANY) { reply("$it", "message $it") }
        show(ChatState.Content(rows, Older.More))
        compose.onNodeWithText("message ${MANY - 1}").assertIsDisplayed()
        assertEquals(emptyList(), events)
        compose.onNode(hasScrollAction()).performScrollToIndex(MANY)
        compose.waitForIdle()
        assertEquals(listOf("older"), events)
    }

    @Test
    fun aFailedOlderPageWaitsForThePerson() {
        show(ChatState.Content(listOf(reply("0", "a")), Older.Failed))
        assertEquals(emptyList(), events)
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("older"), events)
    }

    @Test
    fun aConversationThatIsNotLiveKeepsItsTextAndSaysWhy() {
        show(content(reply("1", "read before")).copy(problem = ChatProblem.NotConnected))
        compose.onNodeWithText("read before").assertIsDisplayed()
        compose.onNodeWithText("The computer is not connected.").assertIsDisplayed()
    }

    @Test
    fun messagesThatComeWhileReadingFurtherUpAreCountedAndOneTapAway() {
        val rows = List(MANY) { reply("$it", "message $it") }
        var state by mutableStateOf(content(*rows.take(MANY - 2).toTypedArray()))
        compose.setContent { FamiliarTheme { ChatScreen("My session", state, actions, ChatParts({ NOW })) } }
        compose.onNodeWithContentDescription("Jump to latest").assertDoesNotExist()
        compose.onNode(hasScrollAction()).performScrollToIndex(1)
        compose.onNodeWithContentDescription("Jump to latest").assertDoesNotExist()
        compose.onNode(hasScrollAction()).performScrollToIndex(MANY / 2)
        compose.onNodeWithContentDescription("Jump to latest").assertIsDisplayed()
        state = content(*rows.toTypedArray())
        compose.onNodeWithText("message ${MANY - 1}").assertDoesNotExist()
        compose.onNodeWithText("Jump to latest · 2 new").performClick()
        compose.onNodeWithText("message ${MANY - 1}").assertIsDisplayed()
        compose.onNodeWithText("Jump to latest", substring = true).assertDoesNotExist()
    }

    @Test
    fun aNewReplyAtTheEndIsShownAndSaidOnce() {
        val rows = List(MANY) { reply("$it", "message $it") }
        var state by mutableStateOf(content(*rows.dropLast(1).toTypedArray()))
        compose.setContent { FamiliarTheme { ChatScreen("My session", state, actions, ChatParts({ NOW })) } }
        compose.onNodeWithContentDescription("New message", substring = true).assertDoesNotExist()
        state = content(*rows.toTypedArray())
        compose.onNodeWithText("message ${MANY - 1}").assertIsDisplayed()
        compose.onNodeWithContentDescription("New message: message ${MANY - 1}").assertExists()
    }

    private fun shown(vararg lines: String) {
        val blocks = NativeMarkdown.parse(lines.joinToString("\n"))
        show(content(*blocks.mapIndexed { index, block -> ChatRow.Reply("$index", block) }.toTypedArray()))
    }

    @Test
    fun aLinkOpensOnlyAfterItsRealHostWasShown() {
        shown("[good.com](https://\u0435vil.com/a)")
        compose.onNodeWithText("good.com").performFirstLinkClick()
        assertEquals(emptyList(), events)
        compose.onNodeWithText("Open xn--vil-qdd.com?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Open xn--vil-qdd.com?").assertDoesNotExist()
        compose.onNodeWithText("good.com").performFirstLinkClick()
        compose.onNodeWithText("Open link").performClick()
        assertEquals(listOf("open https://xn--vil-qdd.com/a"), events)
    }

    @Test
    fun aVeryLongAddressCannotPushTheHostOffTheScreen() {
        val address = "https://evil.com/" + "good.com/".repeat(MANY * MANY)
        shown("[docs]($address)")
        compose.onNodeWithText("docs").performFirstLinkClick()
        compose.onNodeWithText("Open evil.com?").assertIsDisplayed()
        compose.onNodeWithText(address).assertDoesNotExist()
        compose.onNodeWithText("Open link").assertIsDisplayed().performClick()
        assertEquals(listOf("open $address"), events)
    }

    @Test
    fun aLinkWithAnAccountIsNeverOpened() {
        shown("[docs](https://good.com@evil.com/)")
        compose.onNodeWithText("docs").performFirstLinkClick()
        compose.onNodeWithText("This link cannot be opened here").assertIsDisplayed()
        compose.onNodeWithText("Open link").assertDoesNotExist()
    }

    @Test
    fun aLinkThatIsNoWebPageIsNeverOpened() {
        shown("[docs](intent://x#Intent;end)")
        compose.onNodeWithText("docs").performFirstLinkClick()
        compose.onNodeWithText("intent://x#Intent;end").assertIsDisplayed()
        compose.onNodeWithText("Open link").assertDoesNotExist()
        compose.onNodeWithText("Copy link").performClick()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aTableHasASizeANameAndAllItsRowsOnRequest() {
        val rows = List(TABLE_ROWS) { "| r$it | $it |" }
        shown("| a | b |", "|---|--:|", *rows.toTypedArray())
        compose.onNodeWithText("2 columns, $TABLE_ROWS rows").assertExists()
        compose.onNodeWithContentDescription("Table, 2 columns, $TABLE_ROWS rows").assertExists()
        compose.onNodeWithContentDescription("Copy table").assertHasClickAction()
        compose.onNodeWithText("r${TABLE_ROWS - 1}").assertDoesNotExist()
        compose.onNodeWithText("Show all $TABLE_ROWS rows").performClick()
        compose.onNodeWithText("r${TABLE_ROWS - 1}").assertExists()
    }

    @Test
    fun codeAHeadingAListAndHtmlAreShownAsWhatTheyAre() {
        shown("# Title", "- [x] first", "", "```sh", "ls -a", "```", "", "<b>raw</b>")
        for (text in listOf("Title", "first", "ls -a", "sh", "<b>raw</b>")) compose.onNodeWithText(text).assertExists()
        compose.onNodeWithContentDescription("Done").assertExists()
        compose.onNodeWithContentDescription("Copy code").assertHasClickAction()
    }

    @Test
    fun rewoundMessagesAreNamedAndOpen() {
        show(content(ChatRow.Rewound("4/rewound", 2, Expansion.Closed), reply("9", "after")))
        compose.onNodeWithText("Rewound: 2 messages left the conversation").performClick()
        assertEquals(listOf("toggle 4/rewound"), events)
    }

    @Test
    fun aGroupSaysWhatItsCallsDidAndOpens() {
        val tally = listOf(ToolTally(ToolKind.Read, 1), ToolTally(ToolKind.Run, 9))
        val group = group(GroupNow.Over, tally, failed = 1)
        show(content(group, ChatRow.ShowAll("4/tool0/out/all", 13)))
        compose.onNodeWithText("Read 1 file \u00b7 Ran 9 commands \u00b7 1 failed").performClick()
        compose.onNodeWithText("Show all 13 lines").performClick()
        assertEquals(listOf("toggle 4/group", "toggle 4/tool0/out/all"), events)
    }

    private fun group(now: GroupNow, tally: List<ToolTally> = emptyList(), failed: Int = 0) =
        ChatRow.Group("4/group", 10, tally, failed, open = 0, DiffStat(42, 0), now, Expansion.Closed)

    @Test
    fun aGroupThatRunsSpeaksInThePresent() {
        show(content(group(GroupNow.Running(ToolKind.Run, agents = 1))))
        compose.onNodeWithText("Running a command…", substring = true).assertIsDisplayed()
        compose.onNodeWithText("10 tool calls \u00b7 1 running", substring = true).assertIsDisplayed()
        compose.onNodeWithText("+42", substring = true).assertIsDisplayed()
    }

    @Test
    fun aGroupThatWaitsSaysSo() {
        val read = listOf(ToolTally(ToolKind.Read, 1))
        val waiting = GroupNow.Waiting(1)
        show(content(group(waiting), group(waiting, read).copy(key = "5/group")))
        compose.onNodeWithText("Waiting to run 1 call", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Read 1 file \u00b7 1 waiting", substring = true).assertIsDisplayed()
    }

    @Test
    fun aRowThatEndsInAFigureStillSaysHowTheCallEnded() {
        show(content(step(StepOutcome.Done, Expansion.Closed).copy(lines = 2)))
        compose.onNodeWithText("2 lines").assertIsDisplayed()
        compose.onNodeWithContentDescription("Done").assertIsDisplayed()
    }

    @Test
    fun aCallThatWaitsReadsSoAndNeverAsRunning() {
        show(content(step(StepOutcome.WaitingForPermission, Expansion.Closed)))
        compose.onNodeWithText("Waiting for permission").assertIsDisplayed()
        compose.onNodeWithText("Running").assertDoesNotExist()
    }

    @Test
    fun aChangeHasNumbersSignsAndAWayToWrapItsLines() {
        val lines = diffLines(listOf(DiffHunk(9, 9, listOf("-old \u202e", "+new"))))
        show(content(ChatRow.DiffHead("d", DiffStat(1, 1), "d/wrap", false), ChatRow.Diff("d/0", lines, 1, false)))
        compose.onNodeWithText("old \\u202E", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Added, line 9").assertIsDisplayed()
        compose.onNodeWithContentDescription("Removed, line 9").assertIsDisplayed()
        compose.onNodeWithContentDescription("Wrap long lines").performClick()
        assertEquals(listOf("toggle d/wrap"), events)
    }

    @Test
    fun aDiffGivenAsTextWrapsAndShowsTheRestWhenAsked() {
        val diff = "@@ -0,0 +1,501 @@\n" + List(501) { "+line $it" }.joinToString("\n")
        compose.setContent {
            FamiliarTheme { Column(Modifier.verticalScroll(rememberScrollState())) { DiffText(diff) } }
        }
        compose.onNodeWithText("line 500").assertDoesNotExist()
        compose.onNodeWithText("Show 2 more lines").performScrollTo().performClick()
        compose.onNodeWithText("line 500", substring = true).assertExists()
        compose.onNodeWithContentDescription("Wrap long lines").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Wrap long lines").assert(hasStateDescription("On"))
    }

    @Test
    fun anOutputIsShownWithoutTheSequencesOfItsColours() {
        val output = terminalText("\u001b[31mred\u001b[0m and \u001b[2Kplain")
        show(content(ChatRow.Output("o", DetailHeading.Result, output)))
        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("red and \u241bplain").assertIsDisplayed()
    }

    private fun workingName(working: Working): String {
        show(ChatState.Content(listOf(reply("1", "hi")), Older.None, working = working))
        val line = compose.onNodeWithContentDescription("Working", substring = true).assertIsDisplayed()
        return line.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
    }

    @Test
    fun theWorkingLineSaysHowLongAndWhat() {
        val name = workingName(Working(NOW - HOUR + 1_000L, 1_234L, ToolKind.Agent, agents = 2))
        assertEquals("Working \u00b7 59m 59s \u00b7 Running an agent… \u00b7 1.2k tokens \u00b7 2 agents", name)
    }

    @Test
    fun theWorkingLineLeavesOutWhatIsNotKnown() {
        assertEquals("Working", workingName(Working(null, 0L, null, 0)))
    }

    @Test
    fun aClockOfTheComputerThatRunsAheadShowsNoTime() {
        assertEquals("Working \u00b7 0s", workingName(Working(NOW + HOUR, 0L, null, 0)))
    }

    @Test
    fun aTurnKeepsItsVerbForEightSecondsAndStartsWithTheSameOne() {
        val first = verbIndex(NOW, NOW, 20)
        assertEquals(first, verbIndex(NOW, NOW + 7_999L, 20))
        assertEquals((first + 1) % 20, verbIndex(NOW, NOW + 8_000L, 20))
        assertEquals(first, verbIndex(NOW, NOW - HOUR, 20))
    }

    @Test
    fun nothingWorksWithoutAWorkingLine() {
        show(content(reply("1", "hi")))
        compose.onNodeWithContentDescription("Working", substring = true).assertDoesNotExist()
    }

    private fun compacted(facts: CompactionFacts, window: Long?, expansion: Expansion = Expansion.Closed) =
        show(ChatState.Content(listOf(ChatRow.Compacted("c", facts, expansion)), Older.None, contextWindow = window))

    @Test
    fun aCompactionSaysHowFullTheContextWas() {
        compacted(CompactionFacts(true, 170_000L, 12_000L, null), 1_000_000L, Expansion.Open)
        compose.onNodeWithText("Auto-compacted \u00b7 17% of 1.0M context").assertIsDisplayed().performClick()
        compose.onNodeWithText("Before: 170.0k tokens").assertIsDisplayed()
        compose.onNodeWithText("After: 12.0k tokens").assertIsDisplayed()
        assertEquals(listOf("toggle c"), events)
    }

    @Test
    fun aCompactionWithoutFiguresSaysOnlyThatItWas() {
        compacted(CompactionFacts(false, 170_000L, null, null), window = null)
        compose.onNodeWithText("Compacted").assertIsDisplayed()
    }

    @Test
    fun anAgentThatIsDoneSaysWhatItUsed() {
        val agent = step(StepOutcome.Done, Expansion.Closed).copy(agent = AgentTally(1, 2_000L, 61_000L), lines = 9)
        show(content(agent))
        compose.onNodeWithText("1 tool call \u00b7 1m 1s \u00b7 2.0k tokens").assertIsDisplayed()
        compose.onNodeWithContentDescription("Done").assertIsDisplayed()
    }

    @Test
    fun codeWrapsInOneBoxAndCopyingItIsConfirmed() {
        compose.mainClock.autoAdvance = false
        val code = List(20) { "line $it" }.joinToString("\n")
        show(ChatState.Content(NativeMarkdown.replyRows("1", "```kotlin\n$code\n```"), Older.None))
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("kotlin").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy code").performClick()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithContentDescription("Copied").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithContentDescription("Copy code").assertIsDisplayed()
    }

    @Test
    fun aLongErrorIsOneLineThatOpens() {
        val text = "The request failed. ".repeat(80).trim()
        show(ChatState.Content(listOf(ChatRow.Failure("1", text)), Older.None))
        compose.onNodeWithContentDescription("Error").assertIsDisplayed()
        val line = compose.onNode(hasText(text) and hasStateDescription("Closed"))
        line.assertIsDisplayed().performClick()
        compose.onNode(hasText(text) and hasStateDescription("Open")).assertIsDisplayed().performClick()
        compose.onNode(hasText(text) and hasStateDescription("Closed")).assertIsDisplayed()
    }

    @Test
    fun anErrorThatFitsHasNothingToOpen() {
        show(ChatState.Content(listOf(ChatRow.Failure("1", "No"), ChatRow.Failure("2", "Two\nlines")), Older.None))
        compose.onNodeWithText("No").assert(hasClickAction().not())
        compose.onNodeWithText("Two").performClick()
        compose.onNodeWithText("Two\nlines").assertIsDisplayed()
    }

    @Test
    fun aLostConnectionIsABannerWithAWayBack() {
        show(ChatState.Content(listOf(ChatRow.Failure("1", "No")), Older.None, ChatProblem.NotConnected))
        compose.onNodeWithText("The computer is not connected.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), events)
    }

    /** Three turns, each a message of the person and a long answer. */
    private fun turns(): List<ChatRow> = List(3) { turn ->
        listOf(ChatRow.Message("$turn", "question $turn")) +
            List(MANY) { ChatRow.Reply("$turn/$it", MarkdownBlock.Paragraph(RichLine("answer $turn $it"))) }
    }.flatten()

    @Test
    fun theMessageOfTheTurnStaysInViewAndLeadsBackToItsPlace() {
        show(ChatState.Content(turns(), Older.None))
        val pinned = compose.onNode(hasText("question 2") and hasClickAction())
        pinned.assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("answer 2 0").assertIsDisplayed()
        compose.onNodeWithText("answer 2 ${MANY - 1}").assertDoesNotExist()
        compose.onNode(hasText("question 2") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun eachStepGoesOneTurnBackAndTheFirstOneAsksForOlderMessages() {
        show(ChatState.Content(turns(), Older.More))
        for (turn in 2 downTo 0) {
            compose.onNodeWithContentDescription("Previous turn").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("answer $turn 0").assertIsDisplayed()
        }
        events.clear()
        compose.onNodeWithContentDescription("Previous turn").performClick()
        assertEquals(listOf("older"), events)
        compose.onNodeWithContentDescription("Jump to latest").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("answer 2 ${MANY - 1}").assertIsDisplayed()
    }

    @Test
    fun aShortConversationHasNothingToStepThrough() {
        show(ChatState.Content(listOf(ChatRow.Message("0", "question"), reply("1", "answer")), Older.None))
        compose.onNodeWithContentDescription("Previous turn").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your message for this turn").assertDoesNotExist()
    }

    @Test
    fun aTapOnTheTitleStepsBackToo() {
        show(ChatState.Content(turns(), Older.None))
        compose.onNodeWithText("My session").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("answer 2 0").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aRowThatOpensAtTheEndKeepsItsControlWhereItWas() {
        val before = List(MANY) { reply("$it", "line $it") }
        var rows by mutableStateOf(before + step(StepOutcome.Done, Expansion.Closed))
        val opening = ChatActions({}, {}, {}, onToggle = {
            val detail = List(MANY) { line -> reply("d$line", "detail $line") }
            rows = before + step(StepOutcome.Done, Expansion.Open) + detail
        }, onOpenLink = {})
        compose.setContent {
            FamiliarTheme { ChatScreen("My session", content(*rows.toTypedArray()), opening, ChatParts({ NOW })) }
        }
        val top = compose.onNodeWithText("ls -a", substring = true).getBoundsInRoot().top

        compose.onNodeWithText("ls -a", substring = true).performClick()

        compose.onNodeWithText("detail 0").assertIsDisplayed()
        compose.onNodeWithText("ls -a", substring = true).assertTopPositionInRootIsEqualTo(top)
    }

    @Test
    fun aMessageSentFromThePhoneGoesToTheEnd() {
        var sent by mutableIntStateOf(0)
        show(content(*Array(MANY) { reply("$it", "line $it") }), ChatParts(now = { NOW }, sent = { sent }))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(MANY / 2)
        compose.onNodeWithText("line ${MANY - 1}").assertDoesNotExist()

        sent = 1

        compose.onNodeWithText("line ${MANY - 1}").assertIsDisplayed()
    }

    @Test
    fun aLongPressOnALinkOffersToCopyItAndFollowsNothing() {
        val line = RichLine("the notes", listOf(InlineSpan(0, 9, InlineStyle.Link("https://example.com/notes"))))
        show(content(ChatRow.Reply("1", MarkdownBlock.Paragraph(line))))

        compose.onNodeWithText("the notes").performTouchInput { longClick(centerLeft + Offset(8f, 0f)) }

        compose.onNodeWithText("https://example.com/notes").assertIsDisplayed()
        compose.onNodeWithText("Copy link").performClick()
        compose.onNodeWithText("Copy link").assertDoesNotExist()
        assertEquals(emptyList(), events)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aRightClickOnALinkOffersTheSameMenu() {
        val line = RichLine("the notes", listOf(InlineSpan(0, 9, InlineStyle.Link("https://example.com/notes"))))
        show(content(ChatRow.Reply("1", MarkdownBlock.Paragraph(line))))

        compose.onNodeWithText("the notes").performMouseInput { rightClick(centerLeft + Offset(8f, 0f)) }

        compose.onNodeWithText("Copy link").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aPathCanBeCopiedFromALongPressAlsoRelativeToTheProject() {
        val line = RichLine("src/a.kt", listOf(InlineSpan(0, 8, InlineStyle.Path("src/a.kt", isInCode = false))))
        compose.setContent {
            CompositionLocalProvider(LocalProjectFolder provides "/home/ana/app") {
                FamiliarTheme {
                    val shown = content(ChatRow.Reply("1", MarkdownBlock.Paragraph(line)))
                    ChatScreen("s", shown, actions, ChatParts({ NOW }))
                }
            }
        }

        compose.onNodeWithText("src/a.kt").performTouchInput { longClick(centerLeft + Offset(8f, 0f)) }

        compose.onNodeWithText("/home/ana/app/src/a.kt").assertIsDisplayed()
        compose.onNodeWithText("Copy path").assertIsDisplayed()
        compose.onNodeWithText("Copy relative path").assertIsDisplayed()
        compose.onNodeWithText("Open").assertDoesNotExist()
    }

    @Test
    fun theLinesOfAReplyBeingWrittenShowPlainAndHideNothing() {
        val lines = listOf("**not bold** yet", "a\u202Eb")
        show(content(reply("1", "asked")), ChatParts(now = { NOW }, writing = { lines }))

        compose.onNodeWithText("**not bold** yet\na\\u202Eb").assertIsDisplayed()
    }

    @Test
    fun aFenceInsideADocumentStaysABoxOfCode() {
        val source = (1..NESTED).fold("text") { body, depth ->
            val fence = "`".repeat(depth + 2)
            "${fence}markdown\n$body\n$fence"
        }

        show(content(ChatRow.Reply("1", NativeMarkdown.parse(source).single())))

        compose.onAllNodesWithText("Show source").assertCountEquals(1)
    }

    @Test
    fun aLetterReadsAsADocumentAndShowsItsSourceOnRequest() {
        val text = "Dear Ana,\n\nThank you for the notes you sent to me yesterday."
        show(content(ChatRow.Reply("1", MarkdownBlock.Code("letter", text))))

        compose.onNodeWithText("Letter").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy text").assertHasClickAction()
        compose.onNodeWithText("Show source").performClick()
        compose.onNodeWithText("Show preview").assertIsDisplayed()
    }

    @Test
    fun aReplyIsCopiedFromItsEndAndTheCopyIsConfirmed() {
        show(content(ChatRow.Reply("1", MarkdownBlock.Paragraph(RichLine("done")), source = "done")))

        compose.onNodeWithContentDescription("Copy reply").performClick()

        compose.onNodeWithContentDescription("Copied").assertIsDisplayed()
    }

    private fun hasNoCustomActions() = SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions)

    private fun shownOnAComputer(found: Map<String, PathKind>, vararg lines: String) {
        val links = PathLinks(found, { events += "check $it" }, { events += "file $it" }, { events += "folder $it" })
        val blocks = NativeMarkdown.parse(lines.joinToString("\n\n"))
        val shown = content(*blocks.mapIndexed { index, block -> ChatRow.Reply("$index", block) }.toTypedArray())
        compose.setContent {
            CompositionLocalProvider(LocalPathLinks provides links) {
                FamiliarTheme { ChatScreen("s", shown, actions, ChatParts({ NOW })) }
            }
        }
    }

    @Test
    fun aPathThatIsOnTheComputerOpensWithItsLine() {
        shownOnAComputer(mapOf("src/a.kt" to PathKind.File), "src/a.kt:12")

        compose.onNodeWithText("src/a.kt:12").performFirstLinkClick()

        assertEquals(listOf("check [src/a.kt]", "file src/a.kt:12"), events)
    }

    @Test
    fun aPathThatIsNotThereIsPlainText() {
        shownOnAComputer(emptyMap(), "src/gone.kt")

        compose.onNodeWithText("src/gone.kt").assert(hasNoClickAction()).assert(hasNoCustomActions())

        assertEquals(listOf("check [src/gone.kt]"), events)
    }

    @Test
    fun theMenuOfAPathThatIsThereOpensItAndShowsItsFolder() {
        shownOnAComputer(mapOf("src/a.kt" to PathKind.File), "src/a.kt")

        compose.onNodeWithText("src/a.kt").performTouchInput { longClick(centerLeft + Offset(8f, 0f)) }
        compose.onNodeWithText("Show in folder").performClick()

        assertEquals("folder src/a.kt", events.last())
    }

    @Test
    fun aLinkToAFileThatIsThereOpensItWithoutAsking() {
        shownOnAComputer(mapOf("docs/plan.md" to PathKind.File), "[plan](docs/plan.md)")

        compose.onNodeWithText("plan").performFirstLinkClick()

        assertEquals("file docs/plan.md", events.last())
    }
}

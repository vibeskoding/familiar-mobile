package com.vibeskoding.familiar.app.ui.approvals

import android.Manifest
import android.app.Application
import android.content.ClipboardManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.adapter.cli.hooks.RequestReader
import com.vibeskoding.familiar.adapter.cli.hooks.RequestTicket
import com.vibeskoding.familiar.app.adapter.approvals.JvmSha256
import com.vibeskoding.familiar.app.presentation.approvals.CardProblem
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.inputPieces
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.ExpiryReason
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.TapGuard
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The card on a phone; [WideRequestCardTest] runs the same tests on a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp")
open class RequestCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val answers = mutableListOf<PersonAnswer>()
    private var repairs = 0
    private var state by mutableStateOf<CardState>(CardState.Pending)

    /** The manifest asks for it and every phone grants it at install; the test's application starts without it. */
    @Before
    fun grantOverlayPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.HIDE_OVERLAY_WINDOWS)
    }

    private fun requestOf(tool: String, input: String, extra: String, id: Char = '0'): ApprovalRequest {
        val text = """{"session_id":"$SESSION","cwd":"/srv/app","tool_name":"$tool","tool_input":$input$extra}"""
        val ticket = RequestTicket(1, "$id".repeat(32), 0)
        return assertNotNull(RequestReader(JvmSha256).read(ticket, text.encodeToByteArray()))
    }

    private fun card(tool: String = "Bash", input: String = NPM, extra: String = "") {
        val request = requestOf(tool, input, extra)
        pieces = inputPieces(request).size
        shown = request
        compose.setContent {
            FamiliarTheme {
                val actions = CardActions(
                    onAnswer = { answers += it },
                    onOpenTerminal = {},
                    onOpenCards = { repairs++ },
                )
                shown?.let { RequestCard(CardUi(it, state, problem), actions, now = { compose.mainClock.currentTime }) }
            }
        }
        settle()
    }

    private fun scrollInputToItsEnd() {
        compose.onNodeWithContentDescription("Input, verbatim").performScrollToIndex(pieces - 1)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Input, verbatim")
            .performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> assertTrue(scroll(0f, FAR)) }
        compose.waitForIdle()
    }

    /** Lets the time pass that a card has to stand still before a press counts. */
    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(TapGuard.SETTLE_MS)
    }

    private var pieces = 0
    private var shown by mutableStateOf<ApprovalRequest?>(null)
    private var problem by mutableStateOf<CardProblem?>(null)

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        settle()
    }

    private fun menu(entry: String) {
        compose.onNodeWithContentDescription("More actions").performClick()
        tap(entry)
    }

    @Test
    fun aShortRequestIsAllowedOnce() {
        card()
        compose.onNodeWithText("Run: npm test").assertIsDisplayed()
        compose.onNodeWithText("In /srv/app").assertIsDisplayed()
        tap("Allow once")
        assertEquals(listOf<PersonAnswer>(PersonAnswer.AllowOnce), answers)
    }

    @Test
    fun aLongRequestIsAllowedOnlyAfterItsEndWasOnTheScreen() {
        card(input = """{"command":"echo safe${"\\n".repeat(400)}rm -rf ~"}""")
        compose.onNodeWithText("Allow once").assertIsNotEnabled()
        compose.onNodeWithText("Deny").assertIsEnabled()
        compose.onNodeWithText("Scroll to the end of the input to allow it.").assertIsDisplayed()
        scrollInputToItsEnd()
        compose.onNodeWithText("Allow once").assertIsEnabled()
    }

    /** The next request takes the place of an answered one; it must not start where the last one was left. */
    @Test
    fun aSecondLongRequestStartsUnread() {
        val long = { first: String -> """{"command":"$first${"\\n".repeat(400)}end"}""" }
        card(input = long("FIRST"))
        scrollInputToItsEnd()
        compose.onNodeWithText("Allow once").assertIsEnabled()

        // Also when the two inputs are equal: it is another request.
        listOf(long("SECOND") to '1', long("SECOND") to '2').forEach { (input, id) ->
            shown = requestOf("Bash", input, extra = "", id)
            settle()
            // The title and the first piece of the input, which a list left at its end would not draw.
            compose.onAllNodesWithText("SECOND", substring = true).assertCountEquals(2)
            compose.onNodeWithText("Allow once").assertIsNotEnabled()
            scrollInputToItsEnd()
            compose.onNodeWithText("Allow once").assertIsEnabled()
        }
    }

    @Test
    fun hiddenCharactersAndEveryFieldAreShown() {
        card(input = """{"command":"ls \u202Ex","dangerouslyDisableSandbox":true}""")
        compose.onNodeWithText("""ls \u202Ex""").assertExists()
        compose.onNodeWithText("dangerouslyDisableSandbox:").assertExists()
        compose.onNodeWithText("true").assertExists()
    }

    @Test
    fun aPressThatComesTooEarlyAnswersNothing() {
        card()
        state = CardState.Failed
        compose.waitForIdle()
        compose.onNodeWithText("Deny").performClick()
        compose.waitForIdle()
        assertEquals(emptyList(), answers)
        compose.onNodeWithText("Tap ignored: too quick. Check the card.").assertExists()
        settle()
        tap("Deny")
        assertEquals(listOf<PersonAnswer>(PersonAnswer.Deny), answers)
    }

    @Test
    fun alwaysAllowShowsTheRuleAndWhereItIsKeptBeforeItCanBeChosen() {
        card(extra = ""","permission_suggestions":$RULE""")
        compose.onNodeWithText("Bash(npm test:*)").assertDoesNotExist()
        menu("Always allow…")
        compose.onNodeWithText("Bash(npm test:*)").assertIsDisplayed()
        val place = "Always allow in this project, only for you (.claude/settings.local.json):"
        compose.onNodeWithText(place).assertExists()
        assertEquals(emptyList(), answers)
        tap("Always allow")
        assertEquals(listOf<PersonAnswer>(PersonAnswer.AlwaysAllow), answers)
    }

    @Test
    fun alwaysAllowWaitsUntilTheInputWasRead() {
        val lines = "\\n".repeat(400)
        card(input = """{"command":"echo safe${lines}rm -rf ~"}""", extra = ""","permission_suggestions":$RULE""")
        menu("Always allow…")
        compose.onNodeWithText("Bash(npm test:*)").assertDoesNotExist()
        compose.onNodeWithText("Always allow").assertDoesNotExist()
        assertEquals(emptyList(), answers)
    }

    @Test
    fun aLongListOfRulesIsConfirmedOnlyAfterItsLastRuleWasOnTheScreen() {
        val rules = (1..50).joinToString(",") { """{"toolName":"Tool$it"}""" }
        val proposal = """[{"type":"addRules","rules":[$rules],"behavior":"allow","destination":"session"}]"""
        card(extra = ""","permission_suggestions":$proposal""")
        menu("Always allow…")
        compose.onNodeWithText("Always allow").assertIsNotEnabled()
        // One line for the place, then the rules.
        compose.onNodeWithTag(RULES_TAG).performScrollToIndex(50)
        settle()
        compose.onNodeWithText("Always allow").assertIsEnabled()
    }

    @Test
    fun aQuestionWithAnUnknownPartShowsIt() {
        val questions = """[{"question":"Which?","options":[{"label":"Red","preview":"SECRET PART"}]}]"""
        card("AskUserQuestion", """{"questions":$questions}""")
        compose.onNodeWithText("SECRET PART", substring = true).assertExists()
    }

    @Test
    fun withoutAProposalThereIsNoAlwaysAllow() {
        card()
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Deny and say what to do instead…").assertExists()
        compose.onNodeWithText("Always allow…").assertDoesNotExist()
    }

    @Test
    fun aReasonIsSentWithTheDenialAndAnEmptyOneIsAPlainDenial() {
        card()
        menu("Deny and say what to do instead…")
        tap("Deny")
        compose.onNode(hasSetTextAction()).performTextInput("Use pnpm")
        settle()
        tap("Deny")
        assertEquals(listOf(PersonAnswer.Deny, PersonAnswer.DenyWithReason("Use pnpm")), answers)
    }

    @Test
    fun aQuestionIsAnsweredWithItsLabels() {
        val options = """[{"label":"Red"},{"label":"Blue","description":"calm"}]"""
        card("AskUserQuestion", """{"questions":[{"question":"Which colour?","options":$options}]}""")
        compose.onNodeWithText("Send answer").assertIsNotEnabled()
        tap("Red")
        tap("Blue")
        tap("Send answer")
        assertEquals(listOf<PersonAnswer>(PersonAnswer.Answers(mapOf("Which colour?" to "Blue"))), answers)
    }

    /** What is copied is the plan itself: a hidden character stays one, and no mark is added (DEC-227). */
    @Test
    fun aPlanIsCopiedAsItIsWritten() {
        card("ExitPlanMode", """{"plan":"1. Do it\u202E\n```mermaid\nx\n```"}""")
        compose.onNodeWithText("""1. Do it\u202E""", substring = true).assertExists()
        compose.onNodeWithText("```mermaid", substring = true).assertExists()
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Copy plan").performClick()
        compose.waitForIdle()
        val clipboard = ApplicationProvider.getApplicationContext<Application>()
            .getSystemService(ClipboardManager::class.java)
        val copied = clipboard.primaryClip?.getItemAt(0)?.text
        val source = listOf("1. Do it${'\u202E'}", "```mermaid", "x", "```")
        assertEquals(source, "$copied".lines())
        assertEquals(emptyList(), answers)
    }

    @Test
    @Config(qualifiers = "w780dp-h360dp")
    fun inALowWindowTheButtonsStayInView() {
        val long = (1..200).joinToString("\\n") { "echo $it" }
        card(input = """{"command":"$long"}""")
        compose.onNodeWithText("Show more").performClick()
        val box = compose.onNodeWithContentDescription("Input, verbatim").getUnclippedBoundsInRoot()
        assertTrue(box.height <= LOW_WINDOW * SHARE, "the box is ${box.height} high")
        compose.onNodeWithText("Deny").assertExists().assertIsEnabled()
    }

    @Test
    fun theTwoButtonsAreAsWideAsTheirTexts() {
        card()
        val deny = compose.onNodeWithText("Deny").getUnclippedBoundsInRoot()
        val allow = compose.onNodeWithText("Allow once").getUnclippedBoundsInRoot()
        val card = compose.onNodeWithContentDescription("Input, verbatim").getUnclippedBoundsInRoot()
        assertTrue(deny.width + allow.width < card.width, "the buttons fill the row")
        assertEquals(deny.height, allow.height)
    }

    @Test
    fun aPlanIsApprovedOrSentBack() {
        card("ExitPlanMode", """{"plan":"1. Do it"}""")
        compose.onNodeWithText("Plan ready for review").assertIsDisplayed()
        tap("Approve plan")
        tap("Keep planning")
        assertEquals(listOf(PersonAnswer.ApprovePlan, PersonAnswer.Deny), answers)
    }

    @Test
    fun whileAnAnswerIsOnItsWayNoOtherCanBeGiven() {
        card()
        state = CardState.Sending(CardDecision.Allowed)
        compose.waitForIdle()
        compose.onNodeWithText("Allow once").assertIsNotEnabled()
        compose.onNodeWithText("Deny").assertIsNotEnabled()
        compose.onNodeWithText("Sending your answer…").assertExists()
    }

    @Test
    fun aClosedRequestSaysWhatBecameOfItAndHasNoControlThatLooksLikeAnAnswer() {
        card()
        state = CardState.AnsweredOnComputer
        compose.waitForIdle()
        compose.onNodeWithText("Answered on the computer").assertExists()
        compose.onNodeWithText("Deny").assertDoesNotExist()
        compose.onNodeWithText("Allow once").assertDoesNotExist()
        compose.onNodeWithContentDescription("More actions").assertDoesNotExist()
        compose.onNodeWithText("Run: npm test").assertExists()
    }

    @Test
    fun anExpiredRequestSaysOnlyTheCauseThatTheAppSaw() {
        card()
        val causes = mapOf(
            ExpiryReason.NoAnswer to
                "No answer within 10 minutes. If the session still asks, answer it in the Terminal.",
            ExpiryReason.TurnEnded to "The turn stopped before an answer.",
            ExpiryReason.Refused to "The request changed or closed, so your answer was not sent.",
            ExpiryReason.Unknown to
                "Closed before an answer was confirmed. If the session still asks, answer it in the Terminal.",
        )
        causes.forEach { (why, text) ->
            state = CardState.Expired(why)
            compose.waitForIdle()
            compose.onNodeWithText("Expired").assertExists()
            compose.onNodeWithText(text).assertExists()
        }
    }

    @Test
    fun everyProblemSaysWhatToDo() {
        card()
        val texts = mapOf(
            CardProblem.NotConfirmed to "Not confirmed. Nothing was sent.",
            CardProblem.AlreadyAnswered to "This request is already answered.",
            CardProblem.TooLong to "Not sent: make the answer shorter.",
        )
        texts.forEach { (error, text) ->
            problem = error
            compose.onNodeWithText(text).assertExists()
        }
    }

    @Test
    fun aLostKeyOrChangedFilesLeadToThePageThatRepairsThem() {
        card()
        compose.onNodeWithText("Set up again").assertDoesNotExist()
        listOf(CardProblem.KeyLost, CardProblem.CardsOff).forEach { error ->
            problem = error
            compose.onNodeWithText("Set up again").performClick()
        }
        assertEquals(2, repairs)
        problem = CardProblem.NotSent
        compose.onNodeWithText("Set up again").assertDoesNotExist()
        assertEquals(emptyList(), answers)
    }

    private companion object {
        val LOW_WINDOW = 360.dp
        const val SHARE = 0.6f
        const val SESSION = "7b0c1a52-9f3e-4d21-8a77-0123456789ab"
        const val RULE = """[{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],""" +
            """"behavior":"allow","destination":"localSettings"}]"""
        const val NPM = """{"command":"npm test"}"""
        const val FAR = 100_000f
    }
}

@Config(sdk = [36], qualifiers = "w1000dp-h700dp")
class WideRequestCardTest : RequestCardTest()

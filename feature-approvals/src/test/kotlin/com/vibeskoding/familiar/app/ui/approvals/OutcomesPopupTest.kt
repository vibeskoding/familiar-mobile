package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.OutcomesUi
import com.vibeskoding.familiar.app.presentation.approvals.exampleRequest
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.ExpiryReason
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The Approvals button of the message box and its popup (DEC-194, US-038.8, US-187.2). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp")
open class OutcomesPopupTest {
    @get:Rule
    val compose = createComposeRule()

    private var ui by mutableStateOf(OutcomesUi())
    private val seen = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private fun show(shown: OutcomesUi) {
        ui = shown
        compose.setContent {
            FamiliarTheme {
                val actions = OutcomeActions(
                    onShown = { cards -> seen += cards.map { it.request.decision.id } },
                    onDetails = { opened += it.request.decision.id },
                )
                ApprovalsButton(ui, actions)
            }
        }
    }

    private fun closed(id: String, state: CardState) = CardUi(exampleRequest(id), state, closedAtMillis = 0L)

    @Test
    fun thereIsNoButtonWhileThePopupWouldBeEmpty() {
        show(OutcomesUi(isWaiting = true))
        compose.onNodeWithText("Approvals", substring = true).assertDoesNotExist()
    }

    @Test
    fun theButtonCountsWhatWasNotShownAndOpensTheOutcomes() {
        val cards = listOf(
            closed("b", CardState.AnsweredHere(CardDecision.Denied)),
            closed("a", CardState.Expired(ExpiryReason.TurnEnded)),
        )
        show(OutcomesUi(cards, unseen = 2))
        compose.onNodeWithText("Approvals · 2").performClick()
        compose.onNodeWithText("Denied by you · ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Expired · ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("The turn stopped before an answer.", substring = true).assertIsDisplayed()
        compose.waitForIdle()
        assertEquals(listOf("b", "a"), seen)
        compose.onNodeWithText("Denied by you · ", substring = true).performClick()
        compose.waitForIdle()
        assertEquals(listOf("b"), opened)
        compose.onNodeWithText("Denied by you · ", substring = true).assertDoesNotExist()
    }

    @Test
    fun aWaitingRequestIsNamedBeforeTheNoteOfTheBypassMode() {
        show(OutcomesUi(isBypass = true, isWaiting = true))
        compose.onNodeWithText("Approvals").performClick()
        compose.onNodeWithText("A request waits for your answer.").assertIsDisplayed()
        compose.onNodeWithText("Bypass mode: rarely asks").assertIsDisplayed()
        val detail = "The agent rarely asks in this mode, but a request can still appear here."
        compose.onNodeWithContentDescription("Bypass mode: rarely asks. $detail").assertExists()
        compose.onNodeWithText(detail).assertDoesNotExist()
        compose.onNodeWithText("Bypass mode: rarely asks", useUnmergedTree = true)
            .performTouchInput { longClick() }
        compose.onNodeWithText(detail).assertIsDisplayed()
    }

    /** The mode that asks has no line, and no text says that a mode never asks. */
    @Test
    fun aModeThatAsksHasNoNote() {
        show(OutcomesUi(listOf(closed("a", CardState.AnsweredOnComputer))))
        compose.onNodeWithText("Approvals").performClick()
        compose.onNodeWithText("Bypass", substring = true).assertDoesNotExist()
    }
}

@Config(sdk = [36], qualifiers = "w1000dp-h700dp")
class WideOutcomesPopupTest : OutcomesPopupTest()

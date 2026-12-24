package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.TurnState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Bare commands and the pickers that send one: nothing that opens a screen on the computer is ever typed. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
internal class CommandDockTest : DockRig() {
    @Test
    fun aBareCommandOfAScreenIsNeverTypedAndOffersTheTerminal() {
        show()
        type("/theme")
        tap("Send")
        compose.onNodeWithText("This changes how the terminal looks or takes input.").assertIsDisplayed()
        assertEquals("", field.text.toString())
        compose.onNodeWithText("Open Terminal").performClick()
        settle()
        assertEquals(listOf("terminal"), opened)
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun resumeOpensTheSessionListAndContextItsSheet() {
        services.feed.use.value = ContextUse(usedTokens = 1_000, limitTokens = 200_000, compactAtTokens = null)
        show()
        type("/resume")
        tap("Send")
        assertEquals(listOf("sessions"), opened)
        type("/context")
        tap("Send")
        compose.onNodeWithText("Compact now").assertIsDisplayed()
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun aWindowSizeRunsTheCommandOnceAndAWrongOneSaysWhy() {
        services.feed.use.value = ContextUse(usedTokens = 1_000, limitTokens = 200_000, compactAtTokens = null)
        show()
        type("/autocompact")
        tap("Send")
        compose.onNodeWithContentDescription("Your own size, for example 500k").performTextInput("99999")
        compose.onNodeWithText("Set size").performScrollTo().performClick()
        settle()
        compose.onNodeWithText("At least 100k.").assertExists()
        compose.onNodeWithText("400k").performScrollTo().performClick()
        settle()
        assertEquals(listOf("/autocompact 400k"), services.terminal.typed)
    }

    @Test
    fun aCommandWithAnArgumentIsSent() {
        show()
        type("/model opus")
        tap("Send")
        assertEquals(listOf("/model opus"), services.terminal.typed)
    }

    @Test
    fun aWaitingMessageCannotBecomeABareCommand() {
        show(TurnState.Working)
        type("first")
        tap("Queue message")
        type("draft")
        tap("Edit: first")
        compose.onNodeWithContentDescription("Edit queued message").performTextReplacement("/theme")
        val refusal = "This command opens a screen by itself. Type it in the message box instead."
        compose.onNodeWithText(refusal).assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        settle()
        services.feed.turnState.value = TurnState.Idle
        settle()
        settle()
        assertEquals(listOf("first"), services.terminal.typed)
    }

    @Test
    fun aBareModelCommandOpensThePickerAndAChoiceIsSent() {
        show()
        type("/model")
        tap("Send")
        assertEquals(emptyList(), services.terminal.typed)
        compose.onNodeWithText("opus").performScrollTo().performClick()
        settle()
        assertEquals(listOf("/model opus"), services.terminal.typed)
    }

    @Test
    fun theMenuOffersModelAndEffort() {
        show()
        tap("Add to message")
        compose.onNodeWithText("Model and effort").performClick()
        settle()
        compose.onNodeWithText("high").performScrollTo().performClick()
        settle()
        assertEquals(listOf("/effort high"), services.terminal.typed)
    }
}

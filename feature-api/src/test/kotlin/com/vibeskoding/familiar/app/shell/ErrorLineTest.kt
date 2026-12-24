package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ErrorLineTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(text: String) = compose.setContent { FamiliarTheme { ErrorLine(text, Modifier.width(200.dp)) } }

    @Test
    fun aShortErrorIsNamedWithoutTheColourAndIsNoControl() {
        show("Name already used")
        compose.onNodeWithContentDescription("Error").assertIsDisplayed()
        compose.onNodeWithText("Name already used").assertHasNoClickAction()
        compose.onNode(hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun aLongErrorStandsOnOneLineUntilItIsTapped() {
        val text = "The computer answered, but no SSH server listens on this port. Start the SSH server there."
        show(text)
        val oneLine = compose.onNodeWithText(text).getBoundsInRoot().height
        compose.onNode(hasClickAction()).performClick()
        assertTrue(compose.onNodeWithText(text).getBoundsInRoot().height > oneLine * 2)
        compose.onNode(hasClickAction()).assertDoesNotExist()
    }
}

package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.composer.ComposerWiring
import com.vibeskoding.familiar.app.composer.testSession
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val HALF_DP = 0.5f

/** The footer of the box: the owner's equal insets, and the place another feature has in it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
internal class ComposerFooterTest : DockRig() {
    @Test
    fun theApprovalsSlotStandsInTheFooter() {
        services.connect(true)
        val approvals = SessionSlot { _, _, _ -> FamiliarText("Approvals here") }
        val composer = ComposerWiring(services, dispatcher, approvals).composer
        val nowhere = object : Navigator {
            override fun open(destination: Destination) = Unit

            override fun back() = Unit
        }
        compose.setContent { FamiliarTheme { composer.Content(testSession, nowhere, Modifier) } }
        settle()

        compose.onNodeWithText("Approvals here").assertIsDisplayed()
    }

    @Test
    fun theSendButtonIsAsFarFromTheBottomOfTheBoxAsFromItsSide() {
        services.connect(true)
        compose.setContent {
            FamiliarTheme {
                Box(Modifier.width(360.dp).testTag("box")) { ComposerDock(presenter, mentions, { field }, places) }
            }
        }
        settle()
        // Focused and with text, as it is while the keyboard is open.
        type("hello")
        settle()

        val box = compose.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val send = compose.onNodeWithContentDescription("Send").getUnclippedBoundsInRoot()

        assertEquals((box.right - send.right).value, (box.bottom - send.bottom).value, HALF_DP)
    }
}

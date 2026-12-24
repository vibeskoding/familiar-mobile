package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val HALF_DP = 0.5f

/** The owner's standard of equal insets, for the button nearest to the corner of the box. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
internal class ComposerInsetTest : DockRig() {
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

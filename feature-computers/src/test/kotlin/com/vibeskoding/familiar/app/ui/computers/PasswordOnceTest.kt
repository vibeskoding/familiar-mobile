package com.vibeskoding.familiar.app.ui.computers

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** US-072.1: the screen with the password of the computer is a protected one. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PasswordOnceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun isCaptureBlocked() =
        compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test
    fun captureIsBlockedOnlyWhileTheFieldIsThereAndTheTextReachesNoService() {
        var isShown by mutableStateOf(false)
        val sent = mutableListOf<String>()
        compose.setContent {
            FamiliarTheme {
                if (isShown) PasswordOnce("user", PasswordInstall.Idle) { sent += it.concatToString() }
            }
        }
        assertFalse(compose.runOnIdle(::isCaptureBlocked))

        isShown = true
        compose.waitForIdle()
        assertTrue(compose.runOnIdle(::isCaptureBlocked))
        compose.onNode(hasSetTextAction()).performTextInput("canary")
        val everythingSaid = compose.onRoot(useUnmergedTree = true).printToString()
        assertFalse("canary" in everythingSaid, everythingSaid)
        assertEquals(emptyList(), sent)

        isShown = false
        compose.waitForIdle()
        assertFalse(compose.runOnIdle(::isCaptureBlocked))
    }
}

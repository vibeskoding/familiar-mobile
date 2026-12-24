package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class LocalDataGateTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    private fun show(isNewer: Boolean, canDelete: Boolean = true) {
        val data = object : LocalData {
            override suspend fun isFromNewerVersion() = isNewer

            override suspend fun deleteAll(): Boolean {
                done += "deleted"
                return canDelete
            }
        }
        compose.setContent {
            FamiliarTheme { LocalDataGate(data, { done += "again" }) { BasicText("the app") } }
        }
    }

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test
    fun dataOfThisVersionShowsTheApp() {
        show(isNewer = false)
        compose.onNodeWithText("the app").assertIsDisplayed()
    }

    @Test
    fun newerDataIsKeptUntilThePersonConfirms() {
        show(isNewer = true)
        compose.onNodeWithText("the app").assertDoesNotExist()
        compose.onNodeWithText("Delete all data").performClick()
        inDialog("Cancel").performClick()
        compose.runOnIdle { assertEquals(emptyList(), done) }
        compose.onNodeWithText("Delete all data").performClick()
        inDialog("Delete all data").performClick()
        compose.runOnIdle { assertEquals(listOf("deleted", "again"), done) }
    }

    @Test
    fun aFailedDeletionIsSaidAndCanBeTriedAgain() {
        show(isNewer = true, canDelete = false)
        repeat(2) {
            compose.onNodeWithText("Delete all data").performClick()
            inDialog("Delete all data").performClick()
        }
        compose.onNodeWithText("The data could not be deleted.", substring = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("deleted", "deleted"), done) }
    }
}

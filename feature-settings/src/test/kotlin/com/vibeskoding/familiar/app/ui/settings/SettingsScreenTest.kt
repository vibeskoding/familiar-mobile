package com.vibeskoding.familiar.app.ui.settings

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.settings.ChoiceItem
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SectionUi
import com.vibeskoding.familiar.app.presentation.settings.SettingsFailure
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.presentation.settings.SettingsSection
import com.vibeskoding.familiar.app.presentation.settings.SettingsUi
import com.vibeskoding.familiar.app.presentation.settings.SliderItem
import com.vibeskoding.familiar.app.presentation.settings.SwitchItem
import com.vibeskoding.familiar.app.ui.update.UpdateActions
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val COMPACT = DpSize(360.dp, 640.dp)
private val EXPANDED = DpSize(1280.dp, 800.dp)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp")
class SettingsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()
    private val actions = SettingsActions(
        moves = SettingsMoves(
            { events += "back" },
            { events += "open $it" },
            { events += "about" },
            { events += "report" },
        ),
        switch = { item, on -> events += "$item $on" },
        choose = { item, choice -> events += "$item ${choice.key}" },
        slide = { item, value -> events += "$item $value" },
        clear = { events += "clear ${it?.label}" },
        updates = UpdateActions({}, {}, {}, {}, {}),
    )
    private val desk = Computer(1, "Desk", SshAddress("desk.lan", 22, "user"))
    private val ui = SettingsUi(
        listOf(
            SectionUi(SettingsSection.Appearance, listOf(SettingsRow.Choice(ChoiceItem.Theme, "dark"))),
            SectionUi(
                SettingsSection.Security,
                listOf(
                    SettingsRow.Switch(SwitchItem.AppLock, true),
                    SettingsRow.Switch(SwitchItem.ProtectScreens, false),
                    SettingsRow.Place(PlaceItem.ApprovalHistory),
                ),
            ),
            SectionUi(SettingsSection.Storage, listOf(SettingsRow.Clear(null, 0), SettingsRow.Clear(desk, 1_536))),
        ),
    )

    private fun show(size: DpSize, content: @Composable () -> Unit) = compose.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { FamiliarTheme { content() } }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun systemBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun onAPhoneACategoryOpensItsOwnPageAndBackLeavesIt() {
        show(COMPACT) { SettingsScreen(ui, actions) }
        compose.onNodeWithText("App lock").assertDoesNotExist()
        tap("Privacy and security")
        compose.onNodeWithText("App lock").assertIsDisplayed()
        compose.onNodeWithText("Appearance").assertDoesNotExist()
        systemBack()
        compose.onNodeWithText("Appearance").assertIsDisplayed()
        tap("About")
        assertEquals(listOf("about"), events)
    }

    @Test
    fun onAWideWindowTheCategoriesStayBesideTheOpenOne() {
        show(EXPANDED) { SettingsScreen(ui, actions) }
        compose.onNodeWithText("Appearance").assertIsDisplayed()
        compose.onNodeWithText("Dark").assertIsSelected()
        tap("Privacy and security")
        compose.onNodeWithText("App lock").assertIsDisplayed()
        compose.onNodeWithText("Appearance").assertIsDisplayed()
    }

    @Test
    fun theOpenCategoryStaysWhenTheWindowChangesItsWidth() {
        var size by mutableStateOf(EXPANDED)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                FamiliarTheme { SettingsScreen(ui, actions) }
            }
        }
        tap("Storage")
        size = COMPACT
        compose.onNodeWithText("Clear cached data of Desk").assertIsDisplayed()
        size = EXPANDED
        compose.onNodeWithText("Clear cached data of Desk").assertIsDisplayed()
    }

    @Test
    fun aChoiceAndASwitchReportWhatWasTapped() {
        show(EXPANDED) { SettingsScreen(ui, actions) }
        tap("Light")
        tap("Privacy and security")
        compose.onNodeWithText("Protect all screens").assertIsOff().performClick()
        tap("Approval history")
        assertEquals(listOf("Theme light", "ProtectScreens true", "open ApprovalHistory"), events)
    }

    @Test
    fun turningTheAppLockOffAsksFirst() {
        show(EXPANDED) { SettingsScreen(ui, actions) }
        tap("Privacy and security")
        compose.onNodeWithText("App lock").assertIsOn().performClick()
        assertEquals(emptyList(), events)
        tap("Cancel")
        assertEquals(emptyList(), events)
        tap("App lock")
        tap("Turn off")
        assertEquals(listOf("AppLock false"), events)
    }

    @Test
    fun clearingTheCacheAsksFirst() {
        show(EXPANDED) { SettingsScreen(ui, actions) }
        tap("Storage")
        compose.onNodeWithText("1.5 KiB on this phone.").assertIsDisplayed()
        compose.onNodeWithText("0 B on this phone. Your computers, keys and settings stay.").assertIsDisplayed()
        tap("Clear cached data of Desk")
        assertEquals(emptyList(), events)
        tap("Clear")
        assertEquals(listOf("clear Desk"), events)
    }

    @Test
    fun aChangeThatWasNotKeptIsSaidAtEveryWidth() {
        show(COMPACT) { SettingsScreen(ui.copy(failure = SettingsFailure.NotSaved), actions) }
        compose.onNodeWithText("could not be saved", substring = true).assertIsDisplayed()
    }

    @Test
    fun everyItemAndChoiceHasWordsInBothLanguages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val texts = SettingsSection.entries.map(::textsOf) + SwitchItem.entries.map(::textsOf) +
            ChoiceItem.entries.map(::textsOf) + PlaceItem.entries.map(::textsOf) +
            SliderItem.entries.map(::textsOf)
        val choices = ChoiceItem.entries.flatMap { it.choices }.map(::textsOf)
        val ids = texts.flatMap { listOfNotNull(it.title, it.help) } + choices.flatMap { listOf(it.label, it.meaning) }
        assertTrue(ids.all { context.getString(it).isNotBlank() })
    }
}

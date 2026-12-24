package com.vibeskoding.familiar.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.about.UsageUi
import com.vibeskoding.familiar.app.presentation.settings.ChoiceItem
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SectionUi
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.presentation.settings.SettingsSection
import com.vibeskoding.familiar.app.presentation.settings.SettingsUi
import com.vibeskoding.familiar.app.presentation.settings.SliderItem
import com.vibeskoding.familiar.app.presentation.settings.SwitchItem
import com.vibeskoding.familiar.app.presentation.update.InstallHold
import com.vibeskoding.familiar.app.presentation.update.LiveUpdates
import com.vibeskoding.familiar.app.presentation.update.ReleaseNotes
import com.vibeskoding.familiar.app.presentation.update.UpdateNotice
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.app.presentation.update.sampleOffer
import com.vibeskoding.familiar.app.testing.assertEveryLookHolds
import com.vibeskoding.familiar.app.ui.about.AboutScreen
import com.vibeskoding.familiar.app.ui.about.AboutTools
import com.vibeskoding.familiar.app.ui.settings.SettingsActions
import com.vibeskoding.familiar.app.ui.settings.SettingsMoves
import com.vibeskoding.familiar.app.ui.settings.SettingsRowView
import com.vibeskoding.familiar.app.ui.settings.SettingsScreen
import com.vibeskoding.familiar.app.ui.update.UpdateActions
import com.vibeskoding.familiar.app.ui.update.UpdateNoticeBar
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.text.LicenceText
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The settings, About and the screens of an update in Normal and in Compact, at every width and look (TE-128,
 * ui-standard section 10), in English and in Indonesian.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h700dp")
class SettingsLooksTest {
    @get:Rule
    val compose = createComposeRule()

    private val updateActions = UpdateActions({}, {}, {}, {}, {})
    private val actions = SettingsActions(
        moves = SettingsMoves({}, {}, {}, {}),
        switch = { _, _ -> },
        choose = { _, _ -> },
        slide = { _, _ -> },
        clear = {},
        updates = updateActions,
    )
    private val version = AppVersion("1.2.3", 45)
    private val desk = Computer(1, "The computer under the desk at home", SshAddress("desk.lan", 22, "user"))

    private val updateStates = listOf(
        LiveUpdates(UpdateState.Available(sampleOffer.copy(stale = true))),
        LiveUpdates(UpdateState.Downloading(sampleOffer, receivedBytes = 1_000_000)),
        LiveUpdates(UpdateState.Ready(sampleOffer), InstallHold.UnsentDraft, isWaiting = true),
        LiveUpdates(UpdateState.Failed(sampleOffer, UpdateFailure.NoSpace)),
        LiveUpdates(UpdateState.Idle, notes = ReleaseNotes("1.2.3", "A line of the notes")),
    )

    /** Every row the page can show, whatever section it belongs to. */
    private val everyRow: List<SettingsRow> =
        SwitchItem.entries.map { SettingsRow.Switch(it, on = true) } +
            ChoiceItem.entries.map { SettingsRow.Choice(it, it.choices.first().key) } +
            PlaceItem.entries.map { SettingsRow.Place(it) } +
            SliderItem.entries.map { SettingsRow.Slider(it, "1.8") } +
            SettingsRow.Clear(null, 0) +
            SettingsRow.Clear(desk, 1_536) +
            updateStates.map { SettingsRow.Updates(UpdatesUi(version, it), isCheckOn = true) } +
            SettingsRow.Updates(UpdatesUi(version, live = null), isCheckOn = false)

    private val sections = SettingsSection.entries.map { section ->
        SectionUi(section, listOf(SettingsRow.Choice(ChoiceItem.Theme, "dark")))
    }

    private val about = AboutUi(
        version = version,
        looksForUpdates = true,
        licences = listOf(LicenceText("NOTICE.md", listOf("# Notices"))),
    )

    private val tools = AboutTools(UsageUi(3, 12, 11, 1_000_000, 5, 6), exportFailed = true, {}, {})

    private fun hold(density: DisplayDensity, content: @Composable () -> Unit) =
        compose.assertEveryLookHolds { FamiliarTheme(density = density, content = content) }

    private fun categories(density: DisplayDensity) = hold(density) {
        SettingsScreen(SettingsUi(sections, canReport = true), actions)
    }

    private fun rows(density: DisplayDensity) = hold(density) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            everyRow.forEach { SettingsRowView(it, actions) {} }
        }
    }

    private fun aboutPage(density: DisplayDensity) = hold(density) {
        AboutScreen(about, back = {}, browse = { true }, tools = tools)
    }

    private fun notices(density: DisplayDensity) = hold(density) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            UpdateNoticeBar(UpdateNotice.KnownProblem(mayDismiss = true, next = null), updateActions, {})
            UpdateNoticeBar(UpdateNotice.Updated(ReleaseNotes("1.2.3", "Better")), updateActions, {})
        }
    }

    @Test
    fun theCategoriesHoldInNormal() = categories(DisplayDensity.Normal)

    @Test
    fun theCategoriesHoldInCompact() = categories(DisplayDensity.Compact)

    @Test
    fun everyRowHoldsInNormal() = rows(DisplayDensity.Normal)

    @Test
    fun everyRowHoldsInCompact() = rows(DisplayDensity.Compact)

    @Test
    fun aboutHoldsInNormal() = aboutPage(DisplayDensity.Normal)

    @Test
    fun aboutHoldsInCompact() = aboutPage(DisplayDensity.Compact)

    @Test
    fun theNoticesOfAnUpdateHoldInNormal() = notices(DisplayDensity.Normal)

    @Test
    fun theNoticesOfAnUpdateHoldInCompact() = notices(DisplayDensity.Compact)

    @Test
    @Config(qualifiers = "+in")
    fun theLongerWordsOfIndonesianHoldInNormal() = rows(DisplayDensity.Normal)

    @Test
    @Config(qualifiers = "+in")
    fun theLongerWordsOfIndonesianHoldInCompact() = rows(DisplayDensity.Compact)
}

package com.vibeskoding.familiar.app.presentation.settings

import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.LineHeightChoice
import com.vibeskoding.familiar.core.settings.LockGrace
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.ThemeChoice
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsModelTest {
    private val failed = Outcome.Failure(RepositoryError.Unavailable("test"))
    private val desk = Computer(1, "Desk", SshAddress("desk.lan", 22, "user"))
    private val updates = UpdatesUi(AppVersion("1.0", 1), live = null)
    private val store = InMemorySettings()
    private val cleared = mutableListOf<Long?>()
    private var clearResult: Outcome<Unit, RepositoryError> = Outcome.Success(Unit)

    /** 7 bytes for the computer and 3 that belong to a computer that is gone. */
    private val cache = object : CachedData {
        override suspend fun sizeBytes(computerId: Long?): Outcome<Long, RepositoryError> = when {
            null in cleared -> Outcome.Success(0)
            computerId == null -> Outcome.Success(if (1L in cleared) 3 else 10)
            computerId in cleared -> failed
            else -> Outcome.Success(7)
        }

        override suspend fun clear(computerId: Long?): Outcome<Unit, RepositoryError> {
            cleared += computerId
            return clearResult
        }
    }
    private val every: Set<Setting<*>> =
        (
            SwitchItem.entries.map { it.setting } + ChoiceItem.entries.map { it.setting } +
                SliderItem.entries.map { it.setting }
            ).toSet()

    private fun model(wired: Set<Setting<*>> = every, store: SettingsStore = this.store) =
        SettingsModel(store, FakeComputers(desk), flowOf(updates), cache, wired)

    private suspend fun SettingsModel.rows(section: SettingsSection) =
        ui.first().sections.firstOrNull { it.section == section }?.rows.orEmpty()

    @Test
    fun everySectionShowsInTheOrderOfThePlanWithItsDefaults() = runTest {
        val model = model()
        assertEquals(SettingsSection.entries, model.ui.first().sections.map { it.section })
        assertEquals(
            listOf(
                SettingsRow.Choice(ChoiceItem.Theme, "system"),
                SettingsRow.Choice(ChoiceItem.Density, "normal"),
                SettingsRow.Slider(SliderItem.ChatLine, ""),
            ),
            model.rows(SettingsSection.Appearance),
        )
        assertEquals(
            listOf(
                SettingsRow.Switch(SwitchItem.AppLock, on = true),
                SettingsRow.Switch(SwitchItem.ProtectScreens, on = false),
                SettingsRow.Switch(SwitchItem.ProblemReports, on = true),
                SettingsRow.Choice(ChoiceItem.LockDelay, "5"),
                SettingsRow.Place(PlaceItem.ApprovalHistory),
            ),
            model.rows(SettingsSection.Security),
        )
    }

    @Test
    fun aPreferenceThatNothingReadsDoesNotShowNorDoesAnEmptySection() = runTest {
        val sections = model(wired = setOf(Settings.enterSends)).ui.first().sections
        assertEquals(
            listOf(
                SettingsSection.Background,
                SettingsSection.Notifications,
                SettingsSection.Security,
                SettingsSection.Keyboard,
                SettingsSection.Updates,
                SettingsSection.Storage,
            ),
            sections.map { it.section },
        )
        val shown = sections.flatMap { it.rows }.filter { it is SettingsRow.Switch || it is SettingsRow.Choice }
        assertEquals(listOf<SettingsRow>(SettingsRow.Switch(SwitchItem.EnterSends, on = true)), shown)
        assertEquals(5, model(wired = emptySet()).ui.first().sections.size)
    }

    @Test
    fun aChangeShowsAtOnceAndIsStored() = runTest {
        val model = model()
        model.switch(SwitchItem.EnterSends, false)
        model.choose(ChoiceItem.Background, BackgroundConnection.Always)
        model.choose(ChoiceItem.Density, DensityChoice.Compact)
        model.slide(SliderItem.ChatLine, LineHeightChoice.Loose.key)
        assertEquals("1.8", store.observe(Settings.chatLineHeight).first())
        assertEquals(
            listOf(
                SettingsRow.Choice(ChoiceItem.Density, "compact"),
                SettingsRow.Slider(SliderItem.ChatLine, "1.8"),
            ),
            model.rows(SettingsSection.Appearance).takeLast(2),
        )
        assertEquals(listOf(SettingsRow.Switch(SwitchItem.EnterSends, false)), model.rows(SettingsSection.Keyboard))
        assertEquals(
            SettingsRow.Choice(ChoiceItem.Background, "always"),
            model.rows(SettingsSection.Background).first(),
        )
        assertEquals(false, store.observe(Settings.enterSends).first())
        assertEquals("always", store.observe(Settings.keepConnected).first())
    }

    @Test
    fun aRowThatDependsOnAnotherShowsOnlyWhileThatIsOn() = runTest {
        val model = model()
        assertEquals(4, model.rows(SettingsSection.Updates).size)
        model.switch(SwitchItem.CheckForUpdates, false)
        assertEquals(
            listOf(
                SettingsRow.Updates(updates, isCheckOn = false),
                SettingsRow.Switch(SwitchItem.CheckForUpdates, false),
            ),
            model.rows(SettingsSection.Updates),
        )
        model.switch(SwitchItem.AppLock, false)
        assertEquals(emptyList(), model.rows(SettingsSection.Security).filterIsInstance<SettingsRow.Choice>())
    }

    @Test
    fun aDamagedValueShowsTheChoiceTheAppReallyUses() = runTest {
        store.set(Settings.lockGrace, "4")
        store.set(Settings.theme, "")
        store.set(Settings.density, "tiny")
        val rows = model().ui.first().sections.flatMap { it.rows }.filterIsInstance<SettingsRow.Choice>()
        assertEquals(LockGrace.FiveMinutes.key, rows.first { it.item == ChoiceItem.LockDelay }.chosen)
        assertEquals(ThemeChoice.System.key, rows.first { it.item == ChoiceItem.Theme }.chosen)
        assertEquals(DensityChoice.Normal.key, rows.first { it.item == ChoiceItem.Density }.chosen)
    }

    @Test
    fun theCacheIsClearedForOneComputerOrForAll() = runTest {
        val model = model()
        assertEquals(
            listOf(SettingsRow.Clear(null, 10), SettingsRow.Clear(desk, 7)),
            model.rows(SettingsSection.Storage),
        )
        model.clear(desk)
        model.clear(null)
        assertEquals(listOf(1L, null), cleared)
    }

    @Test
    fun aClearShowsTheNewSizesOnAScreenThatIsOpen() = runTest {
        val model = model()
        val shown = mutableListOf<List<SettingsRow>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.ui.collect { ui -> shown += ui.sections.first { it.section == SettingsSection.Storage }.rows }
        }
        model.clear(desk)
        // A size that cannot be read is left out, never shown as 0.
        assertEquals(listOf(SettingsRow.Clear(null, 3), SettingsRow.Clear(desk, null)), shown.last())
        model.clear(null)
        assertEquals(listOf(SettingsRow.Clear(null, 0), SettingsRow.Clear(desk, 0)), shown.last())
    }

    @Test
    fun aChangeThatIsNotKeptIsSaidUntilTheNextOneWorks() = runTest {
        val refusing = object : SettingsStore by store {
            override suspend fun set(setting: SwitchSetting, value: Boolean) = failed
        }
        val model = model(store = refusing)
        model.switch(SwitchItem.AppLock, false)
        assertEquals(SettingsFailure.NotSaved, model.ui.first().failure)
        assertEquals(SettingsRow.Switch(SwitchItem.AppLock, true), model.rows(SettingsSection.Security).first())
        clearResult = failed
        model.clear(null)
        assertEquals(SettingsFailure.NotCleared, model.ui.first().failure)
        clearResult = Outcome.Success(Unit)
        model.clear(null)
        assertNull(model.ui.first().failure)
    }
}

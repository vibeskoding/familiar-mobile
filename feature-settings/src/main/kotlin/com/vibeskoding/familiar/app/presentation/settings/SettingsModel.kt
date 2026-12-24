package com.vibeskoding.familiar.app.presentation.settings

import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.LockGrace
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.settings.StoredChoice
import com.vibeskoding.familiar.core.settings.ThemeChoice
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The settings (US-078, US-082). Only the preferences in [wired] show: a switch that nothing reads would promise
 * something the app does not do. Every value comes from the store, so a change shows at once wherever it was made.
 */
class SettingsModel(
    private val store: SettingsStore,
    computers: ComputerRepository,
    updates: Flow<UpdatesUi>,
    private val cache: CachedData,
    wired: Set<Setting<*>>,
) {
    private val failure = MutableStateFlow<SettingsFailure?>(null)

    /** Counts the clears, so that the sizes are read again after each. */
    private val clears = MutableStateFlow(0)
    private val preferences: List<PreferenceItem> =
        listOf(SwitchItem.entries, ChoiceItem.entries, SliderItem.entries).flatten().filter { it.setting in wired }

    /** A problem can be reported while the record of problems is on (US-211.1). */
    val canReport: Flow<Boolean> = store.observe(Settings.problemReports)

    val ui: Flow<SettingsUi> =
        combine(values(), clearRows(computers), updates, failure, canReport) { rows, clear, update, failed, reports ->
            SettingsUi(sectionsOf(rows, clear, update), failed, reports)
        }

    suspend fun switch(item: SwitchItem, on: Boolean) = report(store.set(item.setting, on), SettingsFailure.NotSaved)

    suspend fun choose(item: ChoiceItem, choice: StoredChoice) =
        report(store.set(item.setting, choice.key), SettingsFailure.NotSaved)

    /** [value] is one that [item] offers, or the empty text to follow again. */
    suspend fun slide(item: SliderItem, value: String) =
        report(store.set(item.setting, value), SettingsFailure.NotSaved)

    /** Clears the cache of [computer], or of every computer when it is null; computers, keys and settings stay. */
    suspend fun clear(computer: Computer?) {
        report(cache.clear(computer?.id), SettingsFailure.NotCleared)
        clears.update { it + 1 }
    }

    /** All computers first, then each one, with what a clear would free. */
    private fun clearRows(computers: ComputerRepository): Flow<List<SettingsRow.Clear>> =
        combine(computers.computers(), clears) { known, _ ->
            (listOf(null) + known.getOrNull().orEmpty())
                .map { SettingsRow.Clear(it, cache.sizeBytes(it?.id).getOrNull()) }
        }

    private fun report(result: Outcome<Unit, RepositoryError>, whenFailed: SettingsFailure) {
        failure.value = when (result) {
            is Outcome.Success -> null
            is Outcome.Failure -> whenFailed
        }
    }

    private fun values(): Flow<List<Pair<PreferenceItem, SettingsRow>>> {
        if (preferences.isEmpty()) return MutableStateFlow(emptyList())
        return combine(preferences.map { valueOf(it) }) { values -> values.toList() }
    }

    private fun valueOf(item: PreferenceItem): Flow<Pair<PreferenceItem, SettingsRow>> = when (item) {
        is SwitchItem -> store.observe(item.setting).map { item to SettingsRow.Switch(item, it) }
        is ChoiceItem -> store.observe(item.setting).map { item to SettingsRow.Choice(item, item.read(it).key) }
        is SliderItem -> store.observe(item.setting).map { item to SettingsRow.Slider(item, it) }
    }

    private fun sectionsOf(
        values: List<Pair<PreferenceItem, SettingsRow>>,
        clear: List<SettingsRow.Clear>,
        updates: UpdatesUi,
    ): List<SectionUi> {
        val off = values.map { it.second }.filterIsInstance<SettingsRow.Switch>().filterNot { it.on }.map { it.item }
        val shown = values.filter { (item, _) -> off.none { it == item.parent } }
        return SettingsSection.entries.map { section ->
            val rows = shown.filter { (item, _) -> item.section == section }.map { it.second }
            val own = when (section) {
                SettingsSection.Storage -> clear

                SettingsSection.Updates -> listOf(SettingsRow.Updates(updates, SwitchItem.CheckForUpdates !in off))

                SettingsSection.Appearance,
                SettingsSection.Chat,
                SettingsSection.Background,
                SettingsSection.Notifications,
                SettingsSection.Security,
                SettingsSection.Keyboard,
                -> emptyList()
            }
            SectionUi(section, own + rows + placesOf(section))
        }.filter { it.rows.isNotEmpty() }
    }

    private fun placesOf(section: SettingsSection) =
        PlaceItem.entries.filter { it.section == section }.map(SettingsRow::Place)
}

/** The choice that the app uses for the stored [text], which may be damaged. */
private fun ChoiceItem.read(text: String): StoredChoice = when (this) {
    ChoiceItem.Theme -> ThemeChoice.of(text)
    ChoiceItem.Density -> DensityChoice.of(text)
    ChoiceItem.Background -> BackgroundConnection.of(text)
    ChoiceItem.LockDelay -> LockGrace.of(text)
}

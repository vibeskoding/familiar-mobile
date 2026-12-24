package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Preferences as text in the reserved [NAMESPACE] of the phone state. */
internal class StoredSettings(private val state: PhoneState) : SettingsStore {
    override fun observe(setting: SwitchSetting): Flow<Boolean> =
        stored(setting).map { it?.toBooleanStrictOrNull() ?: setting.default }.distinctUntilChanged()

    override fun observe(setting: TextSetting): Flow<String> =
        stored(setting).map { it ?: setting.default }.distinctUntilChanged()

    override suspend fun set(setting: SwitchSetting, value: Boolean): Outcome<Unit, RepositoryError> =
        write(setting, value.toString())

    override suspend fun set(setting: TextSetting, value: String): Outcome<Unit, RepositoryError> =
        write(setting, value)

    override suspend fun reset(setting: Setting<*>): Outcome<Unit, RepositoryError> = write(setting, null)

    private fun stored(setting: Setting<*>): Flow<String?> = state.entries(NAMESPACE).map { read ->
        when (read) {
            is Outcome.Success -> read.value[setting.key]
            is Outcome.Failure -> null
        }
    }

    private suspend fun write(setting: Setting<*>, value: String?) = state.write(NAMESPACE, mapOf(setting.key to value))

    companion object {
        /** No feature uses this namespace for its own documents. */
        const val NAMESPACE: String = "preferences"
    }
}

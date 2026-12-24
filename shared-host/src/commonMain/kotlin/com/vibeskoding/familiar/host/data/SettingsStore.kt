package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/** The person's preferences. A value that cannot be read back falls back to the default of its [Setting]. */
public interface SettingsStore {
    /** The value of [setting]; emits now and after every change. */
    public fun observe(setting: SwitchSetting): Flow<Boolean>

    /** The value of [setting]; emits now and after every change. */
    public fun observe(setting: TextSetting): Flow<String>

    /** Stores [value]. */
    public suspend fun set(setting: SwitchSetting, value: Boolean): Outcome<Unit, RepositoryError>

    /** Stores [value]. */
    public suspend fun set(setting: TextSetting, value: String): Outcome<Unit, RepositoryError>

    /** Goes back to the default. */
    public suspend fun reset(setting: Setting<*>): Outcome<Unit, RepositoryError>
}

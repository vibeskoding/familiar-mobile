package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Phone state that lives as long as the object. */
public class InMemoryPhoneState : PhoneState {
    private val all = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())

    override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> =
        all.map { Outcome.Success(it[namespace].orEmpty()) }

    override suspend fun write(namespace: String, changes: Map<String, String?>): Outcome<Unit, RepositoryError> {
        all.update { state ->
            val kept = state[namespace].orEmpty() - changes.keys
            val set = changes.entries.mapNotNull { (key, value) -> value?.let { key to it } }
            state + (namespace to kept + set)
        }
        return Outcome.Success(Unit)
    }
}

/** Preferences that live as long as the object. */
public class InMemorySettings : SettingsStore {
    private val switches = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val texts = MutableStateFlow<Map<String, String>>(emptyMap())

    override fun observe(setting: SwitchSetting): Flow<Boolean> = switches.map { it[setting.key] ?: setting.default }

    override fun observe(setting: TextSetting): Flow<String> = texts.map { it[setting.key] ?: setting.default }

    override suspend fun set(setting: SwitchSetting, value: Boolean): Outcome<Unit, RepositoryError> {
        switches.update { it + (setting.key to value) }
        return Outcome.Success(Unit)
    }

    override suspend fun set(setting: TextSetting, value: String): Outcome<Unit, RepositoryError> {
        texts.update { it + (setting.key to value) }
        return Outcome.Success(Unit)
    }

    override suspend fun reset(setting: Setting<*>): Outcome<Unit, RepositoryError> {
        switches.update { it - setting.key }
        texts.update { it - setting.key }
        return Outcome.Success(Unit)
    }
}

/** Refuses every check, so a stand-in can never confirm a person; a test passes its own [answer]. */
public class FakePersonCheck(
    private val answer: Outcome<Unit, PersonCheckError> = Outcome.Failure(PersonCheckError.NotSetUp),
) : PersonCheck {
    override suspend fun confirm(reason: String): Outcome<Unit, PersonCheckError> = answer
}

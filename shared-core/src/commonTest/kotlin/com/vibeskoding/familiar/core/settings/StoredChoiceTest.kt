package com.vibeskoding.familiar.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class StoredChoiceTest {
    private class Kind(val choices: List<StoredChoice>, val setting: TextSetting, val of: (String) -> StoredChoice)

    private val kinds = listOf(
        Kind(BackgroundConnection.entries, Settings.keepConnected, BackgroundConnection::of),
        Kind(ThemeChoice.entries, Settings.theme, ThemeChoice::of),
        Kind(DensityChoice.entries, Settings.density, DensityChoice::of),
        Kind(LockGrace.entries, Settings.lockGrace, LockGrace::of),
        Kind(LineHeightChoice.entries, Settings.chatLineHeight, LineHeightChoice::of),
    )

    @Test
    fun everyChoiceIsReadBackFromItsStoredValue() = kinds.forEach { kind ->
        kind.choices.forEach { assertEquals(it, kind.of(it.key)) }
        assertEquals(kind.choices.size, kind.choices.map { it.key }.toSet().size)
    }

    @Test
    fun anUnknownStoredValueIsTheDefault() = kinds.forEach { kind ->
        listOf("", "true", "false", "ALWAYS", "always ", "0", "dark\n").forEach {
            assertEquals(kind.of(kind.setting.default), kind.of(it), "\"$it\"")
        }
    }

    @Test
    fun aFreshInstallHasTheDefaultsOfThePlan() {
        assertEquals(BackgroundConnection.WhileWorking, BackgroundConnection.of(Settings.keepConnected.default))
        assertEquals(10.minutes, BackgroundConnection.LINGER)
        assertEquals(ThemeChoice.System, ThemeChoice.of(Settings.theme.default))
        assertEquals(DensityChoice.Normal, DensityChoice.of(Settings.density.default))
        assertEquals(5.minutes, LockGrace.of(Settings.lockGrace.default).time)
    }
}

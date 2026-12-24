package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.ChosenTextSize
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.fake.InMemorySettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ChosenTextSizeTest {
    private val settings = InMemorySettings()

    private fun TestScope.chosen() = ChosenTextSize(settings, backgroundScope)

    @Test
    fun aFreshInstallStartsWithTheDefaultAndChangesNothingBeforeItIsRead() = runTest {
        val chosen = chosen()
        chosen.change(TerminalTextSize::larger)
        assertNull(chosen.size.value)
        runCurrent()
        assertEquals(TerminalTextSize.Default, chosen.size.value)
    }

    @Test
    fun aSizeCountsAtOnceAndIsThereAfterARestart() = runTest {
        val chosen = chosen()
        runCurrent()
        repeat(2) { chosen.change(TerminalTextSize::larger) }
        val picked = TerminalTextSize.Default.larger().larger()
        assertEquals(picked, chosen.size.value)
        runCurrent()
        val next = chosen()
        runCurrent()
        assertEquals(picked, next.size.value)
    }

    @Test
    fun aStoredSizeThatIsNotOfferedIsTheDefault() = runTest {
        listOf("", "13", "15.0", "NaN", "large").forEach { stored ->
            settings.set(TextSetting("terminal.text_size", ""), stored)
            val chosen = chosen()
            runCurrent()
            assertEquals(TerminalTextSize.Default, chosen.size.value, stored)
        }
    }
}

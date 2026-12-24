package com.vibeskoding.familiar.app.presentation.terminal

import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val TEXT_SIZE = TextSetting("terminal.text_size", default = TerminalTextSize.Default.key)

/** One text size for every terminal, kept in [settings]. A size counts at once and is written in [scope]. */
class ChosenTextSize(private val settings: SettingsStore, scope: CoroutineScope) {
    private val chosen = MutableStateFlow<TerminalTextSize?>(null)

    /** Null until the kept size is read: a terminal that opens before that would open at a wrong size. */
    val size: StateFlow<TerminalTextSize?> = chosen.asStateFlow()

    init {
        scope.launch {
            val kept = TerminalTextSize.of(settings.observe(TEXT_SIZE).first())
            chosen.value = kept
            chosen.filterNotNull().dropWhile { it == kept }.collect { settings.set(TEXT_SIZE, it.key) }
        }
    }

    /** The person picked a step; without a size to step from there is none to pick. */
    fun change(step: (TerminalTextSize) -> TerminalTextSize) {
        chosen.value = chosen.value?.let(step)
    }
}

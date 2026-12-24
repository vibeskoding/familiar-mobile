package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation

/**
 * The settings screen shows a shared preference exactly when some code reads it: a switch without a reader promises
 * something the app does not do, and a reader without a switch takes the choice away from the person (US-078).
 */
internal object SettingsRules {
    private const val SETTINGS_MODULE = "feature-settings"
    private const val WIRED_FILE = "WiredSettings.kt"
    private const val DECLARATION_IMPORT = "import com.vibeskoding.familiar.core.settings.Settings\n"
    private val preference = Regex("""\bSettings\.([a-z]\w*)""")

    fun shownExactlyWhenRead(scope: KoScope): List<Violation> {
        val files = scope.files.filter { DECLARATION_IMPORT in it.text }
        val (settings, others) = files.partition { ProjectSources.moduleOf(it.path) == SETTINGS_MODULE }
        val shown = settings.filter { it.path.endsWith("/$WIRED_FILE") }.flatMap { named(it.text) }.toSet()
        val read = others.flatMap { file -> named(file.text).map { it to ProjectSources.relative(file.path) } }.toMap()
        val unread = (shown - read.keys).map {
            Violation("settings", WIRED_FILE, "Settings.$it is shown but nothing reads it")
        }
        val hidden = (read - shown).map { (name, where) ->
            Violation("settings", where, "Settings.$name is read here but $WIRED_FILE does not show it")
        }
        return unread + hidden
    }

    /** The preferences a file uses; comments do not count. */
    private fun named(text: String): List<String> = text.lines()
        .filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("/") }
        .flatMap { line -> preference.findAll(line).map { it.groupValues[1] } }
}

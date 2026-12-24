package com.vibeskoding.familiar.core.design

/** Every colour of a palette with its path, so tests can walk the whole table without reflection. */
internal fun Palette.namedColours(): Map<String, Argb> = buildMap {
    with(surface) {
        put("surface.background", background)
        put("surface.surface", surface)
        put(
            "surface.surfaceVariant",
            surfaceVariant,
        )
        put("surface.sidebar", sidebar)
        put("surface.foreground", foreground)
        put(
            "surface.foregroundMuted",
            foregroundMuted,
        )
        put("surface.border", border)
        put("surface.scrim", scrim)
    }
    with(accent) {
        put("accent.accent", accent)
        put("accent.onAccent", onAccent)
        put("accent.focus", focus)
        put("accent.danger", danger)
        put("accent.warning", warning)
        put("accent.success", success)
    }
    with(state) {
        put("state.idle", idle)
        put("state.working", working)
        put("state.workingText", workingText)
        put("state.waiting", waiting)
        put("state.waitingText", waitingText)
        put("state.done", done)
        put("state.stopped", stopped)
        put("state.archived", archived)
        put("state.brand", brand)
    }
    with(code) {
        put("code.background", background)
        put("code.border", border)
        put("code.keyword", keyword)
        put("code.control", control)
        put("code.string", string)
        put("code.number", number)
        put("code.comment", comment)
        put(
            "code.function",
            function,
        )
        put("code.type", type)
        put("code.variable", variable)
        put("code.tag", tag)
        put("code.attribute", attribute)
        put("code.punctuation", punctuation)
        put("code.diffAdd", diffAdd)
        put("code.diffRemove", diffRemove)
        put("code.diffAddWord", diffAddWord)
        put("code.diffRemoveWord", diffRemoveWord)
    }
    putAll(terminal.namedColours())
}

private fun TerminalColours.namedColours(): Map<String, Argb> =
    mapOf("terminal.background" to background, "terminal.foreground" to foreground, "terminal.cursor" to cursor) +
        ansi.mapIndexed { index, colour -> "terminal.ansi$index" to colour }

internal val themesUnderTest: Map<String, Palette> = mapOf("light" to Themes.light, "dark" to Themes.dark)

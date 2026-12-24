package com.vibeskoding.familiar.core.design

/** Neutral surfaces and text. */
public data class SurfaceColours(
    val background: Argb,
    val surface: Argb,
    val surfaceVariant: Argb,
    val sidebar: Argb,
    val foreground: Argb,
    val foregroundMuted: Argb,
    val border: Argb,
    val scrim: Argb,
)

/** Accent, focus and feedback colours. */
public data class AccentColours(
    val accent: Argb,
    val onAccent: Argb,
    val focus: Argb,
    val danger: Argb,
    val warning: Argb,
    val success: Argb,
)

/** Session state colours. [brand] is the moon-amber of the mark and is not a state indicator. */
public data class StateColours(
    val idle: Argb,
    val working: Argb,
    val workingText: Argb,
    val waiting: Argb,
    val waitingText: Argb,
    val done: Argb,
    val stopped: Argb,
    val archived: Argb,
    val brand: Argb,
) {
    /** Open in an editor panel with nothing pending. */
    val panel: Argb get() = idle
    val saved: Argb get() = idle
    val interrupted: Argb get() = idle

    /** Superseded by a newer conversation. */
    val rewound: Argb get() = archived
}

/** Syntax and diff colours: VS Code Light+ in the light theme and Dark+ in the dark theme. */
public data class CodeColours(
    val background: Argb,
    /** Outline of a code block: in the light theme the code background equals the page background. */
    val border: Argb,
    val keyword: Argb,
    val control: Argb,
    val string: Argb,
    val number: Argb,
    val comment: Argb,
    val function: Argb,
    val type: Argb,
    val variable: Argb,
    val tag: Argb,
    val attribute: Argb,
    val punctuation: Argb,
    val diffAdd: Argb,
    val diffRemove: Argb,
    val diffAddWord: Argb,
    val diffRemoveWord: Argb,
) {
    /** The syntax colours that are drawn as text on [background]. */
    public val syntax: List<Argb>
        get() = listOf(keyword, control, string, number, comment, function, type, variable, tag, attribute, punctuation)
}

/** One complete theme. */
public data class Palette(
    val surface: SurfaceColours,
    val accent: AccentColours,
    val state: StateColours,
    val code: CodeColours,
    val terminal: TerminalColours,
)

/**
 * The colours of a terminal. [ansi] holds the 16 colours a program picks by number: black, red, green, yellow, blue,
 * magenta, cyan and white, then the bright eight in the same order.
 */
public data class TerminalColours(val background: Argb, val foreground: Argb, val cursor: Argb, val ansi: List<Argb>)

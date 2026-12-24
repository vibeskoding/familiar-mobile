package com.vibeskoding.familiar.core.compose

/**
 * Where the answer to a bare slash command is (US-226). Typed by name alone these open a screen that only the terminal
 * shows, and every later message then waits for someone at the computer, so the message box never sends them.
 */
public enum class CommandTarget {
    Sessions,
    Model,
    Effort,
    Context,

    /** The phone has no view for it yet. */
    NotOnPhone,

    /** It is about the account, which only the program on the computer handles. */
    Account,

    /** It sets something up on the computer. */
    Install,

    /** It changes how the terminal looks or takes input. */
    Display,

    /** It opens a screen of its own in the terminal. */
    TerminalScreen,
}

/** A slash command typed without anything after it; [name] is as typed, without the slash. */
public data class BareCommand(val name: String, val target: CommandTarget)

/**
 * The table of familiar-vscode (`command-routes`, read on CLI 2.1.348 and in the public list of commands, 2026-12-23).
 * A command that is not here, such as `/compact` or `/clear`, is typed as it is and the program answers.
 */
private val targets: Map<String, CommandTarget> = buildMap {
    fun route(target: CommandTarget, names: String) = names.split(' ').forEach { put(it, target) }
    route(CommandTarget.Sessions, "resume continue")
    route(CommandTarget.Model, "model")
    route(CommandTarget.Effort, "effort")
    route(CommandTarget.Context, "context autocompact")
    route(
        CommandTarget.NotOnPhone,
        "rewind checkpoint undo fast agents tasks bashes focus diff export add-dir usage cost stats status help " +
            "permissions allowed-tools memory mcp hooks config settings copy",
    )
    route(CommandTarget.Account, "login logout upgrade passes usage-credits privacy-settings rate-limit-options")
    route(
        CommandTarget.Install,
        "ide install-github-app install-slack-app terminal-setup chrome desktop app mobile ios android web-setup " +
            "setup-bedrock setup-vertex",
    )
    route(CommandTarget.Display, "theme color tui scroll-speed vim voice keybindings")
    route(
        CommandTarget.TerminalScreen,
        "plugin plugins skills sandbox goal workflows artifacts access changelog release-notes powerup remote-env " +
            "teleport tp import feedback bug radio tags project buddy",
    )
}

private val commandName = Regex("""/([\w-]+)""")

/**
 * The command [text] is when it is nothing but a command of the table, or null. Characters nobody can see hide nothing,
 * and capitals do not either: the program may ignore both. O(length).
 */
public fun bareCommandOf(text: String): BareCommand? {
    val name = commandName.matchEntire(seenPart(text))?.groupValues?.get(1) ?: return null
    return targets[name.lowercase()]?.let { BareCommand(name, it) }
}

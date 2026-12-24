package com.vibeskoding.familiar.core.settings

/** Every preference more than one feature reads. A preference of one feature only lives in that feature. */
public object Settings {
    /**
     * When a message fails because the conversation is too long and the computer has not started to compact, the app
     * sends `/compact` once by itself and holds the failed message again (owner decision 2026-12-24: on).
     */
    public val autoCompact: SwitchSetting = SwitchSetting("composer.auto_compact", default = true)

    /** Show a reply line by line while it is written; off shows it when it is complete (US-222: on). */
    public val showLiveReply: SwitchSetting = SwitchSetting("chat.show_live_reply", default = true)

    /** Unlock the app with the fingerprint, face or screen lock (DEC-24: on). */
    public val appLock: SwitchSetting = SwitchSetting("security.app_lock", default = true)

    /** How long the app stays unlocked in the background; read it with [LockGrace.of]. */
    public val lockGrace: TextSetting = TextSetting("security.lock_grace", default = LockGrace.FiveMinutes.key)

    /** Block screenshots of the chat, the terminal and previews (DEC-05: off). Approval cards always block them. */
    public val blockScreenshots: SwitchSetting = SwitchSetting("security.block_screenshots", default = false)

    /** What happens to the connections in the background; read it with [BackgroundConnection.of]. */
    public val keepConnected: TextSetting =
        TextSetting("connection.keep_connected", default = BackgroundConnection.WhileWorking.key)

    /** Show the command, the path and the project in a notification while the phone is locked (US-054.2: off). */
    public val lockScreenDetails: SwitchSetting = SwitchSetting("notifications.lock_screen_details", default = false)

    /** Record problems as codes, for a report the person may send (DEC-180: on). Off deletes the record. */
    public val problemReports: SwitchSetting = SwitchSetting("security.problem_reports", default = true)

    /** The Enter key of a hardware keyboard sends; off makes it write a new line. */
    public val enterSends: SwitchSetting = SwitchSetting("composer.enter_sends", default = true)

    /** The theme; read it with [ThemeChoice.of]. */
    public val theme: TextSetting = TextSetting("appearance.theme", default = ThemeChoice.System.key)

    /** The room between and inside rows; read it with [DensityChoice.of]. */
    public val density: TextSetting = TextSetting("appearance.density", default = DensityChoice.Normal.key)

    /** The line height of the chat; read it with [ChatLineHeight.of]. Empty follows the density. */
    public val chatLineHeight: TextSetting = TextSetting("appearance.chat_line_height", default = "")

    /** Code theme id (TE-181); empty means the default pair of the app theme. */
    public val codeTheme: TextSetting = TextSetting("appearance.code_theme", default = "")
}

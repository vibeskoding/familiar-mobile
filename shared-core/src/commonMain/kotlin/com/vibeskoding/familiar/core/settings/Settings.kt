package com.vibeskoding.familiar.core.settings

/** Every preference more than one feature reads. A preference of one feature only lives in that feature. */
public object Settings {
    /**
     * When a message fails because the conversation is too long and the computer has not started to compact, the app
     * sends `/compact` once by itself and holds the failed message again (owner decision 2026-12-24: on).
     */
    public val autoCompact: SwitchSetting = SwitchSetting("composer.auto_compact", default = true)

    /** Unlock the app with the fingerprint, face or screen lock (DEC-24: on). */
    public val appLock: SwitchSetting = SwitchSetting("security.app_lock", default = true)

    /** Block screenshots of the chat, the terminal and previews (DEC-05: off). Approval cards always block them. */
    public val blockScreenshots: SwitchSetting = SwitchSetting("security.block_screenshots", default = false)

    /** Keep the connection of watched sessions while the app is in the background. */
    public val keepConnected: SwitchSetting = SwitchSetting("connection.keep_connected", default = false)

    /** The Enter key of a hardware keyboard sends; off makes it write a new line. */
    public val enterSends: SwitchSetting = SwitchSetting("composer.enter_sends", default = true)

    /** Theme choice: `system`, `light` or `dark`. */
    public val theme: TextSetting = TextSetting("appearance.theme", default = "system")

    /** Code theme id (TE-181); empty means the default pair of the app theme. */
    public val codeTheme: TextSetting = TextSetting("appearance.code_theme", default = "")
}

package com.vibeskoding.familiar.app.ui.settings

import androidx.annotation.StringRes
import com.vibeskoding.familiar.app.presentation.settings.ChoiceItem
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SettingsSection
import com.vibeskoding.familiar.app.presentation.settings.SwitchItem
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.LineHeightChoice
import com.vibeskoding.familiar.core.settings.LockGrace
import com.vibeskoding.familiar.core.settings.StoredChoice
import com.vibeskoding.familiar.core.settings.ThemeChoice
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction

/** The words and the icon of one row. */
internal class ItemTexts(@param:StringRes val title: Int, @param:StringRes val help: Int?, val icon: FamiliarIcon)

/** One choice: its short [label], and what it means, shown under the row while it is chosen. */
internal class ChoiceTexts(@param:StringRes val label: Int, @param:StringRes val meaning: Int)

private fun texts(title: Int, help: Int?, icon: UiAction) = ItemTexts(title, help, ActionIcons.of(icon))

internal fun textsOf(section: SettingsSection): ItemTexts = when (section) {
    SettingsSection.Appearance ->
        texts(R.string.settings_appearance, R.string.settings_appearance_about, UiAction.Theme)

    SettingsSection.Chat -> texts(R.string.settings_chat, R.string.settings_chat_about, UiAction.Sessions)

    SettingsSection.Background ->
        texts(R.string.settings_background, R.string.settings_background_about, UiAction.BackgroundConnection)

    SettingsSection.Notifications ->
        texts(R.string.settings_notifications, R.string.settings_notifications_about, UiAction.Notifications)

    SettingsSection.Security -> texts(R.string.settings_security, R.string.settings_security_about, UiAction.Security)

    SettingsSection.Keyboard -> texts(R.string.settings_keyboard, R.string.settings_keyboard_about, UiAction.Keyboard)

    SettingsSection.Updates -> texts(R.string.settings_updates, R.string.settings_updates_about, UiAction.Updates)

    SettingsSection.Storage -> texts(R.string.settings_storage, R.string.settings_storage_about, UiAction.Storage)
}

internal fun textsOf(item: SwitchItem): ItemTexts = when (item) {
    SwitchItem.AutoCompact ->
        texts(R.string.settings_auto_compact, R.string.settings_auto_compact_help, UiAction.Command)

    SwitchItem.LockScreenDetails ->
        texts(R.string.settings_lock_screen, R.string.settings_lock_screen_help, UiAction.LockNow)

    SwitchItem.AppLock -> texts(R.string.settings_app_lock, R.string.settings_app_lock_help, UiAction.LockNow)

    SwitchItem.ProtectScreens -> texts(R.string.settings_protect, R.string.settings_protect_help, UiAction.Security)

    SwitchItem.ProblemReports ->
        texts(R.string.settings_problems, R.string.settings_problems_help, UiAction.Diagnostics)

    SwitchItem.EnterSends -> texts(R.string.settings_enter, R.string.settings_enter_help, UiAction.Keyboard)

    SwitchItem.CheckForUpdates -> texts(R.string.settings_check, R.string.settings_check_help, UiAction.Updates)

    SwitchItem.AnyNetwork ->
        ItemTexts(R.string.settings_any_network, R.string.settings_any_network_help, FamiliarIcon.Wifi)

    SwitchItem.PreReleases ->
        texts(R.string.settings_pre_releases, R.string.settings_pre_releases_help, UiAction.AutoMode)
}

internal fun textsOf(item: ChoiceItem): ItemTexts = when (item) {
    ChoiceItem.Theme -> texts(R.string.settings_theme, null, UiAction.Theme)
    ChoiceItem.Density -> texts(R.string.settings_density, null, UiAction.GroupBy)
    ChoiceItem.ChatLine -> texts(R.string.settings_chat_line, null, UiAction.Sort)
    ChoiceItem.Background -> texts(R.string.settings_background_keep, null, UiAction.BackgroundConnection)
    ChoiceItem.LockDelay -> texts(R.string.settings_lock_delay, null, UiAction.LockNow)
}

internal fun textsOf(item: PlaceItem): ItemTexts = when (item) {
    PlaceItem.ConnectionHealth -> texts(R.string.settings_health, R.string.settings_health_help, UiAction.Diagnostics)
    PlaceItem.AlertTypes -> texts(R.string.settings_alerts, R.string.settings_alerts_help, UiAction.Notifications)
    PlaceItem.ApprovalHistory -> texts(R.string.settings_history, null, UiAction.ApprovalHistory)
}

/** The words of a choice; every kind of choice that a [ChoiceItem] offers is listed here (`SettingsTextsTest`). */
internal fun textsOf(choice: StoredChoice): ChoiceTexts = when (choice) {
    is ThemeChoice -> themeTexts(choice)
    is DensityChoice -> densityTexts(choice)
    is LineHeightChoice -> lineTexts(choice)
    is BackgroundConnection -> backgroundTexts(choice)
    is LockGrace -> graceTexts(choice)
    else -> error("no words for ${choice.key}")
}

private fun themeTexts(choice: ThemeChoice) = when (choice) {
    ThemeChoice.System -> ChoiceTexts(R.string.settings_theme_system, R.string.settings_theme_system_help)
    ThemeChoice.Light -> ChoiceTexts(R.string.settings_theme_light, R.string.settings_font_size)
    ThemeChoice.Dark -> ChoiceTexts(R.string.settings_theme_dark, R.string.settings_font_size)
}

private fun densityTexts(choice: DensityChoice) = when (choice) {
    DensityChoice.Normal -> ChoiceTexts(R.string.settings_density_normal, R.string.settings_density_normal_help)
    DensityChoice.Compact -> ChoiceTexts(R.string.settings_density_compact, R.string.settings_density_compact_help)
}

private fun lineTexts(choice: LineHeightChoice): ChoiceTexts {
    val label = when (choice) {
        LineHeightChoice.Tight -> R.string.settings_chat_line_12
        LineHeightChoice.Snug -> R.string.settings_chat_line_13
        LineHeightChoice.Close -> R.string.settings_chat_line_14
        LineHeightChoice.Standard -> R.string.settings_chat_line_15
        LineHeightChoice.Relaxed -> R.string.settings_chat_line_16
        LineHeightChoice.Open -> R.string.settings_chat_line_17
        LineHeightChoice.Loose -> R.string.settings_chat_line_18
    }
    return ChoiceTexts(label, R.string.settings_chat_line_help)
}

private fun backgroundTexts(choice: BackgroundConnection) = when (choice) {
    BackgroundConnection.WhileWorking -> ChoiceTexts(R.string.settings_keep_work, R.string.settings_keep_work_help)
    BackgroundConnection.Always -> ChoiceTexts(R.string.settings_keep_always, R.string.settings_keep_always_help)
    BackgroundConnection.OnlyWhileOpen -> ChoiceTexts(R.string.settings_keep_open, R.string.settings_keep_open_help)
}

private fun graceTexts(choice: LockGrace) = when (choice) {
    LockGrace.OneMinute -> ChoiceTexts(R.string.settings_grace_1, R.string.settings_grace_help)
    LockGrace.FiveMinutes -> ChoiceTexts(R.string.settings_grace_5, R.string.settings_grace_help)
    LockGrace.FifteenMinutes -> ChoiceTexts(R.string.settings_grace_15, R.string.settings_grace_help)
}

package com.vibeskoding.familiar.app.presentation.settings

import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.LockGrace
import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.settings.StoredChoice
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.core.settings.ThemeChoice
import com.vibeskoding.familiar.core.update.UpdateSettings

/** The categories of the settings, in the order of US-078.1. */
enum class SettingsSection { Appearance, Chat, Background, Notifications, Security, Keyboard, Updates, Storage }

/** What a row of the settings is, in the order it shows within its [section]. */
sealed interface SettingsItem {
    val section: SettingsSection
}

/** A row that changes [setting]. It shows only while [parent], when it has one, is on. */
sealed interface PreferenceItem : SettingsItem {
    val setting: Setting<*>
    val parent: SwitchItem?
}

/** An on/off row. */
enum class SwitchItem(
    override val section: SettingsSection,
    override val setting: SwitchSetting,
    override val parent: SwitchItem? = null,
) : PreferenceItem {
    LiveReply(SettingsSection.Chat, Settings.showLiveReply),
    AutoCompact(SettingsSection.Chat, Settings.autoCompact),
    LockScreenDetails(SettingsSection.Notifications, Settings.lockScreenDetails),
    AppLock(SettingsSection.Security, Settings.appLock),
    ProtectScreens(SettingsSection.Security, Settings.blockScreenshots),
    ProblemReports(SettingsSection.Security, Settings.problemReports),
    EnterSends(SettingsSection.Keyboard, Settings.enterSends),
    CheckForUpdates(SettingsSection.Updates, UpdateSettings.checkForUpdates),
    AnyNetwork(SettingsSection.Updates, UpdateSettings.useAnyNetwork, CheckForUpdates),
    PreReleases(SettingsSection.Updates, UpdateSettings.receivePreReleases, CheckForUpdates),
}

/** A row with a few [choices], one of them chosen. */
enum class ChoiceItem(
    override val section: SettingsSection,
    override val setting: TextSetting,
    val choices: List<StoredChoice>,
    override val parent: SwitchItem? = null,
) : PreferenceItem {
    Theme(SettingsSection.Appearance, Settings.theme, ThemeChoice.entries),
    Density(SettingsSection.Appearance, Settings.density, DensityChoice.entries),
    Background(SettingsSection.Background, Settings.keepConnected, BackgroundConnection.entries),
    LockDelay(SettingsSection.Security, Settings.lockGrace, LockGrace.entries, SwitchItem.AppLock),
}

/** A row with a slider, for a setting that follows something else until the person moves it. */
enum class SliderItem(
    override val section: SettingsSection,
    override val setting: TextSetting,
    override val parent: SwitchItem? = null,
) : PreferenceItem {
    ChatLine(SettingsSection.Appearance, Settings.chatLineHeight),
}

/** A row that opens another place. */
enum class PlaceItem(override val section: SettingsSection) : SettingsItem {
    ConnectionHealth(SettingsSection.Background),
    AlertTypes(SettingsSection.Notifications),
    ApprovalHistory(SettingsSection.Security),
}

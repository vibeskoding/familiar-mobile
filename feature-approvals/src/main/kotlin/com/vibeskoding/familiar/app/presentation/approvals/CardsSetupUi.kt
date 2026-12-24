package com.vibeskoding.familiar.app.presentation.approvals

import androidx.compose.runtime.Immutable

/** A phone that may answer. [name] is untrusted; without [known] the line is not one that any Familiar wrote. */
@Immutable
data class PhoneUi(val name: String, val fingerprint: String, val known: Boolean)

/** Where the approval cards of a computer stand, for its page and for the line above a message box. */
@Immutable
sealed interface CardsUi {
    data object NotChecked : CardsUi

    /** Nothing of this phone is installed; [declined] when the person chose so. */
    data class Off(val declined: Boolean) : CardsUi

    data object On : CardsUi

    /** The cards work, and this app has newer files. */
    data object Outdated : CardsUi

    data object AppTooOld : CardsUi

    /** The command on the computer is too old; [installed] when files of this phone are there. */
    data class CliTooOld(val installed: Boolean) : CardsUi

    /** A file of ours is not what this phone installed. */
    data object Changed : CardsUi

    data class NewPhones(val phones: List<PhoneUi>) : CardsUi
}

/** What a file or folder of the install is for, in the words of the consent. */
enum class FileUse { Hook, CurrentVersion, Phones, ComputerId, Requests, Events }

@Immutable
data class FileUi(val path: String, val use: FileUse)

enum class LineChange { Added, Removed, Same }

/** One line of ours in the settings file. */
@Immutable
data class SettingsLine(val text: String, val change: LineChange)

/** Exactly what the person agrees to (US-013.1). */
@Immutable
data class ConsentUi(
    val settingsPath: String,
    val lines: List<SettingsLine>,
    val files: List<FileUi>,
    val backupFolder: String,
    val otherPhones: List<PhoneUi>,
    val waitMinutes: Int,
)

/** The copy of the settings file that a removal could put back, by its facts only. */
@Immutable
data class BackupUi(
    val name: String,
    val savedAtMillis: Long,
    val settingsPath: String,
    val settingsChangedAtMillis: Long,
)

/** Why a step did not work. Nothing on the computer was changed, except where the words say so. */
@Immutable
sealed interface SetupProblem {
    data object SettingsUnreadable : SetupProblem

    data object HooksDisabled : SetupProblem

    data object SettingsChanged : SetupProblem

    data class TwoFolders(val connection: String, val terminal: String) : SetupProblem

    data class ToolMissing(val tool: String) : SetupProblem

    data class UnsafeFolder(val path: String) : SetupProblem

    /** The person was not confirmed; nothing was changed. */
    data object NotConfirmed : SetupProblem

    /** This phone could not make or read its own answer keys. */
    data object Key : SetupProblem

    data object NotReached : SetupProblem
}

/** What the page is doing or asking (pattern: state machine; [CardsSetupModel] is the only one that moves it). */
@Immutable
sealed interface SetupStep {
    /** True while the computer works on it: a second press changes nothing. */
    val isBusy: Boolean get() = false

    /** The state and what can be done about it. */
    data class Overview(val problem: SetupProblem? = null, val justInstalled: Boolean = false) : SetupStep

    data object Reading : SetupStep {
        override val isBusy: Boolean get() = true
    }

    /** Nothing is written before the person agrees to [consent]. */
    data class Asking(val consent: ConsentUi) : SetupStep

    data object Installing : SetupStep {
        override val isBusy: Boolean get() = true
    }

    /** Asks before this phone gives up its approval key for a new one. */
    data object AskingNewKey : SetupStep

    /** Asks before a removal; a [backup] is there when putting it back would give another file. */
    data class AskingRemoval(val backup: BackupUi?) : SetupStep

    data object Removing : SetupStep {
        override val isBusy: Boolean get() = true
    }
}

/** The page of one computer. */
@Immutable
data class CardsPageUi(val cards: CardsUi = CardsUi.NotChecked, val step: SetupStep = SetupStep.Overview())

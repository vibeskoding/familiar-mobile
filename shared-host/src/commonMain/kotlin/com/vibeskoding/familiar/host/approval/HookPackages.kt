package com.vibeskoding.familiar.host.approval

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.security.KeyError
import kotlinx.coroutines.flow.Flow

/** A phone that may answer requests on a computer: its [name] (untrusted) and the [fingerprint] of its key. */
public data class PairedPhone(val name: String, val fingerprint: String)

/** Whether approval cards of a computer can reach this phone (US-183). Only [Watching] lets a card be answered. */
public sealed interface CardsState {
    /** The computer was not read yet. */
    public data object NotChecked : CardsState

    /** Nothing is installed for this phone. [declined] says that the person chose so. */
    public data class Off(val declined: Boolean) : CardsState

    /** Installed, unchanged and current. */
    public data object Watching : CardsState

    /** This app has newer files; the installed ones still work. */
    public data object Outdated : CardsState

    /** The computer has files of a newer app version. */
    public data object AppTooOld : CardsState

    /** A file of ours on the computer is not what this phone installed: no card and no answer until a new install. */
    public data object Changed : CardsState

    /** Only [phones] were added, by another phone or by somebody else; no card until the person confirms them. */
    public data class NewPhones(val phones: List<PairedPhone>) : CardsState
}

/** Why the files could not be installed or removed. Nothing in it is content of a file. */
public sealed interface InstallError {
    /** The settings file is not JSON, has a name twice or has another structure. Nothing was changed. */
    public data object SettingsUnreadable : InstallError

    /** The person or an administrator turned all hooks off, so cards cannot work. Nothing was changed. */
    public data object HooksDisabled : InstallError

    /** The settings file changed in the meantime. Nothing was changed. */
    public data object SettingsChanged : InstallError

    /** A terminal and the connection of this phone use two different configuration folders. */
    public data class TwoConfigFolders(val connection: String, val terminal: String) : InstallError

    /** The computer lacks [tool], or its version is too old. */
    public data class ToolMissing(val tool: String) : InstallError

    /** A folder is a link, belongs to somebody else or can be opened by others. */
    public data class UnsafeFolder(val path: String) : InstallError

    public data class Key(val cause: KeyError) : InstallError

    public data class Host(val cause: HostError) : InstallError
}

/**
 * Exactly what an install will do, for the consent (US-013.1). [entries] are the lines added to [settingsPath]; no
 * other content of that file is in here. [files] are the files that are added, [backupFolder] is where the settings
 * file is copied first. [otherPhones] may answer already; only those the person confirms stay.
 */
public data class InstallPlan(
    val computerId: Long,
    val settingsPath: String,
    val entries: List<String>,
    val files: List<String>,
    val backupFolder: String,
    val otherPhones: List<PairedPhone>,
)

/** The hook files on the computers: consent first, then install, check and removal. */
public interface HookPackages {
    /** The state of the cards of [computerId]; emits now and after every change. It never polls by itself. */
    public fun state(computerId: Long): Flow<CardsState>

    /** Looks at the computer now, for example when its screen opens. */
    public suspend fun check(computerId: Long)

    /** Reads the computer and says what an install would change. It writes nothing. */
    public suspend fun plan(computerId: Long): Outcome<InstallPlan, InstallError>

    /** Installs or renews the files after the person agreed to [plan] and [confirmed] other phones by fingerprint. */
    public suspend fun install(plan: InstallPlan, confirmed: Set<String>): Outcome<Unit, InstallError>

    /** The person said no: nothing changes on the computer. */
    public suspend fun decline(computerId: Long)

    /** Accepts the phones of [CardsState.NewPhones] by fingerprint; cards work again when all are accepted. */
    public suspend fun confirmPhones(computerId: Long, fingerprints: Set<String>): Outcome<Unit, InstallError>

    /** Removes our entries and files; every other byte of the settings file stays. A waiting request ends at once. */
    public suspend fun uninstall(computerId: Long): Outcome<Unit, InstallError>
}

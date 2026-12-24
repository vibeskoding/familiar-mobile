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

    /**
     * The command on the computer is older than the app supports: no card and no answer (US-012.2). [installed] says
     * that files of this phone are there and can be removed.
     */
    public data class CliTooOld(val installed: Boolean) : CardsState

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

/** What a file or folder of an install is for. */
public enum class PlannedUse {
    /** The program that asks this phone. */
    Hook,

    /** The link to the version in use. */
    CurrentVersion,

    /** The public keys of the phones that may answer. */
    Phones,

    /** The random id of the computer and the version. */
    ComputerId,

    /** Requests while they wait. */
    Requests,

    /** What happened, without any input of a tool. */
    Events,
}

/** One file or folder that an install adds. */
public data class PlannedFile(val path: String, val use: PlannedUse)

/**
 * Exactly what an install will do, for the consent (US-013.1). [entries] are the lines of ours in [settingsPath] after
 * it and [replaced] those that are there now; no other content of that file is in here. [files] are added,
 * [backupFolder] is where the settings file is copied first. [otherPhones] may answer already; only those the person
 * confirms stay. A request waits [waitSeconds] for the phone.
 */
public data class InstallPlan(
    val computerId: Long,
    val settingsPath: String,
    val entries: List<String>,
    val replaced: List<String>,
    val files: List<PlannedFile>,
    val backupFolder: String,
    val otherPhones: List<PairedPhone>,
    val waitSeconds: Int,
)

/**
 * The computer's own copy [name] of its settings file from before the install, offered only when it differs from what a
 * removal leaves (US-014.3). The phone never reads the copy; [settingsSha256] is the settings file it would replace.
 */
public data class SettingsBackup(
    val name: String,
    val savedAtMillis: Long,
    val settingsPath: String,
    val settingsChangedAtMillis: Long,
    val settingsSha256: String,
)

/** The hook files on the computers: consent first, then install, check and removal. */
public interface HookPackages {
    /** The state of the cards of [computerId]; emits now and after every change. It never polls by itself. */
    public fun state(computerId: Long): Flow<CardsState>

    /** Looks at the computer now, for example when its screen opens. It fails when the computer cannot be read. */
    public suspend fun check(computerId: Long): Outcome<Unit, HostError>

    /** Reads the computer and says what an install would change. It writes nothing. */
    public suspend fun plan(computerId: Long): Outcome<InstallPlan, InstallError>

    /** Installs or renews the files after the person agreed to [plan] and [confirmed] other phones by fingerprint. */
    public suspend fun install(plan: InstallPlan, confirmed: Set<String>): Outcome<Unit, InstallError>

    /**
     * Replaces the approval key of this phone and says what the install of [computerId] then changes (US-035.8). The
     * computer must be reachable, or the key stays. The old key signs nothing any more, so the cards of every computer
     * are off until it is installed again.
     */
    public suspend fun renewApproveKey(computerId: Long): Outcome<InstallPlan, InstallError>

    /** The person said no: nothing changes on the computer. */
    public suspend fun decline(computerId: Long)

    /** Accepts the phones of [CardsState.NewPhones] by fingerprint; cards work again when all are accepted. */
    public suspend fun confirmPhones(computerId: Long, fingerprints: Set<String>): Outcome<Unit, InstallError>

    /** The copy that [uninstall] can put back, or null when a removal leaves exactly that file anyway. */
    public suspend fun backup(computerId: Long): Outcome<SettingsBackup?, InstallError>

    /**
     * Removes our entries and files; every other byte of the settings file stays. With [restore] the computer puts that
     * copy back instead, unless the settings file changed since the person saw it. A waiting request ends at once.
     */
    public suspend fun uninstall(computerId: Long, restore: SettingsBackup? = null): Outcome<Unit, InstallError>
}

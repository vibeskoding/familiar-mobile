package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.InstallPlan
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError

/** The settings file at one moment. A null [text] is a file that does not exist. It never leaves the memory. */
internal class SettingsNow(val text: String?, val sha: String?)

/**
 * Host ids for one computer: [fresh] is a new one, and [ofOthers] are those of this phone's other computers. The id is
 * part of what an answer is signed for, so a computer that shows the id of another one gets a new id instead.
 */
internal class HostIds(private val fresh: String, private val ofOthers: Set<String>) {
    /** The id that is on the computer, which other phones use too, or a new one. */
    fun choose(present: String?): String = present?.takeIf { it !in ofOthers } ?: fresh
}

/** Everything an install writes, worked out before anything is written. */
internal class PreparedInstall(
    val facts: HostFacts,
    val settings: SettingsNow,
    val merged: MergedSettings,
    val manifest: HostManifest,
    val others: SignerFile,
) {
    val place: HookPlace get() = facts.place
}

/** One look at the computer and the steps of an install (TE-28). A step that fails leaves the settings file alone. */
internal class HookInstaller(private val sha256: Sha256, private val bundle: ByteArray) {
    val bundleSha: String = sha256.hex(bundle)

    /** Works out an install with the host id that [ids] allows. It writes nothing. */
    suspend fun prepare(link: HostLink, ids: HostIds, own: PhoneSigner): Outcome<PreparedInstall, InstallError> =
        script(link, HookScripts.PROBE).flatMap(HostFacts::of).flatMap { preparedFor(link, it, ids, own) }

    private suspend fun preparedFor(
        link: HostLink,
        facts: HostFacts,
        ids: HostIds,
        own: PhoneSigner,
    ): Outcome<PreparedInstall, InstallError> {
        val old = link.files.text(facts.place.manifest).getOrNull()?.let(HostManifest::parse)
        val hostId = ids.choose(old?.hostId)
        val entries = HookEntries(facts.place, hostId, facts.userHome)
        val others = link.files.text(facts.place.signers).getOrNull().orEmpty()
        val foreign = SignerFile(SignerFile.parse(others).lines - own.lines.toSet())
        return settingsNow(link, facts.place).flatMap { settings ->
            withoutOld(settings, old, entries).flatMap { SettingsText.merged(it, entries.all) }.map { merged ->
                val manifest = HostManifest(hostId, bundleSha, merged.created, HOOK_PROTOCOL)
                PreparedInstall(facts, settings, merged, manifest, foreign)
            }
        }
    }

    private suspend fun settingsNow(link: HostLink, place: HookPlace): Outcome<SettingsNow, InstallError> =
        when (val read = link.files.text(place.settings)) {
            is Outcome.Success -> Outcome.Success(SettingsNow(read.value, sha256.hex(read.value)))

            is Outcome.Failure -> if (read.error == FileError.NotFound) {
                Outcome.Success(SettingsNow(null, null))
            } else {
                Outcome.Failure(read.error.toInstallError())
            }
        }

    /** The settings without the entries of an earlier install, so that a renewal does not add a second set. */
    private fun withoutOld(
        settings: SettingsNow,
        old: HostManifest?,
        entries: HookEntries,
    ): Outcome<String?, InstallError> {
        val text = settings.text?.takeIf { it.isNotBlank() } ?: return Outcome.Success(settings.text)
        return SettingsText.removed(text, old?.created.orEmpty(), entries::isOurs)
            ?.let { Outcome.Success(it) }
            ?: Outcome.Failure(InstallError.SettingsUnreadable)
    }

    fun planOf(computerId: Long, prepared: PreparedInstall): InstallPlan = InstallPlan(
        computerId = computerId,
        settingsPath = prepared.place.settings,
        entries = HookEntries(prepared.place, prepared.manifest.hostId, prepared.facts.userHome).all.map {
            "${it.list.joinToString(".")}: ${it.json}"
        },
        files = listOf(
            "${prepared.place.bundle(bundleSha)}/$HOOK_FILE",
            "${prepared.place.home}/hooks/current",
            prepared.place.signers,
            prepared.place.manifest,
        ),
        backupFolder = prepared.place.backups,
        otherPhones = prepared.others.phones(sha256),
    )

    /** Writes the files first and the settings last: until then nothing runs the hook. */
    suspend fun install(
        link: HostLink,
        prepared: PreparedInstall,
        signers: SignerFile,
    ): Outcome<HookRecord, InstallError> {
        val place = prepared.place
        return done(link, HookScripts.folders(place, bundleSha))
            .flatMap { put(link, "${place.bundle(bundleSha)}/$HOOK_FILE", bundle) }
            .flatMap { put(link, place.signers, signers.text.encodeToByteArray()) }
            .flatMap { put(link, place.manifest, prepared.manifest.text.encodeToByteArray()) }
            .flatMap { done(link, HookScripts.activate(place, bundleSha)) }
            .flatMap { writeSettings(link, place, prepared.settings, prepared.merged.text) }
            .map { settingsSha ->
                HookRecord(place, prepared.facts.userHome, prepared.manifest, signers, settingsSha)
            }
    }

    /** Replaces the settings file only if it is still the one that was read. */
    private suspend fun writeSettings(
        link: HostLink,
        place: HookPlace,
        before: SettingsNow,
        text: String,
    ): Outcome<String, InstallError> = link.files.replace(place.settings, text.encodeToByteArray(), before.sha)
        .map { sha256.hex(text) }
        .mapError { if (it == FileError.Changed) InstallError.SettingsChanged else it.toInstallError() }

    /** Writes [path] unless it already holds exactly [bytes]. */
    suspend fun put(link: HostLink, path: String, bytes: ByteArray): Outcome<Unit, InstallError> {
        val present = link.files.read(path, offset = 0L, length = MAX_FILE_BYTES).getOrNull()?.let(sha256::hex)
        return if (present == sha256.hex(bytes)) {
            Outcome.Success(Unit)
        } else {
            link.files.replace(path, bytes, present).map { }.mapError(FileError::toInstallError)
        }
    }

    /** Takes the trust away first, then the entries, then the files (US-014). */
    suspend fun uninstall(link: HostLink, record: HookRecord): Outcome<Unit, InstallError> {
        val place = record.place
        return settingsNow(link, place).flatMap { settings ->
            val text = settings.text
            val cleaned = text?.let { SettingsText.removed(it, record.manifest.created, record.entries::isOurs) }
            if (text != null && cleaned == null) {
                Outcome.Failure(InstallError.SettingsUnreadable)
            } else {
                val released = done(link, HookScripts.release(place))
                val written = released.flatMap {
                    cleaned?.let { rest -> writeSettings(link, place, settings, rest).map { } } ?: released
                }
                written.flatMap { done(link, HookScripts.remove(place)) }
            }
        }
    }

    private suspend fun script(link: HostLink, script: String): Outcome<HostReport, InstallError> =
        link.run(script, SCRIPT_TIMEOUT).map { HostReport(it.stdout) }.mapError(InstallError::Host)

    /** Runs a script that says `done yes` when every step of it worked. */
    private suspend fun done(link: HostLink, script: String): Outcome<Unit, InstallError> =
        script(link, script).flatMap { report ->
            val unsafe = report.first("unsafe")
            when {
                report.has("done", "yes") -> Outcome.Success(Unit)
                unsafe != null -> Outcome.Failure(InstallError.UnsafeFolder(unsafe))
                else -> Outcome.Failure(InstallError.Host(HostError.Failed("a step of the script failed")))
            }
        }
}

/** The reason in words of an install; the path is known to the caller. */
internal fun FileError.toInstallError(): InstallError = when (this) {
    is FileError.Host -> InstallError.Host(cause)
    FileError.Changed -> InstallError.Host(HostError.Failed("a file changed"))
    FileError.NoSpace -> InstallError.Host(HostError.Failed("no space"))
    FileError.NotAllowed -> InstallError.Host(HostError.Failed("not allowed"))
    FileError.NotFound -> InstallError.Host(HostError.Failed("not found"))
}

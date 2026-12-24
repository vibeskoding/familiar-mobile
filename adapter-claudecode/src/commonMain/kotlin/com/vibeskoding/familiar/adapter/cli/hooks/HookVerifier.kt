package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles
import kotlin.time.Duration.Companion.seconds

/** Longest settings, signers or manifest file that is read into memory. */
internal const val MAX_FILE_BYTES = 4 * 1024 * 1024
internal val SCRIPT_TIMEOUT = 10.seconds

/** What one look at the computer said. [hostNow] is its clock in epoch seconds. [record] is the one to keep. */
internal data class Verified(val state: CardsState, val hostNow: Long, val record: HookRecord)

/**
 * Compares the hook files on the computer with what this phone installed (TE-27) and renews the lease in the same
 * step, so a changed file ends the lease at once. It is the check before every answer, too. One script per look; the
 * settings file itself is read only when its digest is a new one.
 *
 * What the script says about itself is not enough: the cards are on only when the phone's own comparison of the listing
 * agrees and the last line has the random word of this very run.
 */
internal class HookVerifier(
    private val sha256: Sha256,
    private val bundleSha: String,
    private val newTag: () -> String,
) {
    suspend fun verify(link: HostLink, record: HookRecord): Outcome<Verified, HostError> =
        look(link, record).flatMap { look ->
            val updated = if (look.unchanged) null else withNewSettings(link, record, look.report)
            // The settings file changed but our entries in it did not: look again, now with the new digest.
            if (updated == null) Outcome.Success(look to record) else look(link, updated).map { it to updated }
        }.flatMap { (look, current) ->
            val now = look.report.now
            if (now == null) {
                Outcome.Failure(HostError.Failed("no clock"))
            } else {
                Outcome.Success(Verified(stateOf(link, current, look), now, current))
            }
        }

    /** One run of the script. [unchanged] is the phone's own comparison, [leased] the word of this run. */
    private class Look(val report: HostReport, val unchanged: Boolean, val leased: Boolean)

    private suspend fun look(link: HostLink, record: HookRecord): Outcome<Look, HostError> {
        val expected = record.listing(sha256)
        val tag = newTag()
        return link.run(HookScripts.watch(record.place, expected, LEASE_S, tag), SCRIPT_TIMEOUT).map {
            val report = HostReport(it.stdout)
            Look(report, unchanged = report.listing == expected, leased = report.last == "lease $tag")
        }
    }

    private suspend fun withNewSettings(link: HostLink, record: HookRecord, report: HostReport): HookRecord? {
        val settings = link.files.text(record.place.settings).getOrNull()?.takeIf(record.entries::areIn)
        val renewed = settings?.let { record.copy(settingsSha = sha256.hex(it)) }
        return renewed?.takeIf { report.listing == it.listing(sha256) }
    }

    private suspend fun stateOf(link: HostLink, record: HookRecord, look: Look): CardsState = when {
        look.unchanged && look.leased ->
            if (record.manifest.bundle == bundleSha) CardsState.Watching else CardsState.Outdated

        look.report.listing.startsWith("link \nsettings") -> CardsState.Off(declined = false)

        // Nothing changed, but the lease could not be written: no card can be answered.
        look.unchanged -> CardsState.NotChecked

        else -> changeOf(link, record, look.report)
    }

    private suspend fun changeOf(link: HostLink, record: HookRecord, report: HostReport): CardsState {
        val manifest = link.files.text(record.place.manifest).getOrNull()?.let(HostManifest::parse)
        val added = link.files.text(record.place.signers).getOrNull()?.let { addedPhones(record, it, report) }
        return when {
            manifest != null && manifest.protocol > HOOK_PROTOCOL -> CardsState.AppTooOld
            added != null -> CardsState.NewPhones(added)
            else -> CardsState.Changed
        }
    }

    /** The phones that are new in [signers], when lines were only added and nothing else changed at all. */
    private fun addedPhones(record: HookRecord, signers: String, report: HostReport) =
        SignerFile.parse(signers).takeIf { file ->
            file.text == signers &&
                file.lines.containsAll(record.signers.lines) &&
                file.lines.size > record.signers.lines.size &&
                record.copy(signers = file).listing(sha256) == report.listing
        }?.let { file -> SignerFile(file.lines - record.signers.lines.toSet()).phones(sha256) }

    private companion object {
        /** The phone looks every 15 s; one missed look does not end the lease (architecture section 5.3). */
        const val LEASE_S = 40
    }
}

/** The whole text file at [path]; it stays in memory only. */
internal suspend fun RemoteFiles.text(path: String): Outcome<String, FileError> =
    read(path, offset = 0L, length = MAX_FILE_BYTES).map { it.decodeToString() }

package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.SettingsBackup
import com.vibeskoding.familiar.host.connection.HostLink
import kotlin.time.Duration.Companion.seconds

/** Takes everything of ours off a computer again (US-014). The settings file comes first or stays as it is. */
internal class HookRemover(private val sha256: Sha256, private val installer: HookInstaller) {
    /** Takes the trust away first, then the entries, then the files. */
    suspend fun uninstall(link: HostLink, record: HookRecord): Outcome<Unit, InstallError> {
        val place = record.place
        return cleaned(link, record).flatMap { (settings, rest) ->
            installer.done(link, HookScripts.release(place))
                .flatMap { written(link, place, settings, rest) }
                .flatMap { installer.done(link, HookScripts.remove(place)) }
        }
    }

    private suspend fun written(
        link: HostLink,
        place: HookPlace,
        settings: SettingsNow,
        rest: String?,
    ): Outcome<Unit, InstallError> =
        if (rest == null) Outcome.Success(Unit) else installer.writeSettings(link, place, settings, rest).map { }

    /** The settings file now, and its text without our entries; null when there is no file. */
    private suspend fun cleaned(
        link: HostLink,
        record: HookRecord,
    ): Outcome<Pair<SettingsNow, String?>, InstallError> =
        installer.settingsNow(link, record.place).flatMap { settings ->
            val text = settings.text
            val rest = text?.let { SettingsText.removed(it, record.manifest.created, record.entries::isOurs) }
            if (text != null && rest == null) {
                Outcome.Failure(InstallError.SettingsUnreadable)
            } else {
                Outcome.Success(settings to rest)
            }
        }

    /** The copy from before the install, by its facts only, or null when a removal leaves the same bytes. */
    suspend fun backup(link: HostLink, record: HookRecord): Outcome<SettingsBackup?, InstallError> =
        cleaned(link, record).flatMap { (settings, rest) ->
            installer.script(link, HookScripts.backup(record.place)).map { report ->
                val differs = rest != null && report.first("copy-sum") != sha256.hex(rest)
                settings.sha?.takeIf { differs }?.let { offered(record.place, it, report) }
            }
        }

    private fun offered(place: HookPlace, sha: String, report: HostReport): SettingsBackup? {
        val name = report.first("copy")?.takeIf(BACKUP_NAME::matches)
        val saved = report.first("saved")?.toLongOrNull()
        val changed = report.first("changed")?.toLongOrNull()
        return if (name == null || saved == null || changed == null) {
            null
        } else {
            SettingsBackup(name, millisOf(saved), place.settings, millisOf(changed), sha)
        }
    }

    private fun millisOf(epochSeconds: Long) = epochSeconds.seconds.inWholeMilliseconds

    /** Lets the computer copy [backup] over its settings file, then takes the rest away. */
    suspend fun restore(link: HostLink, record: HookRecord, backup: SettingsBackup): Outcome<Unit, InstallError> {
        val known = BACKUP_NAME.matches(backup.name) && DIGEST.matches(backup.settingsSha256)
        if (!known) return Outcome.Failure(InstallError.Host(HostError.Failed("not a copy of ours")))
        return installer.script(link, HookScripts.restore(record.place, backup.name, backup.settingsSha256))
            .flatMap { report ->
                when {
                    report.has("done", "yes") -> Outcome.Success(Unit)
                    report.has("done", "changed") -> Outcome.Failure(InstallError.SettingsChanged)
                    else -> Outcome.Failure(InstallError.Host(HostError.Failed("the copy was not put back")))
                }
            }
            .flatMap { installer.done(link, HookScripts.release(record.place)) }
            .flatMap { installer.done(link, HookScripts.remove(record.place)) }
    }

    private companion object {
        /** The names that [HookScripts.activate] gives; the name goes into a script again. */
        val BACKUP_NAME = Regex("""settings\.[0-9]{8}T[0-9]{6}Z\.json""")
        val DIGEST = Regex("[0-9a-f]{64}")
    }
}

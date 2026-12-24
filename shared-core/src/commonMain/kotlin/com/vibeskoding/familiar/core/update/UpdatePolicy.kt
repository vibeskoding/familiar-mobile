package com.vibeskoding.familiar.core.update

/** The running app: its version, and the Android API level of the phone. */
public data class InstalledApp(val versionCode: Long, val sdk: Int)

/** Why nothing is offered. */
public enum class NoUpdate {
    /** The running version is the newest one. */
    UpToDate,

    /** A manifest that must be read could not be read or verified, so nothing is installed. */
    NotVerified,

    /** The release is not for this app: another package, signer or download address. */
    NotForThisApp,

    /** The manifest is older than one already seen. */
    Replayed,

    /** The phone's clock is more than a day behind the manifest. */
    ClockWrong,

    /** Updates are stopped by the manifest. */
    Halted,

    /** The new version is itself known to be bad. */
    ReleaseBlocked,

    /** The new version needs a newer Android. */
    PhoneTooOld,
}

/** What may be installed. */
public sealed interface UpdateOffer {
    /** [stale]: the manifest is past its date; the update may still be installed, with a warning (US-076.2). */
    public data class Available(val manifest: UpdateManifest, val stale: Boolean) : UpdateOffer

    public data class None(val reason: NoUpdate) : UpdateOffer
}

/** The result of one check. [warning] is the entry about the running version, also when nothing is offered. */
public data class UpdateVerdict(val offer: UpdateOffer, val warning: BlockedVersion?)

/** The pre-release manifest of a check. */
public sealed interface PreRelease {
    /** "Receive pre-releases" is off, or this is the beta package. */
    public data object NotAsked : PreRelease

    /** Null when it is missing or refused. */
    public data class Asked(val manifest: UpdateManifest?) : PreRelease
}

/** The manifests of one check. [main] is the one of the app's own channel, null when it is missing or refused. */
public data class FetchedManifests(val main: UpdateManifest?, val pre: PreRelease = PreRelease.NotAsked)

/** A phone clock up to one day behind is accepted (US-076.2). */
private const val CLOCK_TOLERANCE_MILLIS = 24L * 60 * 60 * 1_000

/**
 * Decides what a set of verified manifests means for this phone (TE-75). Pure; O(b) for b blocked entries.
 *
 * A manifest of the wrong channel counts as missing, and without the main one nothing is installed. Then `halt` wins
 * over `blocked`, and that over the version. `halt` and `blocked` of every manifest apply to all of them.
 */
public class UpdatePolicy(private val trust: UpdateTrust, private val mainChannel: ReleaseChannel) {
    /** [newestIssuedAtMillis] is the newest `issuedAt` seen so far per channel; anything older is a replay. */
    public fun decide(
        app: InstalledApp,
        fetched: FetchedManifests,
        newestIssuedAtMillis: Map<ReleaseChannel, Long>,
        nowMillis: Long,
    ): UpdateVerdict {
        val main = fetched.main?.takeIf { it.channel == mainChannel }
        val known = listOfNotNull(main, preRelease(fetched.pre)).filterNot { isReplayed(it, newestIssuedAtMillis) }
        val blocked = known.flatMap { it.blocked }
        val offer = when {
            main == null -> UpdateOffer.None(NoUpdate.NotVerified)
            main !in known -> UpdateOffer.None(NoUpdate.Replayed)
            known.any { isFuture(it, nowMillis) } -> UpdateOffer.None(NoUpdate.ClockWrong)
            known.any { it.halt } -> UpdateOffer.None(NoUpdate.Halted)
            else -> newest(known.filter { it.versionCode > app.versionCode }, blocked, app.sdk, nowMillis)
        }
        return UpdateVerdict(offer, warningFor(app, blocked))
    }

    private fun preRelease(pre: PreRelease): UpdateManifest? = when (pre) {
        PreRelease.NotAsked -> null
        is PreRelease.Asked -> pre.manifest?.takeIf { it.channel == ReleaseChannel.Pre }
    }

    /** The newest of [newer] that may be installed; when none may, the reason of the newest one. */
    private fun newest(
        newer: List<UpdateManifest>,
        blocked: List<BlockedVersion>,
        sdk: Int,
        nowMillis: Long,
    ): UpdateOffer {
        val judged = newer.sortedByDescending { it.versionCode }.map { it to refusal(it, blocked, sdk) }
        val best = judged.firstOrNull { (_, refusal) -> refusal == null }?.first
        return if (best != null) {
            UpdateOffer.Available(best, stale = nowMillis > best.validUntilMillis)
        } else {
            UpdateOffer.None(judged.firstOrNull()?.second ?: NoUpdate.UpToDate)
        }
    }

    private fun refusal(manifest: UpdateManifest, blocked: List<BlockedVersion>, sdk: Int): NoUpdate? = when {
        !isOurs(manifest.file) -> NoUpdate.NotForThisApp
        blocked.any { it.versionCode == manifest.versionCode } -> NoUpdate.ReleaseBlocked
        manifest.minSdk > sdk -> NoUpdate.PhoneTooOld
        else -> null
    }

    /** A path with `..` could leave the allowed folder, so it never matches a prefix. */
    private fun isOurs(file: ReleaseFile): Boolean = file.packageName == trust.packageName &&
        file.signerSha256 in trust.signerPins &&
        ".." !in file.url &&
        trust.filePrefixes.any(file.url::startsWith)

    private fun isFuture(manifest: UpdateManifest, nowMillis: Long): Boolean =
        nowMillis < manifest.issuedAtMillis - CLOCK_TOLERANCE_MILLIS

    private fun isReplayed(manifest: UpdateManifest, newest: Map<ReleaseChannel, Long>): Boolean =
        manifest.issuedAtMillis < (newest[manifest.channel] ?: Long.MIN_VALUE)

    private fun warningFor(app: InstalledApp, blocked: List<BlockedVersion>): BlockedVersion? =
        blocked.filter { it.versionCode == app.versionCode }.maxByOrNull { it.security }
}

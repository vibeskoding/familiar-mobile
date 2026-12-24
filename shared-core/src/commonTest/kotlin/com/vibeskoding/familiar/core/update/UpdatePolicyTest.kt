package com.vibeskoding.familiar.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdatePolicyTest {
    private val policy = UpdatePolicy(testTrust, ReleaseChannel.Stable)
    private val app = InstalledApp(versionCode = 10, sdk = 36)

    private fun decide(
        main: UpdateManifest?,
        pre: PreRelease = PreRelease.NotAsked,
        seen: Map<ReleaseChannel, Long> = emptyMap(),
        now: Long = NOW_MILLIS,
    ): UpdateVerdict = policy.decide(app, FetchedManifests(main, pre), seen, now)

    private fun refusal(
        main: UpdateManifest?,
        pre: PreRelease = PreRelease.NotAsked,
        seen: Map<ReleaseChannel, Long> = emptyMap(),
        now: Long = NOW_MILLIS,
    ): NoUpdate? = (decide(main, pre, seen, now).offer as? UpdateOffer.None)?.reason

    private fun pre(versionCode: Long = 12, halt: Boolean = false, blocked: List<BlockedVersion> = emptyList()) =
        PreRelease.Asked(manifest(versionCode, ReleaseChannel.Pre, halt, blocked))

    @Test
    fun onlyANewerVersionIsOffered() {
        assertEquals(UpdateOffer.Available(manifest(11), stale = false), decide(manifest(11)).offer)
        assertEquals(NoUpdate.UpToDate, refusal(manifest(10)))
        assertEquals(NoUpdate.UpToDate, refusal(manifest(9)))
    }

    @Test
    fun aMissingMainManifestStopsAPreReleaseToo() {
        assertEquals(NoUpdate.NotVerified, refusal(null))
        assertEquals(NoUpdate.NotVerified, refusal(null, pre()))
    }

    @Test
    fun aManifestOfAnotherChannelCountsAsMissing() {
        assertEquals(NoUpdate.NotVerified, refusal(manifest(11, ReleaseChannel.Beta)))
        assertEquals(NoUpdate.NotVerified, refusal(manifest(11, ReleaseChannel.Pre)))
        val beta = PreRelease.Asked(manifest(12, ReleaseChannel.Beta))
        assertEquals(NoUpdate.UpToDate, refusal(manifest(10), beta))
    }

    @Test
    fun theBetaPackageRefusesAStableManifest() {
        val betaPolicy = UpdatePolicy(testTrust, ReleaseChannel.Beta)
        val stable = betaPolicy.decide(app, FetchedManifests(manifest(11)), emptyMap(), NOW_MILLIS)
        assertEquals(UpdateOffer.None(NoUpdate.NotVerified), stable.offer)
    }

    @Test
    fun theNewestOfBothChannelsIsOffered() {
        val preRelease = pre(12)
        val newestPre = UpdateOffer.Available(manifest(12, ReleaseChannel.Pre), false)
        assertEquals(newestPre, decide(manifest(11), preRelease).offer)
        assertEquals(UpdateOffer.Available(manifest(13), false), decide(manifest(13), preRelease).offer)
        assertEquals(UpdateOffer.Available(manifest(11), false), decide(manifest(11), PreRelease.Asked(null)).offer)
    }

    @Test
    fun haltInEitherManifestStopsEveryInstall() {
        assertEquals(NoUpdate.Halted, refusal(manifest(11, halt = true)))
        assertEquals(NoUpdate.Halted, refusal(manifest(11, halt = true), pre()))
        assertEquals(NoUpdate.Halted, refusal(manifest(11), pre(halt = true)))
    }

    @Test
    fun aVersionBlockedInOneManifestIsNotInstalledFromTheOther() {
        val stable = manifest(11, blocked = listOf(BlockedVersion(12, false)))
        assertEquals(UpdateOffer.Available(stable, false), decide(stable, pre(12)).offer)
        assertEquals(NoUpdate.ReleaseBlocked, refusal(manifest(11, blocked = listOf(BlockedVersion(11, false)))))
    }

    @Test
    fun theWarningIsOnlyForTheRunningVersionAndSurvivesHalt() {
        fun warning(vararg codes: Long) =
            decide(manifest(11, blocked = codes.map { BlockedVersion(it, false) })).warning
        assertEquals(BlockedVersion(10, false), warning(10))
        assertNull(warning(9, 11))
        assertNull(warning())
        val halted = manifest(11, halt = true, blocked = listOf(BlockedVersion(10, true)))
        assertEquals(BlockedVersion(10, true), decide(halted).warning)
    }

    @Test
    fun aSecurityWarningWinsOverAPlainOne() {
        val stable = manifest(10, blocked = listOf(BlockedVersion(10, false)))
        val preRelease = pre(10, blocked = listOf(BlockedVersion(10, true)))
        assertEquals(BlockedVersion(10, true), decide(stable, preRelease).warning)
    }

    @Test
    fun aReleaseThatIsNotOursIsRefused() {
        val file = manifest().file
        listOf(
            file.copy(packageName = "$PACKAGE.beta"),
            file.copy(signerSha256 = FILE_HASH),
            file.copy(url = "https://github.com.evil.example/vibeskoding/familiar-mobile/releases/a.apk"),
            file.copy(url = "http://github.com/vibeskoding/familiar-mobile/releases/a.apk"),
            file.copy(url = "$RELEASES../../../other/a.apk"),
        ).forEach { assertEquals(NoUpdate.NotForThisApp, refusal(manifest().copy(file = it)), it.toString()) }
    }

    @Test
    fun anOlderManifestThanTheNewestSeenIsAReplay() {
        val issued = manifest().issuedAtMillis
        assertNull(refusal(manifest(11), seen = mapOf(ReleaseChannel.Stable to issued)))
        assertEquals(NoUpdate.Replayed, refusal(manifest(11), seen = mapOf(ReleaseChannel.Stable to issued + 1)))
        assertNull(refusal(manifest(11), seen = mapOf(ReleaseChannel.Pre to issued + 1)))
    }

    @Test
    fun theManifestIsStaleOneMomentAfterItsDate() {
        val until = manifest().validUntilMillis
        fun stale(now: Long) = (decide(manifest(11), now = now).offer as? UpdateOffer.Available)?.stale
        assertEquals(false, stale(until - 1_000))
        assertEquals(false, stale(until))
        assertEquals(true, stale(until + 1_000))
    }

    @Test
    fun aClockMoreThanADayBehindInstallsNothing() {
        val dayBefore = manifest().issuedAtMillis - DAY_SECONDS * 1_000
        assertNull(refusal(manifest(11), now = dayBefore))
        assertEquals(NoUpdate.ClockWrong, refusal(manifest(11), now = dayBefore - 1))
    }

    @Test
    fun aReleaseForANewerAndroidIsNotOffered() {
        assertNull(refusal(manifest(11).copy(minSdk = 36)))
        assertEquals(NoUpdate.PhoneTooOld, refusal(manifest(11).copy(minSdk = 37)))
    }
}

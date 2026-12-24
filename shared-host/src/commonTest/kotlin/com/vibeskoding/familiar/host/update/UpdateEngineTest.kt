package com.vibeskoding.familiar.host.update

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.InstalledApp
import com.vibeskoding.familiar.core.update.ManifestReader
import com.vibeskoding.familiar.core.update.NoUpdate
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.SignatureCheck
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.core.update.UpdatePolicy
import com.vibeskoding.familiar.core.update.UpdateSettings
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.core.update.UpdateTrust
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val MAIN = "https://one.example/stable.json"
private const val MIRROR = "https://two.example/stable.json"
private const val PRE = "https://one.example/pre.json"
private const val FILES = "https://one.example/files/"
private const val PACKAGE = "com.example.app"
private const val ISSUED = 1_800_000_000L
private const val FILE_BYTES = 100L

class UpdateEngineTest {
    private val key = byteArrayOf(7)
    private val hash = "ab".repeat(32)
    private val trust = UpdateTrust(PACKAGE, listOf(key), setOf(hash), listOf(FILES))
    private val signatures = SignatureCheck { publicKey, _, signature -> signature.contentEquals(publicKey) }
    private val answers = mutableMapOf<String, ManifestAnswer>()
    private val requests = mutableListOf<Pair<String, String?>>()
    private val source = ManifestSource { url, etag ->
        requests += url to etag
        answers[url] ?: ManifestAnswer.Unavailable
    }
    private val files = FakeFiles()
    private val installFailure = UpdateFailure.Cancelled
    private var installs = 0
    private var unmetered = true
    private val state = InMemoryPhoneState()
    private val settings = InMemorySettings()

    /** A new engine is a new process: it shares only what the phone stores. */
    private fun engine(): UpdateEngine {
        val urls = mapOf(ReleaseChannel.Stable to listOf(MAIN, MIRROR), ReleaseChannel.Pre to listOf(PRE))
        val installer = ReleaseInstaller {
            installs++
            installFailure
        }
        return UpdateEngine(
            UpdateSubject(InstalledApp(versionCode = 10, sdk = 36), ReleaseChannel.Stable),
            ManifestLookup(urls, source, ManifestReader(trust, signatures, emptyList()), state),
            UpdatePolicy(trust, ReleaseChannel.Stable),
            UpdateDelivery(files, installer) { unmetered },
            settings,
            clock = { (ISSUED + 1) * 1_000 },
        )
    }

    private class FakeFiles : ReleaseFiles {
        var result: suspend () -> Outcome<Unit, UpdateFailure> = { Outcome.Success(Unit) }
        val downloaded = mutableListOf<Long>()

        override suspend fun download(
            manifest: UpdateManifest,
            onReceived: (Long) -> Unit,
        ): Outcome<Unit, UpdateFailure> {
            downloaded += manifest.versionCode
            onReceived(FILE_BYTES / 2)
            return result()
        }

        override suspend fun clear() = Unit
    }

    private fun body(
        versionCode: Int = 11,
        channel: String = "stable",
        extra: String = "",
        issued: Long = ISSUED,
        etag: String? = null,
    ): ManifestAnswer.Body {
        val payload = """{"schema":1,"channel":"$channel","versionCode":$versionCode,"versionName":"1.1",""" +
            """"minSdk":33,"apks":{"universal":{"url":"${FILES}a.apk","size":$FILE_BYTES,"sha256":"$hash",""" +
            """"signerCertSha256":"$hash","packageName":"$PACKAGE"}},"issuedAt":$issued,"validUntil":${issued + 9},"notesUrl":"$FILES"$extra}"""
        return ManifestAnswer.Body(signed(payload, key), etag)
    }

    private fun signed(payload: String, signature: ByteArray): String =
        """{"payload":"${Base64.encode(payload.encodeToByteArray())}","signature":"${Base64.encode(signature)}"}"""

    private fun readyVersion(engine: UpdateEngine): Long =
        assertIs<UpdateState.Ready>(engine.state.value).offer.manifest.versionCode

    @Test
    fun aNewVersionIsDownloadedAndWaitsForTheInstall() = runTest {
        answers[MAIN] = body()
        val engine = engine()
        engine.check()
        assertEquals(11, readyVersion(engine))
        assertEquals(0, installs)
    }

    @Test
    fun noRequestIsMadeWhileChecksAreOff() = runTest {
        answers[MAIN] = body()
        settings.set(UpdateSettings.checkForUpdates, false)
        val engine = engine()
        engine.check()
        assertEquals(emptyList(), requests)
        assertEquals(UpdateState.Idle, engine.state.value)
    }

    @Test
    fun aMeteredNetworkWaitsForThePersonOrTheSetting() = runTest {
        answers[MAIN] = body()
        unmetered = false
        val asked = engine()
        asked.check()
        assertIs<UpdateState.Available>(asked.state.value)
        assertEquals(emptyList(), files.downloaded)
        asked.download()
        assertEquals(11, readyVersion(asked))

        settings.set(UpdateSettings.useAnyNetwork, true)
        val allowed = engine()
        allowed.check()
        assertEquals(11, readyVersion(allowed))
    }

    @Test
    fun theSecondAddressIsUsedWhenTheFirstDoesNotVerify() = runTest {
        listOf(
            ManifestAnswer.Unavailable,
            ManifestAnswer.Body("<html>Sign in</html>", null),
            ManifestAnswer.Body(signed("{}", byteArrayOf(9)), null),
        ).forEach { first ->
            answers[MAIN] = first
            answers[MIRROR] = body()
            val engine = engine()
            engine.check()
            assertEquals(11, readyVersion(engine), first.toString())
        }
    }

    @Test
    fun anUnchangedManifestIsReadFromThePhoneAndTheTagGoesOnlyToItsAddress() = runTest {
        answers[MAIN] = body(etag = "tag")
        engine().check()
        answers[MAIN] = ManifestAnswer.NotModified
        val engine = engine()
        engine.check()
        assertEquals(11, readyVersion(engine))

        answers[MAIN] = ManifestAnswer.Unavailable
        engine().check()
        assertEquals(listOf(MAIN to null, MAIN to "tag", MAIN to "tag", MIRROR to null), requests)
    }

    @Test
    fun notModifiedWithoutAKeptTextFindsNothing() = runTest {
        answers[MAIN] = ManifestAnswer.NotModified
        val engine = engine()
        engine.check()
        assertEquals(UpdateState.NothingNew(NoUpdate.NotVerified), engine.state.value)
    }

    @Test
    fun anOlderManifestPlayedBackIsRefusedAlsoAfterARestart() = runTest {
        answers[MAIN] = body(versionCode = 12, issued = ISSUED)
        engine().check()
        answers[MAIN] = body(versionCode = 11, issued = ISSUED - 1)
        val engine = engine()
        engine.check()
        assertEquals(UpdateState.NothingNew(NoUpdate.Replayed), engine.state.value)
        assertEquals(listOf(12L), files.downloaded)
    }

    @Test
    fun preReleasesAreAskedForOnlyWithTheSettingOn() = runTest {
        answers[MAIN] = body(versionCode = 10)
        answers[PRE] = body(versionCode = 12, channel = "pre")
        val off = engine()
        off.check()
        assertEquals(UpdateState.NothingNew(NoUpdate.UpToDate), off.state.value)
        assertEquals(listOf(MAIN), requests.map { it.first })

        settings.set(UpdateSettings.receivePreReleases, true)
        val on = engine()
        on.check()
        assertEquals(12, readyVersion(on))
    }

    @Test
    fun aPreReleaseIsNotInstalledWithoutTheStableManifest() = runTest {
        settings.set(UpdateSettings.receivePreReleases, true)
        answers[PRE] = body(versionCode = 12, channel = "pre")
        val engine = engine()
        engine.check()
        assertEquals(UpdateState.NothingNew(NoUpdate.NotVerified), engine.state.value)
        assertEquals(emptyList(), files.downloaded)
    }

    @Test
    fun theWarningAboutTheRunningVersionSurvivesALostNetwork() = runTest {
        answers[MAIN] = body(versionCode = 10, extra = ""","blocked":[{"versionCode":10,"security":true}]""")
        val online = engine()
        online.check()
        assertEquals(BlockedVersion(10, true), online.warning.value)

        answers.clear()
        val offline = engine()
        offline.check()
        assertEquals(BlockedVersion(10, true), offline.warning.value)
    }

    @Test
    fun aFailedDownloadIsNamedAndTheNextCheckTriesAgain() = runTest {
        answers[MAIN] = body()
        files.result = { Outcome.Failure(UpdateFailure.WrongSigner) }
        val engine = engine()
        engine.check()
        assertEquals(UpdateFailure.WrongSigner, assertIs<UpdateState.Failed>(engine.state.value).failure)
        engine.install()
        assertEquals(0, installs)

        files.result = { Outcome.Success(Unit) }
        engine.check()
        assertEquals(11, readyVersion(engine))
    }

    @Test
    fun aRefusedInstallIsTriedOncePerTap() = runTest {
        answers[MAIN] = body()
        val engine = engine()
        engine.check()
        engine.install()
        assertEquals(UpdateFailure.Cancelled, assertIs<UpdateState.Failed>(engine.state.value).failure)
        assertEquals(1, installs)
    }

    @Test
    fun aCancelledDownloadCanBeAskedForAgain() = runTest {
        answers[MAIN] = body()
        val started = CompletableDeferred<Unit>()
        files.result = {
            started.complete(Unit)
            awaitCancellation()
        }
        val engine = engine()
        val job = launch { engine.check() }
        started.await()
        assertEquals(FILE_BYTES / 2, assertIs<UpdateState.Downloading>(engine.state.value).receivedBytes)
        job.cancelAndJoin()
        assertIs<UpdateState.Available>(engine.state.value)

        files.result = { Outcome.Success(Unit) }
        engine.download()
        assertEquals(11, readyVersion(engine))
    }
}

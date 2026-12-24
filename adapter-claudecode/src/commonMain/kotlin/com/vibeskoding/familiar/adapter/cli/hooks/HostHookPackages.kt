package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.approval.HookPackages
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.InstallPlan
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.security.ApprovalKeys
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the installed files are made of: the reviewed [hook] of the app, this phone's [name] and random ids (UUIDs). */
public class HookSource(public val hook: () -> ByteArray, public val name: String, public val newId: () -> String)

/**
 * The hook files of every computer (US-013 to US-015). What this phone installed is kept in [records]; the computer
 * is compared with it and never believed. Changes to one computer run one after the other.
 */
public class HostHookPackages(
    private val connections: HostConnections,
    private val records: HookRecords,
    private val keys: ApprovalKeys,
    private val sha256: Sha256,
    private val source: HookSource,
    private val work: CoroutineDispatcher = Dispatchers.Default,
) : HookPackages {
    private val installer by lazy { HookInstaller(sha256, source.hook()) }
    private val verifier by lazy { HookVerifier(sha256, installer.bundleSha, source.newId) }
    private val states = MutableStateFlow<Map<Long, CardsState>>(emptyMap())
    private val hostIds = mutableMapOf<Long, String>()
    private val changing = Mutex()

    override fun state(computerId: Long): Flow<CardsState> =
        states.map { it[computerId] ?: CardsState.NotChecked }.distinctUntilChanged()

    override suspend fun check(computerId: Long) {
        verify(computerId)
    }

    /** One look at [computerId]: the check before a lease and before every answer. */
    internal suspend fun verify(computerId: Long): Outcome<Verified, HostError> {
        // After a reset or a renewal the phone has other keys than the computer knows: that is not paired any more.
        val own = keys.phoneSigner(source.name).getOrNull()
        val record = records.of(computerId)?.takeIf { own != null && it.signers.has(own) }
        val seen = if (record == null) {
            report(computerId, CardsState.Off(declined = records.wasDeclined(computerId)))
            Outcome.Failure(HostError.Failed("no hook files of this phone"))
        } else {
            connections.link(computerId).flatMap { link ->
                withContext(work) { verifier.verify(link, record) }
            }
        }
        seen.getOrNull()?.let { verified ->
            if (verified.record != record) records.save(computerId, verified.record)
            report(computerId, verified.state)
        }
        return seen
    }

    override suspend fun plan(computerId: Long): Outcome<InstallPlan, InstallError> =
        withLink(computerId) { link, _ -> prepare(computerId, link).map { installer.planOf(computerId, it) } }

    override suspend fun install(plan: InstallPlan, confirmed: Set<String>): Outcome<Unit, InstallError> =
        withLink(plan.computerId) { link, own ->
            prepare(plan.computerId, link).flatMap { prepared ->
                // The person agreed to one plan; if the computer changed since, they have to see the new one.
                if (installer.planOf(plan.computerId, prepared) == plan) {
                    val signers = SignerFile(prepared.others.keeping(confirmed, sha256).lines + own.lines)
                    installer.install(link, prepared, signers).map { records.save(plan.computerId, it) }
                } else {
                    Outcome.Failure(InstallError.SettingsChanged)
                }
            }
        }.map { verify(plan.computerId) }

    private suspend fun prepare(computerId: Long, link: HostLink): Outcome<PreparedInstall, InstallError> =
        keys.phoneSigner(source.name).flatMap { own ->
            val ids = HostIds(hostIds.getOrPut(computerId, source.newId), records.hostIdsBeside(computerId))
            installer.prepare(link, ids, own)
        }

    override suspend fun decline(computerId: Long) {
        records.decline(computerId)
        if (records.of(computerId) == null) report(computerId, CardsState.Off(declined = true))
    }

    override suspend fun confirmPhones(computerId: Long, fingerprints: Set<String>): Outcome<Unit, InstallError> =
        withLink(computerId) { link, _ ->
            val record = records.of(computerId)
            val file = link.files.text(record?.place?.signers.orEmpty()).getOrNull()?.let(SignerFile::parse)
            val known = record?.signers?.phones(sha256)?.map { it.fingerprint }.orEmpty()
            if (record == null || file == null || file.keeping(fingerprints + known, sha256) != file) {
                // Something is there that nobody confirmed: the next look shows it again.
                Outcome.Success(Unit)
            } else {
                Outcome.Success(records.save(computerId, record.copy(signers = file)))
            }
        }.map { verify(computerId) }

    override suspend fun uninstall(computerId: Long): Outcome<Unit, InstallError> = withLink(computerId) { link, _ ->
        val record = records.of(computerId)
        val removed = record?.let { installer.uninstall(link, it) } ?: Outcome.Success(Unit)
        removed.map {
            records.remove(computerId)
            hostIds.remove(computerId)
            report(computerId, CardsState.Off(declined = false))
        }
    }

    private suspend fun <T> withLink(
        computerId: Long,
        action: suspend (HostLink, PhoneSigner) -> Outcome<T, InstallError>,
    ): Outcome<T, InstallError> = changing.withLock {
        keys.phoneSigner(source.name).flatMap { own ->
            connections.link(computerId).mapError(InstallError::Host).flatMap { link ->
                withContext(work) { action(link, own) }
            }
        }
    }

    private fun report(computerId: Long, state: CardsState) = states.update { it + (computerId to state) }
}

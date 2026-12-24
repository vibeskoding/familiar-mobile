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
import com.vibeskoding.familiar.host.approval.SettingsBackup
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.ApprovalKeys
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
    /** False while the command of a computer is older than the app supports (US-012.2); emits now and on a change. */
    internal val supported: (Long) -> Flow<Boolean> = { flowOf(true) },
) : HookPackages {
    private val installer by lazy { HookInstaller(sha256, source.hook()) }
    private val remover by lazy { HookRemover(sha256, installer) }
    private val verifier by lazy { HookVerifier(sha256, installer.bundleSha, source.newId) }
    private val states = MutableStateFlow<Map<Long, CardsState>>(emptyMap())
    private val hostIds = mutableMapOf<Long, String>()
    private val changing = Mutex()

    override fun state(computerId: Long): Flow<CardsState> =
        states.map { it[computerId] ?: CardsState.NotChecked }.distinctUntilChanged()

    override suspend fun check(computerId: Long): Outcome<Unit, HostError> {
        val seen = verify(computerId)
        // Nothing is installed for this phone: that is known without a look at the computer.
        val isKnown = states.value[computerId].let { it is CardsState.Off || it is CardsState.CliTooOld }
        return if (isKnown) Outcome.Success(Unit) else seen.map { }
    }

    /** One look at [computerId]: the check before a lease and before every answer. */
    internal suspend fun verify(computerId: Long): Outcome<Verified, HostError> {
        // After a reset or a renewal the phone has other keys than the computer knows: that is not paired any more.
        val own = keys.phoneSigner(source.name).getOrNull()
        val record = records.of(computerId)?.takeIf { own != null && it.signers.has(own) }
        val isSupported = supported(computerId).first()
        val seen = if (!isSupported) {
            states.report(computerId, CardsState.CliTooOld(installed = record != null))
            Outcome.Failure(HostError.Failed("the command of the computer is too old for cards"))
        } else if (record == null) {
            states.report(computerId, CardsState.Off(declined = records.wasDeclined(computerId)))
            Outcome.Failure(HostError.Failed("no hook files of this phone"))
        } else {
            connections.link(computerId).flatMap { link ->
                withContext(work) { verifier.verify(link, record) }
            }
        }
        seen.getOrNull()?.let { verified ->
            if (verified.record != record) records.save(computerId, verified.record)
            states.report(computerId, verified.state)
        }
        return seen
    }

    override suspend fun plan(computerId: Long): Outcome<InstallPlan, InstallError> =
        withLink(computerId) { reach -> reach.prepare().map { installer.planOf(computerId, it) } }

    override suspend fun renewApproveKey(computerId: Long): Outcome<InstallPlan, InstallError> {
        val renewed = changing.withLock {
            // The computer has to be in reach before the old key goes: without it no computer could be set up again.
            connections.link(computerId).mapError(InstallError::Host).flatMap {
                keys.publicKey(AnswerKey.Approve).getOrNull()?.let { old -> records.retire(old.keyFileFields()) }
                keys.renewApproveKey().mapError(InstallError::Key)
            }
        }
        return renewed.flatMap {
            // The computer knows the old key: its cards are off until the person agrees to the new install.
            verify(computerId)
            plan(computerId)
        }
    }

    override suspend fun install(plan: InstallPlan, confirmed: Set<String>): Outcome<Unit, InstallError> =
        withLink(plan.computerId) { reach ->
            reach.prepare().flatMap { prepared ->
                // The person agreed to one plan; if the computer changed since, they have to see the new one.
                if (installer.planOf(plan.computerId, prepared) == plan) {
                    val kept = prepared.others.keeping(confirmed, sha256)
                    val signers = SignerFile(kept.lines + reach.own.signer.lines)
                    installer.install(reach.link, prepared, signers).map { records.save(plan.computerId, it) }
                } else {
                    Outcome.Failure(InstallError.SettingsChanged)
                }
            }
        }.map { verify(plan.computerId) }

    override suspend fun decline(computerId: Long) {
        records.decline(computerId)
        if (records.of(computerId) == null) states.report(computerId, CardsState.Off(declined = true))
    }

    override suspend fun confirmPhones(computerId: Long, fingerprints: Set<String>): Outcome<Unit, InstallError> =
        withLink(computerId) { reach ->
            val record = records.of(computerId)
            val file = reach.link.files.text(record?.place?.signers.orEmpty()).getOrNull()?.let(SignerFile::parse)
            val known = record?.signers?.phones(sha256)?.map { it.fingerprint }.orEmpty()
            if (record == null || file == null || file.keeping(fingerprints + known, sha256) != file) {
                // Something is there that nobody confirmed: the next look shows it again.
                Outcome.Success(Unit)
            } else {
                Outcome.Success(records.save(computerId, record.copy(signers = file)))
            }
        }.map { verify(computerId) }

    override suspend fun backup(computerId: Long): Outcome<SettingsBackup?, InstallError> =
        withLink(computerId) { reach ->
            records.of(computerId)?.let { remover.backup(reach.link, it) } ?: Outcome.Success(null)
        }

    override suspend fun uninstall(computerId: Long, restore: SettingsBackup?): Outcome<Unit, InstallError> =
        withLink(computerId) { reach ->
            val record = records.of(computerId)
            val removed = when {
                record == null -> Outcome.Success(Unit)
                restore == null -> remover.uninstall(reach.link, record)
                else -> remover.restore(reach.link, record, restore)
            }
            removed.map {
                records.remove(computerId)
                hostIds.remove(computerId)
                states.report(computerId, CardsState.Off(declined = false))
            }
        }

    /** The connection to a computer, this phone's own keys and the ids that the computer may have. */
    private inner class Reach(val link: HostLink, val own: PhoneKeys, val ids: HostIds) {
        suspend fun prepare(): Outcome<PreparedInstall, InstallError> = installer.prepare(link, ids, own)
    }

    private suspend fun <T> withLink(
        computerId: Long,
        action: suspend (Reach) -> Outcome<T, InstallError>,
    ): Outcome<T, InstallError> = changing.withLock {
        keys.phoneSigner(source.name).flatMap { own ->
            connections.link(computerId).mapError(InstallError::Host).flatMap { link ->
                val ids = HostIds(hostIds.getOrPut(computerId, source.newId), records.hostIdsBeside(computerId))
                val phone = PhoneKeys(own, records.retired())
                withContext(work) { action(Reach(link, phone, ids)) }
            }
        }
    }
}

private fun MutableStateFlow<Map<Long, CardsState>>.report(computerId: Long, state: CardsState) =
    update { it + (computerId to state) }

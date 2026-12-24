package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** What this phone installed on each computer, and where the person said no (pattern: repository). */
public class HookRecords(private val phoneState: PhoneState) {
    /** Every computer with files of this phone; emits now and after every install and removal. */
    internal fun computers(): Flow<Set<Long>> = phoneState.entries(NAMESPACE)
        .map { stored -> stored.getOrNull().orEmpty().keys.mapNotNull(::computerOf).toSet() }
        .distinctUntilChanged()

    internal suspend fun of(computerId: Long): HookRecord? = stored()[recordKey(computerId)]?.let(HookRecord::parse)

    /** The host ids of every other computer than [computerId]. */
    internal suspend fun hostIdsBeside(computerId: Long): Set<String> = (stored() - recordKey(computerId))
        .filterKeys { it.startsWith(RECORD) }
        .mapNotNull { HookRecord.parse(it.value)?.manifest?.hostId }
        .toSet()

    internal suspend fun wasDeclined(computerId: Long): Boolean = declinedKey(computerId) in stored()

    internal suspend fun save(computerId: Long, record: HookRecord) =
        write(recordKey(computerId) to record.toJson(), declinedKey(computerId) to null)

    internal suspend fun remove(computerId: Long) = write(recordKey(computerId) to null)

    internal suspend fun decline(computerId: Long) = write(declinedKey(computerId) to "yes")

    /** Remembers a public key that this phone gave up, in the form of a signers line, so that it never stays. */
    internal suspend fun retire(publicKey: String) = write("$RETIRED$publicKey" to "yes")

    internal suspend fun retired(): Set<String> =
        stored().keys.filter { it.startsWith(RETIRED) }.map { it.removePrefix(RETIRED) }.toSet()

    private suspend fun stored(): Map<String, String> = phoneState.entries(NAMESPACE).first().getOrNull().orEmpty()

    private suspend fun write(vararg changes: Pair<String, String?>) {
        phoneState.write(NAMESPACE, changes.toMap())
    }

    private companion object {
        const val NAMESPACE = "approvals"
        const val RECORD = "hook:"
        const val RETIRED = "retired:"

        fun recordKey(computerId: Long) = "$RECORD$computerId"

        fun declinedKey(computerId: Long) = "declined:$computerId"

        fun computerOf(key: String): Long? = key.takeIf { it.startsWith(RECORD) }
            ?.removePrefix(RECORD)
            ?.toLongOrNull()
    }
}

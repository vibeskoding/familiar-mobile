package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.CliVersion
import com.vibeskoding.familiar.core.computer.SHIPPED_RANGE
import com.vibeskoding.familiar.core.computer.VersionVerdict
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "computers.cli"
private const val PATH = "path."
private const val VERSION = "version."

/**
 * What the phone remembers about the command of each computer: the path the person typed (US-011.4) and the version the
 * last check-up read (US-012). Any package reads it from the phone's state.
 */
public class CliProfiles(private val store: PhoneState) {
    /** The path the person typed for [computerId], or `null` while the command is searched. */
    public fun chosenPath(computerId: Long): Flow<String?> = value(PATH + computerId)

    /** Stores the path to use for [computerId]; `null` or a blank one goes back to the search. */
    public suspend fun choose(computerId: Long, path: String?): Outcome<Unit, RepositoryError> =
        store.write(NAMESPACE, mapOf(PATH + computerId to path?.trim()?.ifEmpty { null }))

    /**
     * How the version of [computerId] stands to the tested range: what the last check-up read, and `null` before the
     * first one. Chat and cards are off for [VersionVerdict.BelowFloor] (US-012.2).
     */
    public fun verdict(computerId: Long): Flow<VersionVerdict?> =
        value(VERSION + computerId).map { text -> text?.let { SHIPPED_RANGE.verdict(CliVersion.of(it)) } }

    /** Keeps what `--version` printed. */
    public suspend fun remember(computerId: Long, versionText: String): Outcome<Unit, RepositoryError> =
        store.write(NAMESPACE, mapOf(VERSION + computerId to versionText))

    /** Removes what is kept of a computer that is gone (US-009.4). */
    public suspend fun forget(computerId: Long): Outcome<Unit, RepositoryError> =
        store.write(NAMESPACE, mapOf(PATH + computerId to null, VERSION + computerId to null))

    private fun value(key: String): Flow<String?> =
        store.entries(NAMESPACE).map { it.getOrNull()?.get(key) }.distinctUntilChanged()
}

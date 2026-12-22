package com.vibeskoding.familiar.host.repository

import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.flow.Flow

/** Why a repository call failed. Implementations map their storage exceptions to one of these at their boundary. */
public sealed interface RepositoryError {
    /** No value is stored under [key]. */
    public data class NotFound(val key: String) : RepositoryError

    /** Stored data could not be read back as a valid value. */
    public data class Corrupt(val reason: String) : RepositoryError

    /** The backing store is temporarily or permanently unavailable. */
    public data class Unavailable(val reason: String) : RepositoryError
}

/**
 * Read side of a repository (pattern: Repository). The interface is a port in `shared-host`; implementations live in
 * the data layer (`androidApp`).
 */
public interface ReadRepository<K : Any, V : Any> {
    /** The value stored under [key]. */
    public suspend fun find(key: K): Outcome<V, RepositoryError>

    /** Emits the value under [key] now and after every change; cold, one collector per call. */
    public fun observe(key: K): Flow<Outcome<V, RepositoryError>>
}

/** Read and write repository. */
public interface Repository<K : Any, V : Any> : ReadRepository<K, V> {
    /** Stores [value] under [key], replacing any previous value. */
    public suspend fun save(key: K, value: V): Outcome<Unit, RepositoryError>

    /** Removes the value under [key]; removing an absent key succeeds. */
    public suspend fun remove(key: K): Outcome<Unit, RepositoryError>
}

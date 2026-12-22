package com.vibeskoding.familiar.core.seed

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.Repository
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Seeded violation: a repository implementation outside the data layer (TE-121). */
public class SeededSessionRepository

/** Seeded violation: an implementation that is not named *Repository but implements the port, outside the data layer. */
public class SeededProfileStore : Repository<String, String> {
    override suspend fun find(key: String): Outcome<String, RepositoryError> = Outcome.Failure(RepositoryError.NotFound(key))

    override fun observe(key: String): Flow<Outcome<String, RepositoryError>> = emptyFlow()

    override suspend fun save(key: String, value: String): Outcome<Unit, RepositoryError> = Outcome.Success(Unit)

    override suspend fun remove(key: String): Outcome<Unit, RepositoryError> = Outcome.Success(Unit)
}

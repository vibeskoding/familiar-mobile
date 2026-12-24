package com.vibeskoding.familiar.app.data.store

import android.database.SQLException
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The one way to the open database for the repositories. [open] runs on the first use and on [io], because it reads the
 * file; a storage exception becomes a [RepositoryError] here and goes no further.
 */
internal class LocalStore(private val io: CoroutineDispatcher, open: () -> Outcome<FamiliarDatabase, RepositoryError>) {
    private val opened by lazy(open)

    /** Runs [work] on the database, off the main thread. */
    suspend fun <T> use(work: (FamiliarDatabase) -> T): Outcome<T, RepositoryError> = withContext(io) {
        try {
            opened.fold(onSuccess = { Outcome.Success(work(it)) }, onFailure = { Outcome.Failure(it) })
        } catch (failure: SQLException) {
            Outcome.Failure(RepositoryError.Unavailable(failure.javaClass.simpleName))
        }
    }
}

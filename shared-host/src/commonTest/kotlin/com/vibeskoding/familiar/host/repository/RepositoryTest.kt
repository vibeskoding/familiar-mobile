package com.vibeskoding.familiar.host.repository

import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RepositoryTest {
    /** Minimal in-memory implementation that pins the contract the interfaces describe. */
    private class MapRepository : Repository<String, Int> {
        private val values = mutableMapOf<String, Int>()

        override suspend fun find(key: String): Outcome<Int, RepositoryError> =
            values[key]?.let { Outcome.Success(it) } ?: Outcome.Failure(RepositoryError.NotFound(key))

        override fun observe(key: String): Flow<Outcome<Int, RepositoryError>> =
            flowOf(values[key]?.let { Outcome.Success(it) } ?: Outcome.Failure(RepositoryError.NotFound(key)))

        override suspend fun save(key: String, value: Int): Outcome<Unit, RepositoryError> {
            values[key] = value
            return Outcome.Success(Unit)
        }

        override suspend fun remove(key: String): Outcome<Unit, RepositoryError> {
            values.remove(key)
            return Outcome.Success(Unit)
        }
    }

    @Test
    fun findReportsNotFoundForAnAbsentKey() = runTest {
        assertEquals(Outcome.Failure(RepositoryError.NotFound("x")), MapRepository().find("x"))
    }

    @Test
    fun saveThenFindRoundTripsAndSaveReplaces() = runTest {
        val repository = MapRepository()
        repository.save("x", 1)
        repository.save("x", 2)
        assertEquals(Outcome.Success(2), repository.find("x"))
        assertEquals(Outcome.Success(2), repository.observe("x").first())
    }

    @Test
    fun removeSucceedsForAnAbsentKeyAndDeletesAPresentOne() = runTest {
        val repository = MapRepository()
        assertEquals(Outcome.Success(Unit), repository.remove("absent"))
        repository.save("x", 1)
        repository.remove("x")
        assertEquals(Outcome.Failure(RepositoryError.NotFound("x")), repository.find("x"))
    }
}

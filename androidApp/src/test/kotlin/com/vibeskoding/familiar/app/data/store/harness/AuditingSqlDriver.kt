package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** A statement the app ran, and whether a transaction was open when it ran. */
internal data class AuditedStatement(val sql: String, val inTransaction: Boolean)

/**
 * Wraps a driver and records every statement with its transaction state (gate TE-124: every multi-statement write runs
 * in one transaction). Use [atomicityViolations] after one store operation: two or more writes must all run inside a
 * single outermost transaction, or a crash between them leaves half of the change on disk.
 */
internal class AuditingSqlDriver(private val delegate: SqlDriver) : SqlDriver by delegate {
    private val recorded = mutableListOf<AuditedStatement>()
    private var transactionsBegun = 0

    /** Forgets what was recorded, to audit the next operation on its own. */
    fun reset() {
        recorded.clear()
        transactionsBegun = 0
    }

    val statements: List<AuditedStatement> get() = recorded.toList()

    /** What is wrong with the writes since the last [reset]; empty when they are atomic or there is at most one. */
    fun atomicityViolations(): List<String> {
        val writes = recorded.filter { WRITE.containsMatchIn(it.sql) }
        if (writes.size < 2) return emptyList()
        val outside = writes.filter { !it.inTransaction }.map {
            "write outside a transaction: ${it.sql.lineSequence().first()}"
        }
        val split = if (transactionsBegun > 1) {
            listOf(
                "${writes.size} writes split over $transactionsBegun transactions",
            )
        } else {
            emptyList()
        }
        return outside + split
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        recorded += AuditedStatement(sql.trim(), delegate.currentTransaction() != null)
        return delegate.execute(identifier, sql, parameters, binders)
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        recorded += AuditedStatement(sql.trim(), delegate.currentTransaction() != null)
        return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
    }

    override fun newTransaction(): QueryResult<Transacter.Transaction> {
        if (delegate.currentTransaction() == null) transactionsBegun++
        return delegate.newTransaction()
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) = delegate.addListener(
        *queryKeys,
        listener = listener,
    )

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) =
        delegate.removeListener(*queryKeys, listener = listener)

    private companion object {
        val WRITE = Regex("""^\s*(INSERT|UPDATE|DELETE|REPLACE)\b""", RegexOption.IGNORE_CASE)
    }
}

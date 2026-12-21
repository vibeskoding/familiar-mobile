package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.harness.AuditingSqlDriver
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import java.io.File
import java.lang.reflect.Modifier
import java.util.jar.JarFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Gate TE-124, "every multi-statement write runs in one transaction", without relying on anyone remembering to test
 * it: every public method of every store class (a class of this package that takes a [FamiliarDatabase]) is found by
 * reflection and must have an entry in [operations], and every entry runs through the auditing driver. A new store
 * method without an entry fails the first test; one whose writes escape a transaction fails the second.
 */
class StoreAuditCoverageTest {
    private val store = TestStore.inMemory()
    private val audit = AuditingSqlDriver(store.driver)
    private val database = StoreDatabase.create(audit)
    private val computerId = Fixtures.computer(store.database)

    @AfterTest
    fun close() = store.close()

    private val session = CachedSession("s", "t", SessionState.Working, "/f", 1)
    private val approval = ApprovalEntry(
        computerId,
        "s",
        "Bash",
        Fixtures.digest(),
        ApprovalOutcome(ApprovalDecision.Allowed, null, AuthMethod.Biometric),
        1,
    )
    private val event = HostEvent("e", "s", "approval", 1)

    /** One call of each store operation, with arguments that make it write as much as it can. */
    private val operations: Map<String, () -> Unit> = mapOf(
        "SessionCacheStore.replace" to { SessionCacheStore(database).replace(computerId, listOf(session, session), 1) },
        "SessionCacheStore.page" to { SessionCacheStore(database).page(computerId, null, 10) },
        "ApprovalLogStore.record" to { ApprovalLogStore(database).record(approval, maxEntries = 1) },
        "ApprovalLogStore.page" to { ApprovalLogStore(database).page(null, 10) },
        "ApprovalLogStore.clear" to { ApprovalLogStore(database).clear() },
        "HostEventStore.accept" to { HostEventStore(database).accept(computerId, listOf(event), 5, 1) },
        "HostEventStore.offset" to { HostEventStore(database).offset(computerId) },
        "CacheEraser.clearComputer" to { CacheEraser(database).clearComputer(computerId) },
        "CacheEraser.clearAll" to { CacheEraser(database).clearAll() },
        "StoreRetention.purgeExpiredBatch" to { StoreRetention(database).purgeExpiredBatch(Long.MAX_VALUE / 2, 10) },
    )

    /** The classes of the store package in the build output of the main code, a directory or a jar. */
    private fun storeClasses(): List<Class<*>> {
        val packagePath = StoreDatabase::class.java.packageName.replace('.', '/')
        val source = requireNotNull(StoreDatabase::class.java.protectionDomain?.codeSource) { "no code source" }
        val output = File(source.location.toURI())
        val entries = if (output.isDirectory) {
            output.resolve(packagePath).listFiles().orEmpty().map { "$packagePath/${it.name}" }
        } else {
            JarFile(output).use { jar -> jar.entries().toList().map { it.name } }
        }
        val prefix = "$packagePath/"
        return entries.filter { it.startsWith(prefix) && it.endsWith(".class") && '/' !in it.removePrefix(prefix) }
            .map { Class.forName(it.removeSuffix(".class").replace('/', '.')) }
            .filter { type ->
                type.declaredConstructors.any { it.parameterTypes.contentEquals(arrayOf(FamiliarDatabase::class.java)) }
            }
    }

    private fun publicOperations(type: Class<*>): List<String> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic && '$' !in it.name }
        .map { "${type.simpleName}.${it.name}" }

    @Test
    fun everyPublicStoreOperationHasAnAuditedEntry() {
        val found = storeClasses().flatMap(::publicOperations).toSet()
        assertEquals(
            emptySet(),
            found - operations.keys,
            "store operations that are not audited: add them to operations",
        )
        assertEquals(emptySet(), operations.keys - found, "audited entries without a store operation")
    }

    @Test
    fun everyAuditedOperationWritesAtomically() {
        operations.forEach { (name, run) ->
            audit.reset()
            run()
            assertEquals(emptyList(), audit.atomicityViolations(), name)
        }
    }
}

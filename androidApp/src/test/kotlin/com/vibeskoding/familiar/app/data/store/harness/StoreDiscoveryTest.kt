package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Probes of the discovery itself: the shapes of store that an earlier version of the coverage test could not see. */
class StoreDiscoveryTest {
    @Suppress("unused") // reason: a probe that reflection reads, never called
    private class WithExtraParameter(private val database: FamiliarDatabase, private val clock: Long) {
        fun write() = database.hashCode() + clock
    }

    @Suppress("unused") // reason: a probe that reflection reads, never called
    private class WithInternalFunction(private val database: FamiliarDatabase) {
        internal fun writeInternally() = database.hashCode()

        fun writePublicly() = database.hashCode()

        private fun hidden() = database.hashCode()
    }

    @Suppress("unused") // reason: a probe that reflection reads, never called
    private class BuiltOnTheDriver(private val driver: SqlDriver) {
        fun write() = driver.hashCode()
    }

    private data class HoldsTheDriver(val driver: SqlDriver)

    @Suppress("unused") // reason: a probe that reflection reads, never called
    private class NotAStore(private val number: Int) {
        fun ignored() = number
    }

    @Suppress("unused") // reason: a probe that reflection reads, never called
    private class WithDefaultArgument(private val database: FamiliarDatabase) {
        fun write(count: Int = 1) = database.hashCode() + count
    }

    @Test
    fun aStoreWithAnExtraConstructorParameterIsFound() {
        assertTrue(StoreDiscovery.isStore(WithExtraParameter::class.java))
        assertEquals(listOf("WithExtraParameter.write"), StoreDiscovery.operations(WithExtraParameter::class.java))
    }

    @Test
    fun anInternalFunctionIsFoundUnderItsSourceName() {
        val type = WithInternalFunction::class.java
        assertTrue(type.declaredMethods.any { '$' in it.name && it.name.startsWith("writeInternally") }, "mangled")
        assertEquals(
            listOf("WithInternalFunction.writeInternally", "WithInternalFunction.writePublicly"),
            StoreDiscovery.operations(type).sorted(),
        )
    }

    @Test
    fun aStoreBuiltOnTheDriverIsFound() {
        assertTrue(StoreDiscovery.isStore(BuiltOnTheDriver::class.java))
        assertEquals(listOf("BuiltOnTheDriver.write"), StoreDiscovery.operations(BuiltOnTheDriver::class.java))
    }

    @Test
    fun anExtensionFunctionOnTheDatabaseIsFoundThroughItsFileFacade() {
        val facade = Class.forName("com.vibeskoding.familiar.app.data.store.harness.StoreDiscoveryProbesKt")
        assertTrue(StoreDiscovery.isStore(facade))
        assertTrue("StoreDiscoveryProbesKt.probeExtensionWithTwoWrites" in StoreDiscovery.operations(facade))
    }

    @Test
    fun aDataClassThatOnlyHoldsTheDriverIsNotAStore() {
        assertFalse(StoreDiscovery.isStore(HoldsTheDriver::class.java))
    }

    @Test
    fun aClassWithoutTheDatabaseIsNotAStore() {
        assertFalse(StoreDiscovery.isStore(NotAStore::class.java))
    }

    @Test
    fun aTopLevelFunctionWithTheDatabaseAsAnyParameterIsFound() {
        val facade = Class.forName("com.vibeskoding.familiar.app.data.store.harness.StoreDiscoveryProbesKt")
        assertEquals(
            listOf(
                "StoreDiscoveryProbesKt.probeDatabaseAsSecondParameter",
                "StoreDiscoveryProbesKt.probeExtensionWithTwoWrites",
            ),
            StoreDiscovery.operations(facade).sorted(),
        )
    }

    @Test
    fun anObjectMethodThatTakesTheDatabaseIsFound() {
        assertTrue(StoreDiscovery.isStore(ProbeObjectStore::class.java))
        assertEquals(listOf("ProbeObjectStore.addTwo"), StoreDiscovery.operations(ProbeObjectStore::class.java))
    }

    @Test
    fun aDefaultArgumentIsNotAnotherOperation() {
        assertEquals(listOf("WithDefaultArgument.write"), StoreDiscovery.operations(WithDefaultArgument::class.java))
    }
}

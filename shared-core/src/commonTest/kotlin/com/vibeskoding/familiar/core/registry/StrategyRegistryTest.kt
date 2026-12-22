package com.vibeskoding.familiar.core.registry

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StrategyRegistryTest {
    private fun registry(vararg entries: Pair<String, String>): StrategyRegistry<String, String> {
        val result = StrategyRegistry.of("fallback", entries.asList())
        return assertNotNull(result.getOrNull())
    }

    @Test
    fun resolvesTheRegisteredStrategy() {
        assertEquals("markdown renderer", registry("text/markdown" to "markdown renderer").resolve("text/markdown"))
    }

    @Test
    fun resolvesTheFallbackForAnUnknownKey() {
        assertEquals("fallback", registry("a" to "A").resolve("b"))
    }

    @Test
    fun anEmptyRegistryAlwaysResolvesTheFallback() {
        val empty = registry()
        assertTrue(empty.keys.isEmpty())
        assertEquals("fallback", empty.resolve(""))
    }

    @Test
    fun keysAreCaseSensitiveAndUnicodeSafe() {
        val registry = registry("Text" to "upper", "text" to "lower", "\u00E9" to "e-acute")
        assertEquals("upper", registry.resolve("Text"))
        assertEquals("lower", registry.resolve("text"))
        assertEquals("e-acute", registry.resolve("\u00E9"))
        assertEquals("fallback", registry.resolve("e\u0301"))
    }

    @Test
    fun aDuplicateKeyIsATypedFailureNotAnOverride() {
        val result = StrategyRegistry.of("fallback", listOf("a" to "1", "b" to "2", "a" to "3"))
        assertEquals(RegistryError.DuplicateKey("a"), result.errorOrNull())
        assertTrue(result is Outcome.Failure)
    }

    @Test
    fun theKeySetIsBuiltOnceInRegistrationOrder() {
        val registry = registry("b" to "B", "a" to "A")
        assertEquals(listOf("b", "a"), registry.keys.toList())
        assertSame(registry.keys, registry.keys)
    }
}

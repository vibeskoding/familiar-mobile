package com.vibeskoding.familiar.core.registry

import com.vibeskoding.familiar.core.result.Outcome

/** Why a [StrategyRegistry] could not be built. */
public sealed interface RegistryError {
    /** Two strategies were registered for the same [key]. */
    public data class DuplicateKey(val key: String) : RegistryError
}

/**
 * Immutable registry that selects a strategy by key (pattern: Strategy chosen through a registry), for example a file
 * renderer by detected content type. Lookup is O(1) expected; the registry holds one reference per entry.
 */
public class StrategyRegistry<K : Any, S : Any> private constructor(
    private val strategies: Map<K, S>,
    private val fallback: S,
) {
    /** The keys that have a dedicated strategy: a copy made once, so a caller cannot change the registry through it. */
    public val keys: Set<K> = strategies.keys.toSet()

    /** The strategy for [key], or the fallback strategy when none is registered. */
    public fun resolve(key: K): S = strategies[key] ?: fallback

    public companion object {
        /** Builds a registry; a repeated key is a typed failure rather than a silent override. */
        public fun <K : Any, S : Any> of(
            fallback: S,
            entries: Iterable<Pair<K, S>>,
        ): Outcome<StrategyRegistry<K, S>, RegistryError> {
            val strategies = LinkedHashMap<K, S>()
            for ((key, strategy) in entries) {
                if (strategies.put(key, strategy) != null) {
                    return Outcome.Failure(RegistryError.DuplicateKey(key.toString()))
                }
            }
            return Outcome.Success(StrategyRegistry(strategies, fallback))
        }
    }
}

package com.vibeskoding.familiar.core.result

/**
 * Typed result of an operation that can fail in a known way (pattern: typed errors).
 *
 * [E] is a sealed error type of the caller's layer; exceptions are reserved for adapter boundaries and never travel
 * through this type. All combinators are O(1) time and space.
 */
public sealed interface Outcome<out T, out E : Any> {
    /** The operation succeeded with [value]. */
    public data class Success<out T>(val value: T) : Outcome<T, Nothing>

    /** The operation failed with the typed [error]. */
    public data class Failure<out E : Any>(val error: E) : Outcome<Nothing, E>
}

/** Applies [transform] to a success value and leaves a failure unchanged. */
public inline fun <T, E : Any, R> Outcome<T, E>.map(transform: (T) -> R): Outcome<R, E> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

/** Chains an operation that can itself fail; a failure short-circuits. */
public inline fun <T, E : Any, R> Outcome<T, E>.flatMap(transform: (T) -> Outcome<R, E>): Outcome<R, E> = when (this) {
    is Outcome.Success -> transform(value)
    is Outcome.Failure -> this
}

/** Converts the error type, for example when a failure crosses a layer boundary. */
public inline fun <T, E : Any, F : Any> Outcome<T, E>.mapError(transform: (E) -> F): Outcome<T, F> = when (this) {
    is Outcome.Success -> this
    is Outcome.Failure -> Outcome.Failure(transform(error))
}

/** Collapses both branches into one value. */
public inline fun <T, E : Any, R> Outcome<T, E>.fold(onSuccess: (T) -> R, onFailure: (E) -> R): R = when (this) {
    is Outcome.Success -> onSuccess(value)
    is Outcome.Failure -> onFailure(error)
}

/** The success value, or null for a failure. */
public fun <T, E : Any> Outcome<T, E>.getOrNull(): T? = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> null
}

/** The error, or null for a success. */
public fun <T, E : Any> Outcome<T, E>.errorOrNull(): E? = when (this) {
    is Outcome.Success -> null
    is Outcome.Failure -> error
}

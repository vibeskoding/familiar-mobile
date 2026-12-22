package com.vibeskoding.familiar.core.model

private const val UUID_LENGTH = 36
private val UUID_DASH_POSITIONS = setOf(8, 13, 18, 23)

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/**
 * True for a canonical conversation UUID in either case (8-4-4-4-12 ASCII hex digits, nothing around it); `null` is not
 * one. This is the shape the host's CLI accepts where it resumes by id, and it is stricter than [SessionId], which only
 * limits the alphabet. O(1): the length is fixed at 36.
 */
public fun isSessionUuid(candidate: String?): Boolean = candidate != null &&
    candidate.length == UUID_LENGTH &&
    candidate.indices.all { if (it in UUID_DASH_POSITIONS) candidate[it] == '-' else candidate[it].isHexDigit() }

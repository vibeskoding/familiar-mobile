package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.flow.Flow

/** Why there is no copy. */
public sealed interface CopyError {
    /** The file did not arrive whole. */
    public data class Unread(val cause: FileError) : CopyError

    /** The phone did not take it: no space, or the place is gone. */
    public data object Unwritten : CopyError
}

/** Copies of the computer's files on the phone, only at places the person picked in the picker of the system. */
public fun interface PhoneCopies {
    /** Writes [bytes] to [place]. A copy that fails or is cancelled leaves nothing behind. */
    public suspend fun write(place: String, bytes: Flow<Outcome<ByteArray, FileError>>): Outcome<Unit, CopyError>
}

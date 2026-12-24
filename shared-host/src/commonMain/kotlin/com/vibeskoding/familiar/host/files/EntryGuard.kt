package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.PathAccess
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap

/**
 * Proves that an entry is still the file the rules allowed. Somebody can put a link in place of a file or folder after
 * it was found, and the path would then lead to one that the rules refuse. SFTP opens a file by its path, so whoever
 * reads must ask after the bytes came too, and throw them away when the answer changed.
 */
internal class EntryGuard(private val files: RemoteFiles, private val rules: PathRules) {
    /** Fails with [FileError.Changed] when the path of [entry] leads elsewhere or its access is another one now. */
    suspend fun check(entry: ReadableEntry): Outcome<Unit, FileError> = files.resolve(entry.node.path).flatMap { real ->
        val allowed = if (entry.inProject) PathAccess.Allowed else PathAccess.Outside
        if (real == entry.node.path && rules.accessTo(real) == allowed) {
            Outcome.Success(Unit)
        } else {
            Outcome.Failure(FileError.Changed)
        }
    }
}

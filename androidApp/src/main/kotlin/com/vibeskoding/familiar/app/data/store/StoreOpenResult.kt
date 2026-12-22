package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.db.SqlDriver

/** The two ways opening the store ends; a failure of the file is a value, not an exception that crashes start-up. */
internal sealed interface StoreOpenResult {
    /** The store is open; the caller owns [driver] and closes it. */
    data class Opened(val driver: SqlDriver) : StoreOpenResult

    /**
     * The file was written by a newer build ([fileVersion] > [appVersion]) and is left exactly as it was: this build
     * cannot know the newer schema. The UI offers "Update Familiar" and, as an explicit choice,
     * [AndroidStoreDriver.reset], which warns that pinned host keys must be verified again.
     */
    data class StoreDowngradeDetected(val fileVersion: Long, val appVersion: Long) : StoreOpenResult
}

/** Decides from the two versions, before the file is opened for writing, whether this build may use it. */
internal object StoreVersionGuard {
    /** A newer file is a downgrade; an older, empty (0) or equal one is not. */
    fun check(fileVersion: Long, appVersion: Long): StoreOpenResult.StoreDowngradeDetected? =
        if (fileVersion > appVersion) StoreOpenResult.StoreDowngradeDetected(fileVersion, appVersion) else null
}

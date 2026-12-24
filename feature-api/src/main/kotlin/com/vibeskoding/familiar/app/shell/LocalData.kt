package com.vibeskoding.familiar.app.shell

/** The app's own data on this phone, as far as the gate needs to know it. */
interface LocalData {
    /** Whether a newer version of the app wrote the data; this version leaves such data untouched. */
    suspend fun isFromNewerVersion(): Boolean

    /** Deletes everything and makes an empty store; false when that failed and the data is as it was. */
    suspend fun deleteAll(): Boolean
}

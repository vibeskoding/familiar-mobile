package com.vibeskoding.familiar.app

import android.content.Context
import android.database.SQLException
import com.vibeskoding.familiar.app.data.store.AndroidStoreDriver
import com.vibeskoding.familiar.app.shell.LocalData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The database file as the gate before the app sees it; every read and the deletion run on [io]. */
internal class AndroidLocalData(private val context: Context, private val io: CoroutineDispatcher) : LocalData {
    override suspend fun isFromNewerVersion(): Boolean =
        withContext(io) { AndroidStoreDriver.isFromNewerBuild(context) }

    @Suppress("SwallowedException") // reason: the store rolled back, and the page tells the person to try again
    override suspend fun deleteAll(): Boolean = withContext(io) {
        try {
            AndroidStoreDriver.reset(context)
            true
        } catch (_: SQLException) {
            false
        }
    }
}

package com.vibeskoding.familiar.app.adapter.about

import android.content.res.AssetManager
import com.vibeskoding.familiar.app.presentation.about.LicenceText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder of the assets that the build fills with `NOTICE.md` and `legal/licenses` (`CopyLicences`). */
private const val FOLDER = "licenses"

/** Reads the licence texts that ship inside the app, the notice first. The files are part of the app, not user data. */
internal class ShippedLicences(
    private val assets: AssetManager,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun read(): List<LicenceText> = withContext(io) {
        assets.list(FOLDER).orEmpty().sortedWith(compareBy({ !it.startsWith("NOTICE.") }, { it })).map { name ->
            LicenceText(name, assets.open("$FOLDER/$name").bufferedReader().use { it.readLines() })
        }
    }
}

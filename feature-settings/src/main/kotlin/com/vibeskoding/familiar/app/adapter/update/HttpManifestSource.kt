package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.update.MAX_MANIFEST_CHARS
import com.vibeskoding.familiar.host.update.ManifestAnswer
import com.vibeskoding.familiar.host.update.ManifestSource
import java.io.IOException
import java.net.HttpURLConnection

/** Reads a manifest with one conditional GET. Every failure is "unavailable": the next daily check tries again. */
class HttpManifestSource(private val http: HttpClient) : ManifestSource {
    // reason: US-073.6, a check that fails is silent; the engine keeps the state it had
    @Suppress("SwallowedException")
    override suspend fun fetch(url: String, etag: String?): ManifestAnswer = try {
        http.get(url, etag?.let { mapOf("If-None-Match" to it) }.orEmpty(), ::answer)
    } catch (_: IOException) {
        ManifestAnswer.Unavailable
    }

    private fun answer(connection: HttpURLConnection): ManifestAnswer = when (connection.responseCode) {
        HttpURLConnection.HTTP_OK -> body(connection)
        HttpURLConnection.HTTP_NOT_MODIFIED -> ManifestAnswer.NotModified
        else -> ManifestAnswer.Unavailable
    }

    /** Never reads more than one byte past the limit, whatever length the server states. */
    private fun body(connection: HttpURLConnection): ManifestAnswer {
        val bytes = connection.inputStream.use { it.readNBytes(MAX_MANIFEST_CHARS + 1) }
        return if (bytes.size > MAX_MANIFEST_CHARS) {
            ManifestAnswer.Unavailable
        } else {
            ManifestAnswer.Body(bytes.decodeToString(), connection.getHeaderField("ETag"))
        }
    }
}

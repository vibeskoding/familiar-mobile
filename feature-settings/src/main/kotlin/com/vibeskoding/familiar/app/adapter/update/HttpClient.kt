package com.vibeskoding.familiar.app.adapter.update

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import java.net.HttpURLConnection
import java.net.URL

private const val CONNECT_TIMEOUT_MILLIS = 15_000
private const val READ_TIMEOUT_MILLIS = 30_000

/** The answer that carries only the bytes after the asked position. */
internal const val HTTP_RANGE_REFUSED = 416

/**
 * Plain GET requests of the platform. A redirect is followed within the same protocol only, so an `https` address never
 * ends at an `http` one. The only thing a server learns is [userAgent], the name and version of the app.
 */
class HttpClient(private val userAgent: String, private val io: CoroutineDispatcher) {
    /** Asks [url] and gives the open connection to [read]; the connection is closed in every case. */
    suspend fun <T> get(url: String, headers: Map<String, String>, read: (HttpURLConnection) -> T): T =
        runInterruptible(io) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
                connection.readTimeout = READ_TIMEOUT_MILLIS
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", userAgent)
                // The length and the position of a resumed download count the bytes of the file itself.
                connection.setRequestProperty("Accept-Encoding", "identity")
                headers.forEach(connection::setRequestProperty)
                read(connection)
            } finally {
                connection.disconnect()
            }
        }
}

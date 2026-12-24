package com.vibeskoding.familiar.app.adapter.update

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.net.InetAddress
import java.net.InetSocketAddress

/** A small web server inside the test process; it answers on the loopback address only. */
internal class UpdateTestServer(val io: CoroutineDispatcher = Dispatchers.IO) : AutoCloseable {
    /** Headers of every request, with lower-case names. */
    val requests = mutableListOf<Map<String, String>>()

    /** What the server does with the next requests. */
    var answer: (HttpExchange) -> Unit = { it.sendResponseHeaders(NOT_FOUND, -1) }

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            exchange.use {
                requests += it.requestHeaders.entries.associate { (name, values) -> name.lowercase() to values.first() }
                answer(it)
            }
        }
        start()
    }

    val url: String = "http://${server.address.hostString}:${server.address.port}/file"

    override fun close() = server.stop(0)

    companion object {
        const val OK = 200
        const val PARTIAL = 206
        const val NOT_MODIFIED = 304
        const val NOT_FOUND = 404
    }
}

/** Serves [bytes] with [etag], the asked part of it when the tag fits, and stops after [cutAfter] bytes. */
internal fun HttpExchange.serve(bytes: ByteArray, etag: String?, cutAfter: Int = bytes.size) {
    val from = requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
    val goesOn = from > 0 && requestHeaders.getFirst("If-Range") == etag
    val start = if (goesOn) from else 0
    etag?.let { responseHeaders.add("ETag", it) }
    if (goesOn) responseHeaders.add("Content-Range", "bytes $start-${bytes.size - 1}/${bytes.size}")
    val status = if (goesOn) UpdateTestServer.PARTIAL else UpdateTestServer.OK
    sendResponseHeaders(status, (bytes.size - start).toLong())
    responseBody.write(bytes, start, minOf(cutAfter, bytes.size - start))
    responseBody.flush()
}

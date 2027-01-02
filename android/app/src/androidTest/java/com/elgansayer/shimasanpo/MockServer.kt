package com.elgansayer.shimasanpo

import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** A one-request-at-a-time HTTP/1.1 server on the loopback address that records each request. */
class MockServer : AutoCloseable {
    class Request(val line: String, val headers: Map<String, String>, val body: String)

    private val socket = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    val base = "http://127.0.0.1:${socket.localPort}"
    val requests = CopyOnWriteArrayList<Request>()
    @Volatile var reply: String = "{}"
    /** What a request gets; [reply] unless a test says otherwise. */
    @Volatile var answer: (Request) -> ByteArray = { reply.toByteArray(Charsets.UTF_8) }

    init {
        thread(isDaemon = true, name = "mock-server") {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                client.use { c ->
                    val input = BufferedInputStream(c.getInputStream())
                    fun readLine(): String {
                        val out = StringBuilder()
                        while (true) {
                            val b = input.read()
                            if (b < 0 || b == '\n'.code) break
                            if (b != '\r'.code) out.append(b.toChar())
                        }
                        return out.toString()
                    }
                    val line = readLine()
                    val headers = generateSequence { readLine().takeIf { it.isNotEmpty() } }
                        .associate { it.substringBefore(":").trim().lowercase() to it.substringAfter(":").trim() }
                    val length = headers["content-length"]?.toIntOrNull() ?: 0
                    val body = ByteArray(length)
                    var read = 0
                    while (read < length) { val n = input.read(body, read, length - read); if (n < 0) break; read += n }
                    val request = Request(line, headers, body.toString(Charsets.UTF_8))
                    requests += request
                    val bytes = answer(request)
                    c.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            }
        }
    }

    override fun close() = socket.close()
}

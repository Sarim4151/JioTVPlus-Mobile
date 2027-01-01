package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.player.MediaHttpRequest
import com.sarim.jiotvplus.mobile.feature.player.UrlConnectionMediaHttpExecutor
import com.sarim.jiotvplus.mobile.feature.player.ValidatingHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Pure java.net.ServerSocket integration tests (compatible with Android's JVM
 * unit-test classpath without com.sun.net.httpserver) exercising the real
 * [UrlConnectionMediaHttpExecutor] over loopback TCP.
 */
class UrlConnectionMediaHttpExecutorTest {

    private lateinit var serverSocket: ServerSocket
    private val pool = Executors.newCachedThreadPool()
    @Volatile private var running = true
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        baseUrl = "http://127.0.0.1:${serverSocket.localPort}"
        pool.execute {
            while (running) {
                val client = try {
                    serverSocket.accept()
                } catch (_: IOException) {
                    break
                }
                pool.execute { handleClient(client) }
            }
        }
    }

    @After
    fun tearDown() {
        running = false
        runCatching { serverSocket.close() }
        pool.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 5_000
            val input = BufferedInputStream(s.getInputStream())
            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1]

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }
            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            val body = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val n = input.read(body, offset, contentLength - offset)
                if (n <= 0) break
                offset += n
            }

            val out = s.getOutputStream()
            when (path) {
                "/echo" -> {
                    val ua = headers["user-agent"].orEmpty()
                    val xTest = headers["x-test"].orEmpty()
                    val resp = "$method|$ua|$xTest|${String(body)}".toByteArray()
                    out.write(
                        (
                            "HTTP/1.1 200 OK\r\n" +
                                "X-Echo: ok\r\n" +
                                "Content-Length: ${resp.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray()
                    )
                    out.write(resp)
                }
                "/redirect" -> {
                    out.write(
                        (
                            "HTTP/1.1 302 Found\r\n" +
                                "Location: $baseUrl/target\r\n" +
                                "Content-Length: 0\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray()
                    )
                }
                "/range" -> {
                    val range = headers["range"]
                    val data = "0123456789".toByteArray()
                    if (range == "bytes=2-5") {
                        val slice = data.copyOfRange(2, 6)
                        out.write(
                            (
                                "HTTP/1.1 206 Partial Content\r\n" +
                                    "Content-Range: bytes 2-5/10\r\n" +
                                    "Content-Length: ${slice.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray()
                        )
                        out.write(slice)
                    } else {
                        out.write(
                            "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                .toByteArray()
                        )
                    }
                }
                else -> {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                }
            }
            out.flush()
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = input.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) break
            if (ch != '\r'.code) sb.append(ch.toChar())
        }
        return sb.toString()
    }

    @Test
    fun executor_sendsMethodHeadersAndPostBodyAndReadsResponse() {
        val response = UrlConnectionMediaHttpExecutor.execute(
            MediaHttpRequest(
                url = "$baseUrl/echo",
                method = "POST",
                headers = mapOf("User-Agent" to "StreamTest", "X-Test" to "abc"),
                body = "hello".toByteArray()
            )
        )
        try {
            assertEquals(200, response.statusCode)
            assertEquals("ok", response.firstHeader("X-Echo"))
            assertEquals("POST|StreamTest|abc|hello", String(response.bodyStream.readBytes()))
        } finally {
            response.closeAction()
        }
    }

    @Test
    fun executor_doesNotAutoFollowRedirects() {
        val response = UrlConnectionMediaHttpExecutor.execute(
            MediaHttpRequest(url = "$baseUrl/redirect")
        )
        try {
            assertEquals(302, response.statusCode)
            assertEquals("$baseUrl/target", response.firstHeader("Location"))
        } finally {
            response.closeAction()
        }
    }

    @Test
    fun executor_handlesByteRange206And416() {
        val ok = UrlConnectionMediaHttpExecutor.execute(
            MediaHttpRequest(url = "$baseUrl/range", headers = mapOf("Range" to "bytes=2-5"))
        )
        try {
            assertEquals(206, ok.statusCode)
            assertEquals("bytes 2-5/10", ok.firstHeader("Content-Range"))
            assertEquals("2345", String(ok.bodyStream.readBytes()))
        } finally {
            ok.closeAction()
        }

        val err = UrlConnectionMediaHttpExecutor.execute(
            MediaHttpRequest(url = "$baseUrl/range", headers = mapOf("Range" to "bytes=99-120"))
        )
        try {
            assertEquals(416, err.statusCode)
        } finally {
            err.closeAction()
        }
    }

    @Test
    fun validatingHttpClient_rejectsPlainHttpLocalServerByDefault() {
        var failed = false
        try {
            ValidatingHttpClient().open(MediaHttpRequest(url = "$baseUrl/echo"))
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
    }
}

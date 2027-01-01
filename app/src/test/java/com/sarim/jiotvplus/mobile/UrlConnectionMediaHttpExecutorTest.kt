package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.player.MediaHttpRequest
import com.sarim.jiotvplus.mobile.feature.player.UrlConnectionMediaHttpExecutor
import com.sarim.jiotvplus.mobile.feature.player.ValidatingHttpClient
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress

/**
 * Integration tests exercising the real [UrlConnectionMediaHttpExecutor]
 * against an ephemeral local JVM [HttpServer] on 127.0.0.1.
 */
class UrlConnectionMediaHttpExecutorTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        baseUrl = "http://127.0.0.1:$port"

        server.createContext("/echo") { ex ->
            val body = ex.requestBody.readBytes()
            val ua = ex.requestHeaders.getFirst("User-Agent").orEmpty()
            val xTest = ex.requestHeaders.getFirst("X-Test").orEmpty()
            val resp = "${ex.requestMethod}|$ua|$xTest|${String(body)}".toByteArray()
            ex.responseHeaders.add("X-Echo", "ok")
            ex.sendResponseHeaders(200, resp.size.toLong())
            ex.responseBody.use { it.write(resp) }
        }

        server.createContext("/redirect") { ex ->
            ex.responseHeaders.add("Location", "$baseUrl/target")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }

        server.createContext("/range") { ex ->
            val data = "0123456789".toByteArray()
            val range = ex.requestHeaders.getFirst("Range")
            if (range == "bytes=2-5") {
                val slice = data.copyOfRange(2, 6)
                ex.responseHeaders.add("Content-Range", "bytes 2-5/10")
                ex.sendResponseHeaders(206, slice.size.toLong())
                ex.responseBody.use { it.write(slice) }
            } else {
                ex.sendResponseHeaders(416, -1)
                ex.close()
            }
        }

        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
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
            val text = String(response.bodyStream.readBytes())
            assertEquals("POST|StreamTest|abc|hello", text)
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

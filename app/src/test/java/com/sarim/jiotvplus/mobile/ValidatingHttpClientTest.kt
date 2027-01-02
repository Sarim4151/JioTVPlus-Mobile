package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.player.MediaHttpExecutor
import com.sarim.jiotvplus.mobile.feature.player.MediaHttpRequest
import com.sarim.jiotvplus.mobile.feature.player.MediaHttpResponse
import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.ValidatingHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class ValidatingHttpClientTest {

    private val policy = PlaybackUrlPolicy(setOf("cdn-a.example.test", "cdn-b.example.test"))

    @Test
    fun crossHostHttpsRedirect_preservesSafeHeadersAndStripsSensitiveHeaders() {
        val seen = mutableListOf<MediaHttpRequest>()
        val client = ValidatingHttpClient(
            urlPolicy = policy,
            executor = MediaHttpExecutor { req ->
                seen += req
                if (req.url.startsWith("https://cdn-a.example.test/")) {
                    MediaHttpResponse(
                        statusCode = 302,
                        headers = mapOf("Location" to listOf("https://cdn-b.example.test/final.m3u8")),
                        bodyStream = ByteArrayInputStream(ByteArray(0)),
                        contentLength = 0L
                    )
                } else {
                    val data = "hello".toByteArray()
                    MediaHttpResponse(
                        statusCode = 200,
                        headers = mapOf("X-Ok" to listOf("1")),
                        bodyStream = ByteArrayInputStream(data),
                        contentLength = data.size.toLong()
                    )
                }
            }
        )

        val result = client.open(
            MediaHttpRequest(
                url = "https://cdn-a.example.test/start.m3u8",
                headers = mapOf(
                    "Authorization" to "Bearer secret",
                    "Cookie" to "sid=1",
                    "User-Agent" to "StreamMobile"
                )
            )
        )
        assertEquals("https://cdn-b.example.test/final.m3u8", result.finalUrl)
        assertEquals(2, seen.size)
        assertEquals("Bearer secret", seen[0].headers["Authorization"])
        assertNull(seen[1].headers["Authorization"])
        assertNull(seen[1].headers["Cookie"])
        assertEquals("StreamMobile", seen[1].headers["User-Agent"])
        assertEquals(5L, result.bytesRemaining)
        result.closeAction()
    }

    @Test
    fun redirect307PreservesPostBody_and302ConvertsToGet() {
        val body = "payload".toByteArray()
        val seen307 = mutableListOf<MediaHttpRequest>()
        ValidatingHttpClient(policy, executor = { req ->
            seen307 += req
            if (seen307.size == 1) {
                MediaHttpResponse(307, mapOf("Location" to listOf("/target")), ByteArrayInputStream(ByteArray(0)), 0L)
            } else {
                MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(ByteArray(0)), 0L)
            }
        }).open(MediaHttpRequest("https://cdn-a.example.test/post", method = "POST", body = body))

        assertEquals("POST", seen307[1].method)
        assertArrayEquals(body, seen307[1].body)

        val seen302 = mutableListOf<MediaHttpRequest>()
        ValidatingHttpClient(policy, executor = { req ->
            seen302 += req
            if (seen302.size == 1) {
                MediaHttpResponse(302, mapOf("Location" to listOf("/target")), ByteArrayInputStream(ByteArray(0)), 0L)
            } else {
                MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(ByteArray(0)), 0L)
            }
        }).open(MediaHttpRequest("https://cdn-a.example.test/post", method = "POST", body = body))

        assertEquals("GET", seen302[1].method)
        assertNull(seen302[1].body)
    }

    @Test(expected = IOException::class)
    fun unauthorizedCrossHostHttpsRedirect_isBlocked() {
        ValidatingHttpClient(policy, executor = {
            MediaHttpResponse(
                302,
                mapOf("Location" to listOf("https://evil.example.test/out.m3u8")),
                ByteArrayInputStream(ByteArray(0)),
                0L
            )
        }).open(MediaHttpRequest("https://cdn-a.example.test/start.m3u8"))
    }

    @Test(expected = IOException::class)
    fun redirectLoop_isBlocked() {
        ValidatingHttpClient(policy, executor = { req ->
            MediaHttpResponse(302, mapOf("Location" to listOf(req.url)), ByteArrayInputStream(ByteArray(0)), 0L)
        }).open(MediaHttpRequest("https://cdn-a.example.test/loop.m3u8"))
    }

    @Test(expected = IOException::class)
    fun malformedLocation_isBlocked() {
        ValidatingHttpClient(policy, executor = {
            MediaHttpResponse(302, mapOf("Location" to listOf("https://[bad-uri")), ByteArrayInputStream(ByteArray(0)), 0L)
        }).open(MediaHttpRequest("https://cdn-a.example.test/start.m3u8"))
    }

    @Test
    fun rangeRequests_validate206Skip200AndReject416OrMismatch() {
        var capturedRange: String? = null
        val partial = ValidatingHttpClient(policy, executor = { req ->
            capturedRange = req.headers["Range"]
            val slice = "4567".toByteArray()
            MediaHttpResponse(
                statusCode = 206,
                headers = mapOf("Content-Range" to listOf("bytes 4-7/10")),
                bodyStream = ByteArrayInputStream(slice),
                contentLength = slice.size.toLong()
            )
        }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 4L, length = 4L))
        assertEquals("bytes=4-7", capturedRange)
        assertEquals(4L, partial.bytesRemaining)
        partial.closeAction()

        val skipped = ValidatingHttpClient(policy, executor = {
            val full = "0123456789".toByteArray()
            MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(full), full.size.toLong())
        }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 4L, length = 3L))
        assertEquals(3L, skipped.bytesRemaining)
        val out = ByteArray(3)
        assertEquals(3, skipped.inputStream.read(out))
        assertEquals("456", String(out))
        skipped.closeAction()

        var threw416 = false
        try {
            ValidatingHttpClient(policy, executor = {
                MediaHttpResponse(416, emptyMap(), ByteArrayInputStream(ByteArray(0)), 0L)
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 99L))
        } catch (_: IOException) {
            threw416 = true
        }
        assertTrue(threw416)

        var threwMismatch = false
        try {
            ValidatingHttpClient(policy, executor = {
                MediaHttpResponse(
                    206,
                    mapOf("Content-Range" to listOf("bytes 0-3/10")),
                    ByteArrayInputStream("0123".toByteArray()),
                    4L
                )
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 4L, length = 4L))
        } catch (_: IOException) {
            threwMismatch = true
        }
        assertTrue(threwMismatch)
    }

    @Test(expected = IOException::class)
    fun defaultFailClosedClient_blocksAllHosts() {
        ValidatingHttpClient().open(MediaHttpRequest("https://api-jiotvplus.media.jio.com/live.m3u8"))
    }

    @Test
    fun range200Fallback_clampsToAvailableBytesAndRejectsOffsetPastEof() {
        val shortResp = ValidatingHttpClient(policy, executor = {
            val full = "012345".toByteArray()
            MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(full), full.size.toLong())
        }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 4L, length = 10L))
        assertEquals(2L, shortResp.bytesRemaining)
        assertEquals("45", String(shortResp.inputStream.readBytes()))
        shortResp.closeAction()

        var threwPastEof = false
        try {
            ValidatingHttpClient(policy, executor = {
                val full = "0123".toByteArray()
                MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(full), full.size.toLong())
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 10L))
        } catch (_: IOException) {
            threwPastEof = true
        }
        assertTrue(threwPastEof)
    }

    @Test
    fun range206_rejectsInconsistentTotalContentLengthAndOverflow() {
        val badCases = listOf(
            // end >= total
            MediaHttpResponse(206, mapOf("Content-Range" to listOf("bytes 0-10/10")), ByteArrayInputStream(ByteArray(11)), 11L),
            // Content-Length != span
            MediaHttpResponse(206, mapOf("Content-Range" to listOf("bytes 0-3/10")), ByteArrayInputStream(ByteArray(2)), 2L),
            // Long overflow on end
            MediaHttpResponse(206, mapOf("Content-Range" to listOf("bytes 0-99999999999999999999/*")), ByteArrayInputStream(ByteArray(0)), 0L)
        )
        badCases.forEach { resp ->
            var threw = false
            try {
                ValidatingHttpClient(policy, executor = { resp })
                    .open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 0L, length = 4L))
            } catch (_: IOException) {
                threw = true
            }
            assertTrue("Expected IOException for $resp", threw)
        }
    }

    @Test
    fun zeroLengthAndOverflowRangeRequest_handledSafely() {
        val empty = ValidatingHttpClient(policy, executor = {
            throw AssertionError("Network must not be called for length == 0")
        }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 0L, length = 0L))
        assertEquals(0L, empty.bytesRemaining)
        empty.closeAction()

        var threwOverflow = false
        try {
            ValidatingHttpClient(policy, executor = {
                MediaHttpResponse(200, emptyMap(), ByteArrayInputStream(ByteArray(0)), 0L)
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = Long.MAX_VALUE - 1L, length = 10L))
        } catch (_: IOException) {
            threwOverflow = true
        }
        assertTrue(threwOverflow)
    }

    @Test
    fun range200UnknownContentLength_returnsUnsetAndBoundsStream() {
        val result = ValidatingHttpClient(policy, executor = {
            MediaHttpResponse(200, emptyMap(), ByteArrayInputStream("0123456789".toByteArray()), -1L)
        }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 2L, length = 3L))
        assertEquals(MediaHttpRequest.LENGTH_UNSET, result.bytesRemaining)
        assertEquals("234", String(result.inputStream.readBytes()))
        result.closeAction()
    }

    @Test
    fun range206_rejectsEndBeyondRequestedEndAndClosesConnection() {
        var closed = false
        var threw = false
        try {
            ValidatingHttpClient(policy, executor = {
                MediaHttpResponse(
                    statusCode = 206,
                    headers = mapOf("Content-Range" to listOf("bytes 0-5/10")),
                    bodyStream = ByteArrayInputStream("012345".toByteArray()),
                    contentLength = 6L,
                    closeAction = { closed = true }
                )
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 0L, length = 4L))
        } catch (_: IOException) {
            threw = true
        }
        assertTrue(threw)
        assertTrue(closed)
    }

    @Test
    fun rejectedResponses_alwaysCloseUnderlyingResponse() {
        val statuses = listOf(416, 404, 500)
        statuses.forEach { code ->
            var closed = false
            var threw = false
            try {
                ValidatingHttpClient(policy, executor = {
                    MediaHttpResponse(code, emptyMap(), ByteArrayInputStream(ByteArray(0)), 0L, closeAction = { closed = true })
                }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4"))
            } catch (_: IOException) {
                threw = true
            }
            assertTrue("Expected IOException for HTTP $code", threw)
            assertTrue("Expected closeAction invoked for HTTP $code", closed)
        }

        var skipClosed = false
        var skipThrew = false
        try {
            ValidatingHttpClient(policy, executor = {
                MediaHttpResponse(200, emptyMap(), ByteArrayInputStream("01".toByteArray()), -1L, closeAction = { skipClosed = true })
            }).open(MediaHttpRequest("https://cdn-a.example.test/file.mp4", position = 10L))
        } catch (_: IOException) {
            skipThrew = true
        }
        assertTrue(skipThrew)
        assertTrue(skipClosed)
    }
}

package com.sarim.jiotvplus.mobile

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.MediaHttpExecutor
import com.sarim.jiotvplus.mobile.feature.player.MediaHttpResponse
import com.sarim.jiotvplus.mobile.feature.player.PlaybackRedirectValidator
import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.ValidatingHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.lang.reflect.Proxy

/**
 * Direct unit tests against the actual production
 * [Media3PlayerAdapter.RedirectValidatingHttpDataSource] implementation.
 */
class RedirectValidatingHttpDataSourceTest {

    private val policy = PlaybackUrlPolicy(setOf("cdn.example.test"))
    private val validator = PlaybackRedirectValidator(policy)

    private fun stubUri(raw: String): Uri = Proxy.newProxyInstance(
        Uri::class.java.classLoader,
        arrayOf(Uri::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "toString" -> raw
            "hashCode" -> raw.hashCode()
            "equals" -> false
            else -> null
        }
    } as Uri

    private class CountingTransferListener(
        private val throwOnStart: Boolean = false
    ) : TransferListener {
        var initCount = 0
        var startCount = 0
        var bytesCount = 0
        var endCount = 0

        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            initCount++
        }

        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            startCount++
            if (throwOnStart) {
                throw IllegalStateException("Simulated transferStarted failure")
            }
        }

        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            bytesCount += bytesTransferred
        }

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            endCount++
        }
    }

    @Test
    fun transferStartedThrowing_closesResponseOnceAndResetsState() {
        var closeCount = 0
        val payload = "abcdef".toByteArray()
        val client = ValidatingHttpClient(
            urlPolicy = policy,
            redirectValidator = validator,
            executor = MediaHttpExecutor {
                MediaHttpResponse(
                    statusCode = 200,
                    headers = mapOf("X-Test" to listOf("1")),
                    bodyStream = ByteArrayInputStream(payload),
                    contentLength = payload.size.toLong(),
                    closeAction = { closeCount++ }
                )
            }
        )
        val listener = CountingTransferListener(throwOnStart = true)
        val dataSource = Media3PlayerAdapter.RedirectValidatingHttpDataSource(policy, validator, client)
        dataSource.addTransferListener(listener)

        val spec = DataSpec.Builder().setUri(stubUri("https://cdn.example.test/live.m3u8")).build()
        var threw = false
        try {
            dataSource.open(spec)
        } catch (_: IllegalStateException) {
            threw = true
        }

        assertTrue(threw)
        assertEquals(1, listener.initCount)
        assertEquals(1, listener.startCount)
        assertEquals(1, closeCount)
        assertNull(dataSource.uri)
        assertTrue(dataSource.responseHeaders.isEmpty())
        assertEquals(C.RESULT_END_OF_INPUT, dataSource.read(ByteArray(4), 0, 4))

        // Subsequent close must not double-close or emit transferEnded for failed open.
        dataSource.close()
        assertEquals(1, closeCount)
        assertEquals(0, listener.endCount)
    }

    @Test
    fun throwingCloseAction_stillResetsInternalStateAndEmitsTransferEndedOnce() {
        var closeCount = 0
        val payload = "hello".toByteArray()
        val client = ValidatingHttpClient(
            urlPolicy = policy,
            redirectValidator = validator,
            executor = MediaHttpExecutor {
                MediaHttpResponse(
                    statusCode = 200,
                    headers = mapOf("X-Data" to listOf("yes")),
                    bodyStream = ByteArrayInputStream(payload),
                    contentLength = payload.size.toLong(),
                    closeAction = {
                        closeCount++
                        throw IOException("Simulated close failure")
                    }
                )
            }
        )
        val listener = CountingTransferListener()
        val dataSource = Media3PlayerAdapter.RedirectValidatingHttpDataSource(policy, validator, client)
        dataSource.addTransferListener(listener)

        val spec = DataSpec.Builder().setUri(stubUri("https://cdn.example.test/stream.m3u8")).build()
        assertEquals(5L, dataSource.open(spec))
        assertEquals(listOf("yes"), dataSource.responseHeaders["X-Data"])

        val buf = ByteArray(5)
        assertEquals(5, dataSource.read(buf, 0, 5))
        assertEquals("hello", String(buf))
        assertEquals(5, listener.bytesCount)

        dataSource.close()
        assertEquals(1, closeCount)
        assertEquals(1, listener.endCount)
        assertNull(dataSource.uri)
        assertTrue(dataSource.responseHeaders.isEmpty())
        assertEquals(C.RESULT_END_OF_INPUT, dataSource.read(ByteArray(4), 0, 4))

        // Repeated close must be idempotent with no extra callbacks.
        dataSource.close()
        assertEquals(1, closeCount)
        assertEquals(1, listener.endCount)
    }

    @Test
    fun failedHttpOpen_leavesNoStaleStateAndNoTransferEnd() {
        var closeCount = 0
        val client = ValidatingHttpClient(
            urlPolicy = policy,
            redirectValidator = validator,
            executor = MediaHttpExecutor {
                MediaHttpResponse(
                    statusCode = 403,
                    headers = mapOf("X-Err" to listOf("denied")),
                    bodyStream = ByteArrayInputStream(ByteArray(0)),
                    contentLength = 0L,
                    closeAction = { closeCount++ }
                )
            }
        )
        val listener = CountingTransferListener()
        val dataSource = Media3PlayerAdapter.RedirectValidatingHttpDataSource(policy, validator, client)
        dataSource.addTransferListener(listener)

        var threw = false
        try {
            dataSource.open(DataSpec.Builder().setUri(stubUri("https://cdn.example.test/denied.m3u8")).build())
        } catch (_: IOException) {
            threw = true
        }

        assertTrue(threw)
        assertEquals(1, closeCount)
        assertEquals(0, listener.startCount)
        assertEquals(0, listener.endCount)
        assertNull(dataSource.uri)
        assertTrue(dataSource.responseHeaders.isEmpty())
        assertEquals(C.RESULT_END_OF_INPUT, dataSource.read(ByteArray(4), 0, 4))

        dataSource.close()
        assertEquals(1, closeCount)
        assertEquals(0, listener.endCount)
    }
}

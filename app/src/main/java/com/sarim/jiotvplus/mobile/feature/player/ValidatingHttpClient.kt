package com.sarim.jiotvplus.mobile.feature.player

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

data class MediaHttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val position: Long = 0L,
    val length: Long = LENGTH_UNSET,
    val body: ByteArray? = null
) {
    companion object {
        const val LENGTH_UNSET = -1L
    }
}

data class MediaHttpResponse(
    val statusCode: Int,
    val headers: Map<String, List<String>>,
    val bodyStream: InputStream,
    val contentLength: Long,
    val closeAction: () -> Unit = {}
) {
    fun firstHeader(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()
}

data class ValidatedOpenResult(
    val finalUrl: String,
    val responseHeaders: Map<String, List<String>>,
    val inputStream: InputStream,
    val bytesRemaining: Long,
    val closeAction: () -> Unit
)

fun interface MediaHttpExecutor {
    fun execute(request: MediaHttpRequest): MediaHttpResponse
}

/**
 * Pure JVM-testable HTTP redirect, range, and header handler.
 *
 * Security & correctness invariants:
 * - Validates initial URL and EVERY redirect hop (including HTTPS-to-HTTPS cross-host).
 * - Strips Authorization/Cookie/Proxy-Authorization on cross-origin redirects.
 * - Preserves method/body on 307/308; switches to GET without body on 301/302/303.
 * - Validates HTTP 206 Content-Range start, end, total length, Content-Length
 *   consistency, and signed-Long overflow bounds.
 * - Handles HTTP 200 fallback when Range is ignored, skipping leading bytes and
 *   never reporting more bytes than are actually available.
 */
class ValidatingHttpClient(
    private val urlPolicy: PlaybackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED,
    private val redirectValidator: PlaybackRedirectValidator = PlaybackRedirectValidator(urlPolicy),
    private val executor: MediaHttpExecutor = UrlConnectionMediaHttpExecutor
) {
    fun open(initial: MediaHttpRequest): ValidatedOpenResult {
        if (initial.position < 0L) {
            throw IOException("Invalid negative range position ${initial.position}")
        }
        if (initial.length != MediaHttpRequest.LENGTH_UNSET && initial.length < 0L) {
            throw IOException("Invalid negative range length ${initial.length}")
        }

        val initialCheck = urlPolicy.validate(initial.url)
        if (initialCheck !is UrlValidationResult.Allowed) {
            throw IOException("Blocked media request outside authorized host policy")
        }

        if (initial.length == 0L) {
            return ValidatedOpenResult(
                finalUrl = initialCheck.normalizedUrl,
                responseHeaders = emptyMap(),
                inputStream = ByteArrayInputStream(ByteArray(0)),
                bytesRemaining = 0L,
                closeAction = {}
            )
        }

        var currentUrl = initialCheck.normalizedUrl
        var currentMethod = initial.method.uppercase(Locale.ROOT)
        var currentBody = initial.body
        val currentHeaders = initial.headers
            .filterKeys { it.isNotBlank() && !it.equals("Range", ignoreCase = true) }
            .toMutableMap()

        buildRangeHeader(initial.position, initial.length)?.let { rangeHeader ->
            currentHeaders["Range"] = rangeHeader
        }

        val visited = mutableSetOf<String>()
        var redirects = 0

        while (true) {
            visited.add(currentUrl)
            val response = executor.execute(
                MediaHttpRequest(
                    url = currentUrl,
                    method = currentMethod,
                    headers = currentHeaders.toMap(),
                    position = initial.position,
                    length = initial.length,
                    body = currentBody
                )
            )
            val code = response.statusCode
            if (code in REDIRECT_CODES) {
                val location = response.firstHeader("Location")
                response.closeAction()
                val hop = redirectValidator.validateHop(currentUrl, location, visited, redirects)
                if (hop !is RedirectValidationResult.Allowed) {
                    val reason = (hop as RedirectValidationResult.Rejected).reason
                    throw IOException("Blocked media redirect ($reason)")
                }
                if (!sameOrigin(currentUrl, hop.resolvedUrl)) {
                    stripSensitiveHeaders(currentHeaders)
                }
                if (code !in PRESERVE_METHOD_REDIRECTS && currentMethod != "GET" && currentMethod != "HEAD") {
                    currentMethod = "GET"
                    currentBody = null
                    currentHeaders.keys.removeAll { it.equals("Content-Length", ignoreCase = true) }
                    currentHeaders.keys.removeAll { it.equals("Content-Type", ignoreCase = true) }
                }
                currentUrl = hop.resolvedUrl
                redirects++
                continue
            }

            if (code == HTTP_RANGE_NOT_SATISFIABLE) {
                response.closeAction()
                throw IOException("Requested byte range not satisfiable (HTTP 416)")
            }
            if (code !in 200..299) {
                response.closeAction()
                throw IOException("Unexpected HTTP status $code")
            }

            val bytesRemaining = resolveRangeAndStream(
                statusCode = code,
                requestedPosition = initial.position,
                requestedLength = initial.length,
                response = response
            )

            return ValidatedOpenResult(
                finalUrl = currentUrl,
                responseHeaders = response.headers,
                inputStream = response.bodyStream,
                bytesRemaining = bytesRemaining,
                closeAction = response.closeAction
            )
        }
    }

    private fun buildRangeHeader(position: Long, length: Long): String? {
        if (position == 0L && length == MediaHttpRequest.LENGTH_UNSET) return null
        if (length == MediaHttpRequest.LENGTH_UNSET) return "bytes=$position-"
        val spanMinusOne = length - 1L
        if (position > Long.MAX_VALUE - spanMinusOne) {
            throw IOException("Range end overflows 64-bit signed integer")
        }
        return "bytes=$position-${position + spanMinusOne}"
    }

    private fun resolveRangeAndStream(
        statusCode: Int,
        requestedPosition: Long,
        requestedLength: Long,
        response: MediaHttpResponse
    ): Long {
        if (statusCode == HTTP_PARTIAL_CONTENT) {
            val contentRange = response.firstHeader("Content-Range")
            val match = contentRange?.let { CONTENT_RANGE_PATTERN.matchEntire(it.trim()) }
                ?: run {
                    response.closeAction()
                    throw IOException("Missing or invalid Content-Range header on HTTP 206")
                }
            val start = match.groupValues[1].toLongOrNull()
                ?: run {
                    response.closeAction()
                    throw IOException("Content-Range start overflows Long: $contentRange")
                }
            val end = match.groupValues[2].toLongOrNull()
                ?: run {
                    response.closeAction()
                    throw IOException("Content-Range end overflows Long: $contentRange")
                }
            val totalToken = match.groupValues[3]
            if (start != requestedPosition || end < start) {
                response.closeAction()
                throw IOException("Unexpected Content-Range $contentRange for offset $requestedPosition")
            }
            val spanMinusOne = end - start
            if (spanMinusOne == Long.MAX_VALUE) {
                response.closeAction()
                throw IOException("Content-Range span overflows Long: $contentRange")
            }
            val available = spanMinusOne + 1L

            if (totalToken != "*") {
                val total = totalToken.toLongOrNull()
                    ?: run {
                        response.closeAction()
                        throw IOException("Content-Range total overflows Long: $contentRange")
                    }
                if (total <= 0L || end >= total || start >= total) {
                    response.closeAction()
                    throw IOException("Inconsistent Content-Range total length: $contentRange")
                }
            }

            if (response.contentLength >= 0L && response.contentLength != available) {
                response.closeAction()
                throw IOException("Content-Length ${response.contentLength} mismatches Content-Range span $available")
            }

            return if (requestedLength != MediaHttpRequest.LENGTH_UNSET) {
                minOf(requestedLength, available)
            } else available
        }

        // HTTP 200 (or other 2xx) fallback when the server ignores the Range header.
        if (response.contentLength >= 0L) {
            if (requestedPosition > response.contentLength) {
                response.closeAction()
                throw IOException("Requested offset $requestedPosition exceeds Content-Length ${response.contentLength}")
            }
        }

        if (requestedPosition > 0L) {
            var remainingToSkip = requestedPosition
            val buffer = ByteArray(SKIP_BUFFER_SIZE)
            while (remainingToSkip > 0L) {
                val read = response.bodyStream.read(buffer, 0, minOf(remainingToSkip, buffer.size.toLong()).toInt())
                if (read == -1) {
                    response.closeAction()
                    throw IOException("Unexpected EOF while skipping to offset $requestedPosition")
                }
                remainingToSkip -= read
            }
        }

        if (response.contentLength >= 0L) {
            val available = response.contentLength - requestedPosition
            return if (requestedLength != MediaHttpRequest.LENGTH_UNSET) {
                minOf(requestedLength, available)
            } else available
        }

        // Unknown Content-Length: never invent a remaining count.
        return requestedLength
    }

    private fun sameOrigin(a: String, b: String): Boolean {
        val ua = URI(a)
        val ub = URI(b)
        val pa = if (ua.port == -1) 443 else ua.port
        val pb = if (ub.port == -1) 443 else ub.port
        return ua.scheme.equals(ub.scheme, ignoreCase = true) &&
            ua.host.equals(ub.host, ignoreCase = true) &&
            pa == pb
    }

    private fun stripSensitiveHeaders(headers: MutableMap<String, String>) {
        headers.keys.removeAll { key ->
            SENSITIVE_CROSS_ORIGIN_HEADERS.any { it.equals(key, ignoreCase = true) }
        }
    }

    companion object {
        private const val HTTP_PARTIAL_CONTENT = 206
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416
        private const val SKIP_BUFFER_SIZE = 4096
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val PRESERVE_METHOD_REDIRECTS = setOf(307, 308)
        private val SENSITIVE_CROSS_ORIGIN_HEADERS = setOf("Authorization", "Cookie", "Proxy-Authorization")
        private val CONTENT_RANGE_PATTERN = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)$", RegexOption.IGNORE_CASE)
    }
}

object UrlConnectionMediaHttpExecutor : MediaHttpExecutor {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    override fun execute(request: MediaHttpRequest): MediaHttpResponse {
        val conn = (URL(request.url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = request.method
            request.headers.forEach { (k, v) -> setRequestProperty(k, v) }
            val payload = request.body
            if (payload != null && payload.isNotEmpty() && request.method == "POST") {
                doOutput = true
                setFixedLengthStreamingMode(payload.size)
                outputStream.use { it.write(payload) }
            }
        }
        val code = conn.responseCode
        val stream = runCatching {
            if (code in 200..299) conn.inputStream else (conn.errorStream ?: ByteArrayInputStream(ByteArray(0)))
        }.getOrElse { ByteArrayInputStream(ByteArray(0)) }

        return MediaHttpResponse(
            statusCode = code,
            headers = conn.headerFields?.filterKeys { it != null } ?: emptyMap(),
            bodyStream = stream,
            contentLength = conn.contentLengthLong,
            closeAction = {
                runCatching { stream.close() }
                conn.disconnect()
            }
        )
    }
}

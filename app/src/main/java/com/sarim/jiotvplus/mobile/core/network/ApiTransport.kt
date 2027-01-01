package com.sarim.jiotvplus.mobile.core.network

/**
 * Transport-independent HTTP contract so repositories remain decoupled from
 * OkHttp, Ktor, or any specific backend authorization layer.
 */
data class ApiRequest(
    val method: HttpMethod,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null
)

enum class HttpMethod {
    GET,
    POST,
    PUT,
    DELETE
}

data class ApiResponse(
    val statusCode: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap()
)

sealed interface ApiError {
    data object NotConfigured : ApiError
    data object DisallowedHost : ApiError
    data object Unauthorized : ApiError
    data object Forbidden : ApiError
    data object RateLimited : ApiError
    data object NetworkUnavailable : ApiError
    data class HttpFailure(val statusCode: Int, val message: String?) : ApiError
    data class ParseFailure(val message: String) : ApiError
    data class Unknown(val message: String?) : ApiError
}

sealed interface NetworkResult<out T> {
    data class Success<T>(val value: T) : NetworkResult<T>
    data class Failure(val error: ApiError) : NetworkResult<Nothing>
}

interface ApiTransport {
    suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse>
}

/**
 * Enforces HTTPS-only requests and rejects unapproved hosts.
 * No endpoints are called until explicitly authorized and configured.
 */
object HostPolicy {
    private val allowedHostPattern =
        Regex("^https://[a-z0-9.-]+\\.(media\\.jio\\.com|jiomedia\\.net|cdn\\.jio\\.com)(/.*)?$")

    fun isAllowedHttpsUrl(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        return allowedHostPattern.matches(url)
    }

    fun isSafeDisplayImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("https://") && !url.contains(" ")
    }
}

/**
 * Default transport shipped while independent-client backend authorization
 * remains unverified. Always fails honestly instead of fabricating responses.
 */
class UnconfiguredApiTransport : ApiTransport {
    override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> {
        if (!HostPolicy.isAllowedHttpsUrl(request.url)) {
            return NetworkResult.Failure(ApiError.DisallowedHost)
        }
        return NetworkResult.Failure(ApiError.NotConfigured)
    }
}

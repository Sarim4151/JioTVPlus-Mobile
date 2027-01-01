package com.sarim.jiotvplus.mobile.feature.auth

import com.sarim.jiotvplus.mobile.core.network.ApiError
import com.sarim.jiotvplus.mobile.core.network.ApiRequest
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.HttpMethod
import com.sarim.jiotvplus.mobile.core.network.NetworkResult
import com.sarim.jiotvplus.mobile.core.storage.TokenStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Legitimate authentication lifecycle manager.
 * - Never fabricates login success or bypasses App Check / Play Integrity.
 * - Never exposes raw access/refresh tokens to UI state.
 * - Returns honest failure states when no authorized auth endpoint is configured.
 */
class DefaultAuthRepository(
    private val transport: ApiTransport,
    private val tokenStore: TokenStore,
    private val authBaseUrl: String? = null,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AuthRepository {

    override suspend fun currentState(): AuthState {
        val session = tokenStore.readSession() ?: return AuthState.SignedOut
        val expiry = session.expiresAtEpochMillis
        if (expiry != null && clock() >= expiry) {
            return AuthState.RecoverableFailure(AuthFailure.SESSION_EXPIRED)
        }
        return AuthState.SignedIn(displayLabel = session.displayLabel)
    }

    override suspend fun requestOtp(phoneNumber: String): OtpRequestResult {
        val digits = normalizePhone(phoneNumber)
            ?: return OtpRequestResult.Rejected(AuthFailure.INVALID_INPUT)
        val url = resolveUrl("/otp/send")
            ?: return OtpRequestResult.Rejected(AuthFailure.SERVICE_UNAVAILABLE)

        val payload = buildJsonObject { put("phoneNumber", digits) }.toString()
        return when (val res = transport.execute(ApiRequest(HttpMethod.POST, url, body = payload))) {
            is NetworkResult.Success -> OtpRequestResult.Sent(maskPhone(digits))
            is NetworkResult.Failure -> OtpRequestResult.Rejected(mapError(res.error))
        }
    }

    override suspend fun verifyOtp(phoneNumber: String, otp: String): OtpVerificationResult {
        val digits = normalizePhone(phoneNumber)
            ?: return OtpVerificationResult.Rejected(AuthFailure.INVALID_INPUT)
        val cleanOtp = otp.trim()
        if (cleanOtp.length !in 4..8 || !cleanOtp.all { it.isDigit() }) {
            return OtpVerificationResult.Rejected(AuthFailure.INVALID_INPUT)
        }
        val url = resolveUrl("/otp/verify")
            ?: return OtpVerificationResult.Rejected(AuthFailure.SERVICE_UNAVAILABLE)

        val payload = buildJsonObject {
            put("phoneNumber", digits)
            put("otp", cleanOtp)
        }.toString()

        return when (val res = transport.execute(ApiRequest(HttpMethod.POST, url, body = payload))) {
            is NetworkResult.Success -> {
                val parsed = parseDisplayLabel(res.value.body)
                if (parsed == null) {
                    OtpVerificationResult.Rejected(AuthFailure.UNKNOWN)
                } else {
                    OtpVerificationResult.Authenticated(parsed)
                }
            }
            is NetworkResult.Failure -> OtpVerificationResult.Rejected(mapError(res.error))
        }
    }

    override suspend fun refreshSession(): AuthState {
        val session = tokenStore.readSession() ?: return AuthState.SignedOut
        if (session.refreshToken.isNullOrBlank()) {
            tokenStore.clearSession()
            return AuthState.RecoverableFailure(AuthFailure.SESSION_EXPIRED)
        }
        val url = resolveUrl("/token/refresh")
            ?: return AuthState.RecoverableFailure(AuthFailure.SERVICE_UNAVAILABLE)
        return when (val res = transport.execute(ApiRequest(HttpMethod.POST, url))) {
            is NetworkResult.Success -> AuthState.SignedIn(session.displayLabel)
            is NetworkResult.Failure -> {
                if (res.error == ApiError.Unauthorized) {
                    tokenStore.clearSession()
                    AuthState.RecoverableFailure(AuthFailure.SESSION_EXPIRED)
                } else {
                    AuthState.RecoverableFailure(mapError(res.error))
                }
            }
        }
    }

    override suspend fun signOut() {
        tokenStore.clearSession()
    }

    fun normalizePhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> digits
            digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
            else -> null
        }
    }

    fun maskPhone(digits: String): String {
        val tail = digits.takeLast(4)
        return "••••••$tail"
    }

    private fun resolveUrl(path: String): String? {
        val base = authBaseUrl?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return null
        return base + path
    }

    private fun parseDisplayLabel(body: String): String? = runCatching {
        Json.parseToJsonElement(body).jsonObject["displayLabel"]?.jsonPrimitive?.content
    }.getOrNull()

    private fun mapError(error: ApiError): AuthFailure = when (error) {
        ApiError.Unauthorized -> AuthFailure.INVALID_OR_EXPIRED_OTP
        ApiError.RateLimited -> AuthFailure.RATE_LIMITED
        ApiError.NetworkUnavailable -> AuthFailure.NETWORK_UNAVAILABLE
        ApiError.Forbidden -> AuthFailure.UNSUPPORTED_DEVICE
        ApiError.NotConfigured,
        ApiError.DisallowedHost,
        is ApiError.HttpFailure -> AuthFailure.SERVICE_UNAVAILABLE
        is ApiError.ParseFailure,
        is ApiError.Unknown -> AuthFailure.UNKNOWN
    }
}

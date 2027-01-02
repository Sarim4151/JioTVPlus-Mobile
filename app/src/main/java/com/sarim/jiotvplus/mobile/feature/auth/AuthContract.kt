package com.sarim.jiotvplus.mobile.feature.auth

/**
 * UI-safe authentication state. Session credentials stay inside the data layer
 * and must never be exposed through Compose state or diagnostics.
 */
sealed interface AuthState {
    data object SignedOut : AuthState
    data class OtpRequested(val maskedDestination: String) : AuthState
    data object VerifyingOtp : AuthState
    data class SignedIn(val displayLabel: String?) : AuthState
    data object RefreshingSession : AuthState
    data class RecoverableFailure(val reason: AuthFailure) : AuthState
}

enum class AuthFailure {
    INVALID_INPUT,
    INVALID_OR_EXPIRED_OTP,
    RATE_LIMITED,
    NETWORK_UNAVAILABLE,
    SERVICE_UNAVAILABLE,
    SESSION_EXPIRED,
    UNSUPPORTED_DEVICE,
    UNKNOWN
}

sealed interface OtpRequestResult {
    data class Sent(val maskedDestination: String) : OtpRequestResult
    data class Rejected(val reason: AuthFailure) : OtpRequestResult
}

sealed interface OtpVerificationResult {
    data class Authenticated(val displayLabel: String?) : OtpVerificationResult
    data class Rejected(val reason: AuthFailure) : OtpVerificationResult
}

/**
 * Implementations own the secure session lifecycle. Do not return access or
 * refresh tokens from this interface.
 */
interface AuthRepository {
    suspend fun currentState(): AuthState
    suspend fun requestOtp(phoneNumber: String): OtpRequestResult
    suspend fun verifyOtp(phoneNumber: String, otp: String): OtpVerificationResult
    suspend fun refreshSession(): AuthState
    suspend fun signOut()
}

package com.sarim.jiotvplus.mobile.feature.player

enum class MediaKind {
    PROGRESSIVE,
    HLS,
    DASH,
    UNKNOWN
}

enum class PlaybackDenial {
    AUTHENTICATION_REQUIRED,
    SUBSCRIPTION_REQUIRED,
    CONTENT_RESTRICTED,
    DEVICE_UNSUPPORTED,
    DRM_UNSUPPORTED,
    NOT_AVAILABLE,
    SERVICE_FAILURE
}

/**
 * Deliberately contains no manifest URL, licence URL, headers, or tokens.
 * Those details must remain in a secure playback data-source/player boundary
 * after the authorized response format and DRM flow have been verified.
 */
data class PlaybackAuthorization(
    val contentId: String,
    val mediaKind: MediaKind,
    val requiresDrm: Boolean,
    val expiresAtEpochMillis: Long?
)

sealed interface PlaybackAuthorizationResult {
    data class Authorized(val authorization: PlaybackAuthorization) : PlaybackAuthorizationResult
    data class Denied(val reason: PlaybackDenial) : PlaybackAuthorizationResult
}

interface PlaybackRepository {
    suspend fun authorize(contentId: String): PlaybackAuthorizationResult
}

/** UI-facing player state; never include URLs or credential-bearing headers. */
sealed interface PlayerState {
    data object Idle : PlayerState
    data object Authorizing : PlayerState
    data object Preparing : PlayerState
    data object Buffering : PlayerState
    data object Playing : PlayerState
    data object Paused : PlayerState
    data object Ended : PlayerState
    data class Failed(val reason: PlayerFailure) : PlayerState
}

enum class PlayerFailure {
    NETWORK,
    DECODER,
    DRM,
    ENTITLEMENT,
    UNSUPPORTED_FORMAT,
    UNKNOWN
}

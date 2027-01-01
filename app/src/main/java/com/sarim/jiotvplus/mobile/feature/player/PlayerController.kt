package com.sarim.jiotvplus.mobile.feature.player

import com.sarim.jiotvplus.mobile.core.network.ApiError
import com.sarim.jiotvplus.mobile.core.network.ApiRequest
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.HttpMethod
import com.sarim.jiotvplus.mobile.core.network.NetworkResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Authorization boundary for playback. Never fabricates manifest URLs,
 * licence servers, or DRM authorization.
 */
class DefaultPlaybackRepository(
    private val transport: ApiTransport,
    private val playbackBaseUrl: String? = null
) : PlaybackRepository {

    override suspend fun authorize(contentId: String): PlaybackAuthorizationResult {
        if (contentId.isBlank()) {
            return PlaybackAuthorizationResult.Denied(PlaybackDenial.NOT_AVAILABLE)
        }
        val base = playbackBaseUrl?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            ?: return PlaybackAuthorizationResult.Denied(PlaybackDenial.NOT_AVAILABLE)

        val request = ApiRequest(HttpMethod.POST, "$base/playback/$contentId")
        return when (val result = transport.execute(request)) {
            is NetworkResult.Success -> PlaybackAuthorizationResult.Denied(PlaybackDenial.DRM_UNSUPPORTED)
            is NetworkResult.Failure -> when (result.error) {
                ApiError.Unauthorized -> PlaybackAuthorizationResult.Denied(PlaybackDenial.AUTHENTICATION_REQUIRED)
                ApiError.Forbidden -> PlaybackAuthorizationResult.Denied(PlaybackDenial.SUBSCRIPTION_REQUIRED)
                ApiError.NotConfigured,
                ApiError.DisallowedHost,
                ApiError.NetworkUnavailable,
                ApiError.RateLimited,
                is ApiError.HttpFailure,
                is ApiError.ParseFailure,
                is ApiError.Unknown -> PlaybackAuthorizationResult.Denied(PlaybackDenial.SERVICE_FAILURE)
            }
        }
    }
}

/**
 * Pure JVM-testable player state machine so playback transitions and error
 * mapping are verified without an Android device or emulator.
 */
class PlayerStateMachine(initialState: PlayerState = PlayerState.Idle) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    fun beginAuthorization() {
        _state.value = PlayerState.Authorizing
    }

    fun onAuthorizationResult(result: PlaybackAuthorizationResult) {
        _state.value = when (result) {
            is PlaybackAuthorizationResult.Authorized -> {
                if (result.authorization.requiresDrm) {
                    PlayerState.Failed(PlayerFailure.DRM)
                } else {
                    PlayerState.Preparing
                }
            }
            is PlaybackAuthorizationResult.Denied -> PlayerState.Failed(mapDenialToFailure(result.reason))
        }
    }

    fun onBuffering() {
        _state.value = PlayerState.Buffering
    }

    fun onPlaying() {
        _state.value = PlayerState.Playing
    }

    fun onPaused() {
        _state.value = PlayerState.Paused
    }

    fun onEnded() {
        _state.value = PlayerState.Ended
    }

    fun onError(failure: PlayerFailure) {
        _state.value = PlayerState.Failed(failure)
    }

    fun reset() {
        _state.value = PlayerState.Idle
    }

    companion object {
        fun mapDenialToFailure(denial: PlaybackDenial): PlayerFailure = when (denial) {
            PlaybackDenial.AUTHENTICATION_REQUIRED,
            PlaybackDenial.SUBSCRIPTION_REQUIRED,
            PlaybackDenial.CONTENT_RESTRICTED -> PlayerFailure.ENTITLEMENT
            PlaybackDenial.DRM_UNSUPPORTED -> PlayerFailure.DRM
            PlaybackDenial.DEVICE_UNSUPPORTED -> PlayerFailure.UNSUPPORTED_FORMAT
            PlaybackDenial.NOT_AVAILABLE,
            PlaybackDenial.SERVICE_FAILURE -> PlayerFailure.UNKNOWN
        }
    }
}

data class TrackOption(
    val id: String,
    val label: String,
    val language: String?,
    val selected: Boolean
)

package com.sarim.jiotvplus.mobile.feature.player

import kotlinx.coroutines.flow.StateFlow

enum class PlaybackTrackKind {
    AUDIO,
    SUBTITLE
}

/**
 * Data-layer stream descriptor returned ONLY after a backend-verified,
 * non-DRM authorization succeeds. Never stored in UI state or populated
 * from demo fixtures.
 */
data class VerifiedClearStream(
    val url: String,
    val mediaKind: MediaKind
)

/**
 * Resolves an authorized non-DRM [PlaybackAuthorization] into a playable URL.
 * Defaults to returning null (fail-closed) until an authorized backend contract
 * is verified.
 */
fun interface AuthorizedStreamResolver {
    suspend fun resolve(authorization: PlaybackAuthorization): VerifiedClearStream?

    companion object {
        val FAIL_CLOSED = AuthorizedStreamResolver { null }
    }
}

/**
 * UI-safe, Media3-independent adapter contract so ViewModels and tests can
 * orchestrate player lifecycle, readiness observation, controls, and track
 * selection without coupling directly to ExoPlayer.
 */
interface PlayerAdapter {
    val audioTracks: StateFlow<List<TrackOption>>
    val subtitleTracks: StateFlow<List<TrackOption>>
    /** Reflects actual player readiness (e.g. STATE_READY), not merely URL validation. */
    val isConnected: StateFlow<Boolean>

    fun prepare(url: String, mediaKind: MediaKind)
    fun togglePlayPause()
    fun selectTrack(kind: PlaybackTrackKind, trackId: String)
    fun release()
}

fun interface PlayerAdapterFactory {
    fun create(
        stateMachine: PlayerStateMachine,
        wifiOnlyHighQuality: Boolean
    ): PlayerAdapter
}

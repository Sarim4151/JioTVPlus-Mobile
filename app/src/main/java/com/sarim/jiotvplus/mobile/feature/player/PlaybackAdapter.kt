package com.sarim.jiotvplus.mobile.feature.player

import kotlinx.coroutines.flow.StateFlow

enum class PlaybackTrackKind {
    AUDIO,
    SUBTITLE
}

/**
 * UI-safe, Media3-independent adapter contract so ViewModels and tests can
 * orchestrate player lifecycle, playback state, controls, and track selection
 * without coupling directly to ExoPlayer.
 */
interface PlayerAdapter {
    val audioTracks: StateFlow<List<TrackOption>>
    val subtitleTracks: StateFlow<List<TrackOption>>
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

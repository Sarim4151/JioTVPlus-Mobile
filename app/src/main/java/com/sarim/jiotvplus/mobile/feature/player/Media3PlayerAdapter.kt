package com.sarim.jiotvplus.mobile.feature.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Legitimate AndroidX Media3 adapter for authorized clear/non-bypassed streams.
 * Widevine licence acquisition for independent clients is NOT implemented or
 * bypassed here; DRM-protected playback fails closed until officially authorized.
 */
@OptIn(UnstableApi::class)
class Media3PlayerAdapter(
    context: Context,
    private val stateMachine: PlayerStateMachine,
    private val wifiOnlyHighQuality: Boolean = true
) {
    private val appContext = context.applicationContext
    private val trackSelector = DefaultTrackSelector(appContext)

    private val _audioTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val audioTracks: StateFlow<List<TrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackOption>> = _subtitleTracks.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setTrackSelector(trackSelector)
        .build()
        .apply {
            applyNetworkQualityCap()
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_IDLE -> Unit
                        Player.STATE_BUFFERING -> stateMachine.onBuffering()
                        Player.STATE_READY -> if (playWhenReady) stateMachine.onPlaying() else stateMachine.onPaused()
                        Player.STATE_ENDED -> stateMachine.onEnded()
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        stateMachine.onPlaying()
                    } else if (playbackState == Player.STATE_READY) {
                        stateMachine.onPaused()
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    _audioTracks.value = extractTracks(tracks, C.TRACK_TYPE_AUDIO)
                    _subtitleTracks.value = extractTracks(tracks, C.TRACK_TYPE_TEXT)
                }

                override fun onPlayerError(error: PlaybackException) {
                    stateMachine.onError(mapPlaybackException(error.errorCode))
                }
            })
        }

    fun prepareAuthorizedClearStream(url: String, mediaKind: MediaKind) {
        if (!url.startsWith("https://")) {
            stateMachine.onError(PlayerFailure.UNSUPPORTED_FORMAT)
            return
        }
        val mimeType = when (mediaKind) {
            MediaKind.HLS -> MimeTypes.APPLICATION_M3U8
            MediaKind.DASH -> MimeTypes.APPLICATION_MPD
            MediaKind.PROGRESSIVE -> null
            MediaKind.UNKNOWN -> {
                stateMachine.onError(PlayerFailure.UNSUPPORTED_FORMAT)
                return
            }
        }
        val item = MediaItem.Builder()
            .setUri(url)
            .apply { if (mimeType != null) setMimeType(mimeType) }
            .build()
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    fun selectTrack(trackType: Int, groupIndex: Int, trackIndex: Int) {
        val groups = player.currentTracks.groups
        val target = groups.filter { it.type == trackType }.getOrNull(groupIndex) ?: return
        val override = TrackSelectionOverride(target.mediaTrackGroup, trackIndex)
        trackSelector.parameters = trackSelector.buildUponParameters()
            .clearOverridesOfType(trackType)
            .addOverride(override)
            .build()
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun release() {
        player.release()
    }

    private fun applyNetworkQualityCap() {
        if (!wifiOnlyHighQuality) return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!onWifi) {
            trackSelector.parameters = trackSelector.buildUponParameters()
                .setMaxVideoSize(854, 480)
                .setMaxVideoBitrate(1_500_000)
                .build()
        }
    }

    private fun extractTracks(tracks: Tracks, trackType: Int): List<TrackOption> {
        val result = mutableListOf<TrackOption>()
        tracks.groups.filter { it.type == trackType }.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val lang = fmt.language ?: "und"
                val label = fmt.label ?: lang.uppercase()
                result += TrackOption(
                    id = "$trackType:$gIdx:$tIdx",
                    label = label,
                    language = fmt.language,
                    selected = group.isTrackSelected(tIdx)
                )
            }
        }
        return result
    }

    companion object {
        fun mapPlaybackException(errorCode: Int): PlayerFailure = when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlayerFailure.NETWORK
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED -> PlayerFailure.DECODER
            PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
            PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
            PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DRM_UNSPECIFIED -> PlayerFailure.DRM
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> PlayerFailure.UNSUPPORTED_FORMAT
            else -> PlayerFailure.UNKNOWN
        }
    }
}

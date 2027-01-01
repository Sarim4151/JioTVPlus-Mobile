package com.sarim.jiotvplus.mobile.feature.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

/**
 * AndroidX Media3 implementation of [PlayerAdapter] for explicitly authorized,
 * non-DRM streams.
 *
 * Security invariants:
 * - Validates every stream URL with [PlaybackUrlPolicy] (fail-closed by default).
 * - Disables cross-protocol redirects and re-validates every opened URI.
 * - Never bypasses Widevine DRM, App Check, or entitlement checks.
 */
@OptIn(UnstableApi::class)
class Media3PlayerAdapter(
    context: Context,
    private val stateMachine: PlayerStateMachine,
    private val wifiOnlyHighQuality: Boolean = true,
    private val urlPolicy: PlaybackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED
) : PlayerAdapter {
    private val appContext = context.applicationContext
    private val trackSelector = DefaultTrackSelector(appContext)
    private var released = false

    private val _audioTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    override val audioTracks: StateFlow<List<TrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    override val subtitleTracks: StateFlow<List<TrackOption>> = _subtitleTracks.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val httpFactory: DataSource.Factory = PolicyEnforcingDataSourceFactory(
        delegate = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false),
        urlPolicy = urlPolicy
    )

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
        .build()
        .apply {
            applyNetworkQualityCap()
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (released) return
                    when (playbackState) {
                        Player.STATE_IDLE -> Unit
                        Player.STATE_BUFFERING -> stateMachine.onBuffering()
                        Player.STATE_READY -> if (playWhenReady) stateMachine.onPlaying() else stateMachine.onPaused()
                        Player.STATE_ENDED -> stateMachine.onEnded()
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (released) return
                    if (isPlaying) {
                        stateMachine.onPlaying()
                    } else if (playbackState == Player.STATE_READY) {
                        stateMachine.onPaused()
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    if (released) return
                    _audioTracks.value = extractTracks(tracks, C.TRACK_TYPE_AUDIO)
                    _subtitleTracks.value = extractTracks(tracks, C.TRACK_TYPE_TEXT)
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (released) return
                    _isConnected.value = false
                    stateMachine.onError(mapPlaybackException(error.errorCode))
                }
            })
        }

    override fun prepare(url: String, mediaKind: MediaKind) {
        if (released) return
        val validation = urlPolicy.validate(url)
        if (validation !is UrlValidationResult.Allowed) {
            _isConnected.value = false
            stateMachine.onError(PlayerFailure.UNSUPPORTED_FORMAT)
            return
        }
        val mimeType = when (mediaKind) {
            MediaKind.HLS -> MimeTypes.APPLICATION_M3U8
            MediaKind.DASH -> MimeTypes.APPLICATION_MPD
            MediaKind.PROGRESSIVE -> null
            MediaKind.UNKNOWN -> {
                _isConnected.value = false
                stateMachine.onError(PlayerFailure.UNSUPPORTED_FORMAT)
                return
            }
        }
        val item = MediaItem.Builder()
            .setUri(validation.normalizedUrl)
            .apply { if (mimeType != null) setMimeType(mimeType) }
            .build()
        _isConnected.value = true
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    override fun togglePlayPause() {
        if (released || !_isConnected.value) return
        if (player.isPlaying) player.pause() else player.play()
    }

    override fun selectTrack(kind: PlaybackTrackKind, trackId: String) {
        if (released || !_isConnected.value) return
        val parts = trackId.split(":")
        if (parts.size != 3) return
        val trackType = parts[0].toIntOrNull() ?: return
        val expectedType = when (kind) {
            PlaybackTrackKind.AUDIO -> C.TRACK_TYPE_AUDIO
            PlaybackTrackKind.SUBTITLE -> C.TRACK_TYPE_TEXT
        }
        if (trackType != expectedType) return
        val groupIndex = parts[1].toIntOrNull() ?: return
        val trackIndex = parts[2].toIntOrNull() ?: return
        val target = player.currentTracks.groups.filter { it.type == trackType }.getOrNull(groupIndex) ?: return
        val override = TrackSelectionOverride(target.mediaTrackGroup, trackIndex)
        trackSelector.parameters = trackSelector.buildUponParameters()
            .clearOverridesOfType(trackType)
            .addOverride(override)
            .build()
    }

    override fun release() {
        if (released) return
        released = true
        _isConnected.value = false
        _audioTracks.value = emptyList()
        _subtitleTracks.value = emptyList()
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

    private class PolicyEnforcingDataSourceFactory(
        private val delegate: DataSource.Factory,
        private val urlPolicy: PlaybackUrlPolicy
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            val inner = delegate.createDataSource()
            return object : DataSource {
                override fun addTransferListener(transferListener: TransferListener) =
                    inner.addTransferListener(transferListener)

                override fun open(dataSpec: DataSpec): Long {
                    val url = dataSpec.uri.toString()
                    if (urlPolicy.validate(url) !is UrlValidationResult.Allowed) {
                        throw IOException("Blocked media request outside authorized host policy")
                    }
                    return inner.open(dataSpec)
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    inner.read(buffer, offset, length)

                override fun getUri(): Uri? = inner.uri

                override fun getResponseHeaders(): Map<String, List<String>> = inner.responseHeaders

                override fun close() = inner.close()
            }
        }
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

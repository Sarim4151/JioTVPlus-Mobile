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
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.InputStream

/**
 * AndroidX Media3 implementation of [PlayerAdapter] for explicitly authorized,
 * non-DRM streams.
 *
 * Security & honesty invariants:
 * - Validates initial URL and EVERY redirect hop (including HTTPS-to-HTTPS
 *   cross-host redirects) using [PlaybackUrlPolicy] and [PlaybackRedirectValidator].
 * - Sets [isConnected] to true ONLY when ExoPlayer reports [Player.STATE_READY].
 * - Never bypasses Widevine DRM, App Check, or entitlement checks.
 */
@OptIn(UnstableApi::class)
class Media3PlayerAdapter(
    context: Context,
    private val stateMachine: PlayerStateMachine,
    private val wifiOnlyHighQuality: Boolean = true,
    private val urlPolicy: PlaybackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED,
    private val redirectValidator: PlaybackRedirectValidator = PlaybackRedirectValidator(urlPolicy)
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

    private val httpFactory: DataSource.Factory = DataSource.Factory {
        RedirectValidatingHttpDataSource(urlPolicy, redirectValidator)
    }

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
                        Player.STATE_IDLE -> {
                            _isConnected.value = false
                        }
                        Player.STATE_BUFFERING -> {
                            stateMachine.onBuffering()
                        }
                        Player.STATE_READY -> {
                            _isConnected.value = true
                            if (playWhenReady) stateMachine.onPlaying() else stateMachine.onPaused()
                        }
                        Player.STATE_ENDED -> {
                            stateMachine.onEnded()
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (released) return
                    if (isPlaying) {
                        _isConnected.value = true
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
        _isConnected.value = false
        val validation = urlPolicy.validate(url)
        if (validation !is UrlValidationResult.Allowed) {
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
            .setUri(validation.normalizedUrl)
            .apply { if (mimeType != null) setMimeType(mimeType) }
            .build()
        // Remains disconnected until ExoPlayer actually reaches STATE_READY.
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
        val expectedType = when (kind) {
            PlaybackTrackKind.AUDIO -> C.TRACK_TYPE_AUDIO
            PlaybackTrackKind.SUBTITLE -> C.TRACK_TYPE_TEXT
        }
        val (groupIndex, trackIndex) = parseTrackId(trackId, expectedType) ?: return
        val matchingGroups = player.currentTracks.groups.filter { it.type == expectedType }
        val target = matchingGroups.getOrNull(groupIndex) ?: return
        if (!isTrackSelectionValid(
                groupIndex = groupIndex,
                groupCount = matchingGroups.size,
                trackIndex = trackIndex,
                trackLength = target.length,
                isSupported = target.isTrackSupported(trackIndex)
            )
        ) return
        val override = TrackSelectionOverride(target.mediaTrackGroup, trackIndex)
        trackSelector.parameters = trackSelector.buildUponParameters()
            .clearOverridesOfType(expectedType)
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

    /**
     * Forwards full Media3 DataSpec properties (method, headers, body, range)
     * through [ValidatingHttpClient] so every redirect hop and range response
     * is strictly validated before data flows to ExoPlayer.
     */
    private class RedirectValidatingHttpDataSource(
        urlPolicy: PlaybackUrlPolicy,
        redirectValidator: PlaybackRedirectValidator
    ) : BaseDataSource(/* isNetwork = */ true) {
        private val httpClient = ValidatingHttpClient(urlPolicy, redirectValidator)
        private var inputStream: InputStream? = null
        private var closeAction: (() -> Unit)? = null
        private var responseHeaders: Map<String, List<String>> = emptyMap()
        private var currentUri: Uri? = null
        private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
        private var opened = false

        override fun open(dataSpec: DataSpec): Long {
            val request = MediaHttpRequest(
                url = dataSpec.uri.toString(),
                method = dataSpec.httpMethodString,
                headers = dataSpec.httpRequestHeaders,
                position = dataSpec.position,
                length = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                    dataSpec.length
                } else {
                    MediaHttpRequest.LENGTH_UNSET
                },
                body = dataSpec.httpBody
            )

            transferInitializing(dataSpec)
            val result = httpClient.open(request)
            try {
                currentUri = Uri.parse(result.finalUrl)
                responseHeaders = result.responseHeaders
                inputStream = result.inputStream
                closeAction = result.closeAction
                bytesRemaining = if (result.bytesRemaining != MediaHttpRequest.LENGTH_UNSET) {
                    result.bytesRemaining
                } else {
                    C.LENGTH_UNSET.toLong()
                }
                opened = true
                transferStarted(dataSpec)
                return bytesRemaining
            } catch (error: Throwable) {
                currentUri = null
                responseHeaders = emptyMap()
                inputStream = null
                closeAction = null
                bytesRemaining = C.LENGTH_UNSET.toLong()
                opened = false
                runCatching { result.closeAction() }
                throw error
            }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
            val toRead = if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
                minOf(length.toLong(), bytesRemaining).toInt()
            } else length
            val read = inputStream?.read(buffer, offset, toRead) ?: return C.RESULT_END_OF_INPUT
            if (read == -1) return C.RESULT_END_OF_INPUT
            if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= read
            bytesTransferred(read)
            return read
        }

        override fun getUri(): Uri? = currentUri

        override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders

        override fun close() {
            val pendingClose = closeAction
            val wasOpened = opened
            try {
                if (pendingClose != null) {
                    runCatching { pendingClose() }
                }
            } finally {
                currentUri = null
                responseHeaders = emptyMap()
                inputStream = null
                closeAction = null
                bytesRemaining = C.LENGTH_UNSET.toLong()
                if (wasOpened) {
                    opened = false
                    runCatching { transferEnded() }
                }
            }
        }
    }

    companion object {
        fun parseTrackId(trackId: String, expectedType: Int): Pair<Int, Int>? {
            val parts = trackId.split(":")
            if (parts.size != 3) return null
            val trackType = parts[0].toIntOrNull() ?: return null
            if (trackType != expectedType) return null
            val groupIndex = parts[1].toIntOrNull() ?: return null
            val trackIndex = parts[2].toIntOrNull() ?: return null
            if (groupIndex < 0 || trackIndex < 0) return null
            return groupIndex to trackIndex
        }

        fun isTrackSelectionValid(
            groupIndex: Int,
            groupCount: Int,
            trackIndex: Int,
            trackLength: Int,
            isSupported: Boolean
        ): Boolean =
            groupIndex in 0 until groupCount &&
                trackIndex in 0 until trackLength &&
                isSupported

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

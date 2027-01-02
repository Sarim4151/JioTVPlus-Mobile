package com.sarim.jiotvplus.mobile

import androidx.media3.common.PlaybackException
import com.sarim.jiotvplus.mobile.core.network.ApiError
import com.sarim.jiotvplus.mobile.core.network.ApiRequest
import com.sarim.jiotvplus.mobile.core.network.ApiResponse
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.NetworkResult
import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.feature.player.DefaultPlaybackRepository
import com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.MediaKind
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorization
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorizationResult
import com.sarim.jiotvplus.mobile.feature.player.PlaybackDenial
import com.sarim.jiotvplus.mobile.feature.player.PlaybackTrackKind
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState
import com.sarim.jiotvplus.mobile.feature.player.PlayerStateMachine
import com.sarim.jiotvplus.mobile.feature.player.TrackOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateMachineTest {

    @Test
    fun authorize_deniesWhenUnconfiguredOrBackendReturnsErrors() = runTest {
        val unconfigured = DefaultPlaybackRepository(UnconfiguredApiTransport(), playbackBaseUrl = null)
        assertEquals(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.NOT_AVAILABLE),
            unconfigured.authorize("demo-news-1")
        )
        assertEquals(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.NOT_AVAILABLE),
            unconfigured.authorize("")
        )

        val unauth = DefaultPlaybackRepository(
            object : ApiTransport {
                override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> =
                    NetworkResult.Failure(ApiError.Unauthorized)
            },
            playbackBaseUrl = "https://auth.example.test"
        )
        assertEquals(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.AUTHENTICATION_REQUIRED),
            unauth.authorize("ch-1")
        )

        val forbidden = DefaultPlaybackRepository(
            object : ApiTransport {
                override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> =
                    NetworkResult.Failure(ApiError.Forbidden)
            },
            playbackBaseUrl = "https://auth.example.test"
        )
        assertEquals(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.SUBSCRIPTION_REQUIRED),
            forbidden.authorize("ch-1")
        )
    }

    @Test
    fun stateMachine_failsClosedOnDrmRequiredAndMapsDenials() {
        val machine = PlayerStateMachine()
        machine.beginAuthorization()
        assertEquals(PlayerState.Authorizing, machine.state.value)

        machine.onAuthorizationResult(
            PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization("c1", MediaKind.DASH, requiresDrm = true, expiresAtEpochMillis = null)
            )
        )
        assertEquals(PlayerState.Failed(PlayerFailure.DRM), machine.state.value)

        machine.onAuthorizationResult(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.SUBSCRIPTION_REQUIRED)
        )
        assertEquals(PlayerState.Failed(PlayerFailure.ENTITLEMENT), machine.state.value)

        machine.onAuthorizationResult(
            PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization("c2", MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        )
        assertEquals(PlayerState.Preparing, machine.state.value)
        machine.onPlaying()
        assertEquals(PlayerState.Playing, machine.state.value)
        machine.reset()
        assertEquals(PlayerState.Idle, machine.state.value)
    }

    @Test
    fun mapPlaybackException_mapsNetworkDecoderDrmAndFormatErrors() {
        assertEquals(
            PlayerFailure.NETWORK,
            Media3PlayerAdapter.mapPlaybackException(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        )
        assertEquals(
            PlayerFailure.DECODER,
            Media3PlayerAdapter.mapPlaybackException(PlaybackException.ERROR_CODE_DECODING_FAILED)
        )
        assertEquals(
            PlayerFailure.DRM,
            Media3PlayerAdapter.mapPlaybackException(PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED)
        )
        assertEquals(
            PlayerFailure.UNSUPPORTED_FORMAT,
            Media3PlayerAdapter.mapPlaybackException(PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED)
        )
        assertEquals(
            PlayerFailure.UNKNOWN,
            Media3PlayerAdapter.mapPlaybackException(PlaybackException.ERROR_CODE_UNSPECIFIED)
        )
    }

    @Test
    fun adapterLifecycle_gatesControlsAndReleasesCleanly() {
        val adapter = FakePlayerAdapter()
        assertFalse(adapter.isConnected.value)

        adapter.togglePlayPause()
        assertEquals(0, adapter.toggleCount)

        adapter.prepare("https://streams.example.test/live.m3u8", MediaKind.HLS)
        assertTrue(adapter.isConnected.value)
        adapter.togglePlayPause()
        assertEquals(1, adapter.toggleCount)

        adapter.selectTrack(PlaybackTrackKind.AUDIO, "1:0:0")
        assertEquals("1:0:0", adapter.lastSelectedTrackId)

        adapter.release()
        assertFalse(adapter.isConnected.value)
        assertEquals(1, adapter.releaseCount)
        assertTrue(adapter.audioTracks.value.isEmpty())
    }

    private class FakePlayerAdapter : PlayerAdapter {
        private val _audio = MutableStateFlow(listOf(TrackOption("1:0:0", "ENG", "en", true)))
        override val audioTracks: StateFlow<List<TrackOption>> = _audio
        private val _subs = MutableStateFlow<List<TrackOption>>(emptyList())
        override val subtitleTracks: StateFlow<List<TrackOption>> = _subs
        private val _connected = MutableStateFlow(false)
        override val isConnected: StateFlow<Boolean> = _connected

        var toggleCount = 0
        var releaseCount = 0
        var lastSelectedTrackId: String? = null

        override fun prepare(url: String, mediaKind: MediaKind) {
            _connected.value = true
        }

        override fun togglePlayPause() {
            if (_connected.value) toggleCount++
        }

        override fun selectTrack(kind: PlaybackTrackKind, trackId: String) {
            if (_connected.value) lastSelectedTrackId = trackId
        }

        override fun release() {
            releaseCount++
            _connected.value = false
            _audio.value = emptyList()
            _subs.value = emptyList()
        }
    }
}

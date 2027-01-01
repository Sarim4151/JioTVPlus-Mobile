package com.sarim.jiotvplus.mobile

import androidx.media3.common.PlaybackException
import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.feature.player.DefaultPlaybackRepository
import com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.MediaKind
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorization
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorizationResult
import com.sarim.jiotvplus.mobile.feature.player.PlaybackDenial
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState
import com.sarim.jiotvplus.mobile.feature.player.PlayerStateMachine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerStateMachineTest {

    @Test
    fun authorize_deniesWhenPlaybackBackendNotConfigured() = runTest {
        val repo = DefaultPlaybackRepository(UnconfiguredApiTransport(), playbackBaseUrl = null)
        assertEquals(
            PlaybackAuthorizationResult.Denied(PlaybackDenial.NOT_AVAILABLE),
            repo.authorize("demo-news-1")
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
}

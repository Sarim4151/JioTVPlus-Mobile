package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.core.storage.InMemoryPreferencesStore
import com.sarim.jiotvplus.mobile.core.storage.InMemoryTokenStore
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.catalogue.ContentAccess
import com.sarim.jiotvplus.mobile.feature.player.AuthorizedStreamResolver
import com.sarim.jiotvplus.mobile.feature.player.MediaKind
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorization
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorizationResult
import com.sarim.jiotvplus.mobile.feature.player.PlaybackRepository
import com.sarim.jiotvplus.mobile.feature.player.PlaybackTrackKind
import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapterFactory
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState
import com.sarim.jiotvplus.mobile.feature.player.TrackOption
import com.sarim.jiotvplus.mobile.feature.player.VerifiedClearStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerIntegrationTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sampleChannel = ChannelSummary(
        id = "ch-1",
        name = "Test Channel",
        logoUrl = null,
        category = "News",
        access = ContentAccess.FREE,
        isAvailable = true,
        unavailableMessage = null,
        currentProgramme = null,
        nextProgramme = null
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun failClosedDefaults_neverCreateOrPrepareAdapter() = runTest {
        var factoryCalls = 0
        val container = AppContainer(
            apiTransport = UnconfiguredApiTransport(),
            tokenStore = InMemoryTokenStore(),
            preferencesStore = InMemoryPreferencesStore(),
            playbackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED,
            authorizedStreamResolver = AuthorizedStreamResolver.FAIL_CLOSED,
            playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                factoryCalls++
                StubAdapter()
            }
        )
        val vm = MainViewModel(container)
        advanceUntilIdle()

        vm.openPlayer(sampleChannel)
        advanceUntilIdle()

        assertEquals(0, factoryCalls)
        assertNull(vm.currentPlayerAdapter())
        assertFalse(vm.uiState.value.isPlayerConnected)
        assertTrue(vm.uiState.value.playerState is PlayerState.Failed)
    }

    @Test
    fun drmOrDisallowedUrl_neverCreateAdapterAndFailClosed() = runTest {
        var factoryCalls = 0
        val drmRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.DASH, requiresDrm = true, expiresAtEpochMillis = null)
            )
        }
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vmDrm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver {
                    VerifiedClearStream("https://streams.example.test/live.mpd", MediaKind.DASH)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    factoryCalls++
                    StubAdapter()
                },
                playbackRepository = drmRepo
            )
        )
        advanceUntilIdle()
        vmDrm.openPlayer(sampleChannel)
        advanceUntilIdle()
        assertEquals(0, factoryCalls)
        assertEquals(PlayerState.Failed(PlayerFailure.DRM), vmDrm.uiState.value.playerState)

        val vmBadHost = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver {
                    VerifiedClearStream("https://evil.example.test/live.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    factoryCalls++
                    StubAdapter()
                },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()
        vmBadHost.openPlayer(sampleChannel)
        advanceUntilIdle()
        assertEquals(0, factoryCalls)
        assertEquals(PlayerState.Failed(PlayerFailure.UNSUPPORTED_FORMAT), vmBadHost.uiState.value.playerState)
    }

    @Test
    fun authorizedClearStream_wiresFactoryObservesReadinessTracksAndCleansUp() = runTest {
        val adapter = StubAdapter()
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver {
                    VerifiedClearStream("https://streams.example.test/live.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ -> adapter },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()

        vm.openPlayer(sampleChannel)
        advanceUntilIdle()

        assertNotNull(vm.currentPlayerAdapter())
        assertEquals("https://streams.example.test/live.m3u8", adapter.preparedUrl)
        // Must remain disconnected until the adapter actually reports readiness.
        assertFalse(vm.uiState.value.isPlayerConnected)

        adapter.emitReady(
            audio = listOf(TrackOption("1:0:0", "ENG", "en", true)),
            subtitles = listOf(TrackOption("3:0:0", "CC", "en", false))
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isPlayerConnected)
        assertEquals(1, vm.uiState.value.audioTracks.size)
        assertEquals(1, vm.uiState.value.subtitleTracks.size)

        vm.selectTrack(PlaybackTrackKind.AUDIO, "1:0:0")
        assertEquals("1:0:0", adapter.lastTrackId)

        vm.closePlayer()
        advanceUntilIdle()

        assertNull(vm.currentPlayerAdapter())
        assertEquals(1, adapter.releaseCount)
        assertFalse(vm.uiState.value.isPlayerConnected)
        assertTrue(vm.uiState.value.audioTracks.isEmpty())
        assertTrue(vm.uiState.value.subtitleTracks.isEmpty())
        assertEquals(PlayerState.Idle, vm.uiState.value.playerState)
    }

    @Test
    fun rapidChannelSwitching_ignoresStaleAuthorizationAndReleasesOldAdapter() = runTest {
        val gateA = kotlinx.coroutines.CompletableDeferred<PlaybackAuthorizationResult>()
        val gateB = kotlinx.coroutines.CompletableDeferred<PlaybackAuthorizationResult>()
        val created = mutableListOf<StubAdapter>()
        val repo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String): PlaybackAuthorizationResult =
                if (contentId == "ch-A") gateA.await() else gateB.await()
        }
        val chA = sampleChannel.copy(id = "ch-A", name = "Channel A")
        val chB = sampleChannel.copy(id = "ch-B", name = "Channel B")

        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver { auth ->
                    VerifiedClearStream("https://streams.example.test/${auth.contentId}.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    StubAdapter().also { created += it }
                },
                playbackRepository = repo
            )
        )
        advanceUntilIdle()

        vm.openPlayer(chA)
        vm.openPlayer(chB)
        advanceUntilIdle()

        // Complete B first, then stale A afterwards.
        gateB.complete(
            PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization("ch-B", MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        )
        advanceUntilIdle()

        gateA.complete(
            PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization("ch-A", MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        )
        advanceUntilIdle()

        assertEquals("ch-B", vm.uiState.value.activePlayerChannel?.id)
        assertEquals(1, created.size)
        assertEquals("https://streams.example.test/ch-B.m3u8", created.first().preparedUrl)

        vm.closePlayer()
        advanceUntilIdle()
        assertEquals(1, created.first().releaseCount)
    }

    @Test
    fun staleStreamResolution_cannotReplaceLatestSelection() = runTest {
        val resolveA = kotlinx.coroutines.CompletableDeferred<VerifiedClearStream?>()
        val resolveB = kotlinx.coroutines.CompletableDeferred<VerifiedClearStream?>()
        val created = mutableListOf<StubAdapter>()
        val repo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val chA = sampleChannel.copy(id = "ch-A", name = "Channel A")
        val chB = sampleChannel.copy(id = "ch-B", name = "Channel B")

        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver { auth ->
                    if (auth.contentId == "ch-A") resolveA.await() else resolveB.await()
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    StubAdapter().also { created += it }
                },
                playbackRepository = repo
            )
        )
        advanceUntilIdle()

        vm.openPlayer(chA)
        advanceUntilIdle()
        vm.openPlayer(chB)
        advanceUntilIdle()

        resolveB.complete(VerifiedClearStream("https://streams.example.test/ch-B.m3u8", MediaKind.HLS))
        advanceUntilIdle()
        resolveA.complete(VerifiedClearStream("https://streams.example.test/ch-A.m3u8", MediaKind.HLS))
        advanceUntilIdle()

        assertEquals("ch-B", vm.uiState.value.activePlayerChannel?.id)
        assertEquals(1, created.size)
        assertEquals("https://streams.example.test/ch-B.m3u8", created.first().preparedUrl)

        // Closing twice must remain safe and idempotent.
        vm.closePlayer()
        vm.closePlayer()
        advanceUntilIdle()
        assertEquals(1, created.first().releaseCount)
    }

    @Test
    fun adapterCreationFailure_failsClosedWithoutLeakingAdapter() = runTest {
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver {
                    VerifiedClearStream("https://streams.example.test/live.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    throw IllegalStateException("Simulated ExoPlayer init failure")
                },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()
        vm.openPlayer(sampleChannel)
        advanceUntilIdle()

        assertNull(vm.currentPlayerAdapter())
        assertFalse(vm.uiState.value.isPlayerConnected)
        assertEquals(PlayerState.Failed(PlayerFailure.UNKNOWN), vm.uiState.value.playerState)
    }

    @Test
    fun replacingActivePlayer_releasesOldAdapterAndIgnoresOldCallbacks() = runTest {
        val adapters = mutableListOf<StubAdapter>()
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver { auth ->
                    VerifiedClearStream("https://streams.example.test/${auth.contentId}.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    StubAdapter().also { adapters += it }
                },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()

        vm.openPlayer(sampleChannel.copy(id = "ch-1"))
        advanceUntilIdle()
        adapters[0].emitReady(listOf(TrackOption("1:0:0", "ENG", "en", true)), emptyList())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPlayerConnected)

        vm.openPlayer(sampleChannel.copy(id = "ch-2"))
        advanceUntilIdle()
        assertEquals(1, adapters[0].releaseCount)
        assertFalse(vm.uiState.value.isPlayerConnected)

        // Late emission from replaced adapter A must not affect B's UI state.
        adapters[0].emitReady(listOf(TrackOption("1:0:0", "STALE", "xx", true)), emptyList())
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isPlayerConnected)
        assertTrue(vm.uiState.value.audioTracks.isEmpty())

        // Disconnected track selection must be rejected.
        vm.selectTrack(PlaybackTrackKind.AUDIO, "1:0:0")
        assertNull(adapters[1].lastTrackId)

        vm.closePlayer()
        advanceUntilIdle()
        assertEquals(1, adapters[1].releaseCount)
    }

    @Test
    fun prepareFailure_releasesAdapterClearsStateAndReportsUnknown() = runTest {
        val adapter = StubAdapter(throwOnPrepare = true)
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver {
                    VerifiedClearStream("https://streams.example.test/live.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ -> adapter },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()
        vm.openPlayer(sampleChannel)
        advanceUntilIdle()

        assertNull(vm.currentPlayerAdapter())
        assertEquals(1, adapter.releaseCount)
        assertFalse(vm.uiState.value.isPlayerConnected)
        assertTrue(vm.uiState.value.audioTracks.isEmpty())
        assertTrue(vm.uiState.value.subtitleTracks.isEmpty())
        assertEquals(PlayerState.Failed(PlayerFailure.UNKNOWN), vm.uiState.value.playerState)
    }

    @Test
    fun throwingRelease_doesNotBreakReplacementOrClose() = runTest {
        val adapters = mutableListOf<StubAdapter>()
        val clearRepo = object : PlaybackRepository {
            override suspend fun authorize(contentId: String) = PlaybackAuthorizationResult.Authorized(
                PlaybackAuthorization(contentId, MediaKind.HLS, requiresDrm = false, expiresAtEpochMillis = null)
            )
        }
        val vm = MainViewModel(
            AppContainer(
                apiTransport = UnconfiguredApiTransport(),
                tokenStore = InMemoryTokenStore(),
                preferencesStore = InMemoryPreferencesStore(),
                playbackUrlPolicy = PlaybackUrlPolicy(setOf("streams.example.test")),
                authorizedStreamResolver = AuthorizedStreamResolver { auth ->
                    VerifiedClearStream("https://streams.example.test/${auth.contentId}.m3u8", MediaKind.HLS)
                },
                playerAdapterFactory = PlayerAdapterFactory { _, _ ->
                    StubAdapter(throwOnRelease = true).also { adapters += it }
                },
                playbackRepository = clearRepo
            )
        )
        advanceUntilIdle()
        vm.openPlayer(sampleChannel.copy(id = "ch-1"))
        advanceUntilIdle()
        vm.openPlayer(sampleChannel.copy(id = "ch-2"))
        advanceUntilIdle()
        assertEquals(1, adapters[0].releaseCount)
        assertNotNull(vm.currentPlayerAdapter())

        vm.closePlayer()
        vm.closePlayer()
        advanceUntilIdle()
        assertNull(vm.currentPlayerAdapter())
        assertEquals(1, adapters[1].releaseCount)
        assertEquals(PlayerState.Idle, vm.uiState.value.playerState)
    }

    @Test
    fun trackSelectionHelpers_validateBoundsTypeAndSupport() {
        assertEquals(0 to 1, com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.parseTrackId("1:0:1", 1))
        assertNull(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.parseTrackId("3:0:1", 1))
        assertNull(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.parseTrackId("1:-1:0", 1))
        assertNull(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.parseTrackId("bad", 1))

        assertTrue(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.isTrackSelectionValid(0, 2, 1, 3, true))
        assertFalse(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.isTrackSelectionValid(2, 2, 0, 3, true))
        assertFalse(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.isTrackSelectionValid(0, 2, 3, 3, true))
        assertFalse(com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter.isTrackSelectionValid(0, 2, 0, 3, false))
    }

    private class StubAdapter(
        private val throwOnPrepare: Boolean = false,
        private val throwOnRelease: Boolean = false
    ) : PlayerAdapter {
        private val _audio = MutableStateFlow<List<TrackOption>>(emptyList())
        override val audioTracks: StateFlow<List<TrackOption>> = _audio
        private val _subs = MutableStateFlow<List<TrackOption>>(emptyList())
        override val subtitleTracks: StateFlow<List<TrackOption>> = _subs
        private val _connected = MutableStateFlow(false)
        override val isConnected: StateFlow<Boolean> = _connected

        var preparedUrl: String? = null
        var lastTrackId: String? = null
        var releaseCount = 0

        override fun prepare(url: String, mediaKind: MediaKind) {
            preparedUrl = url
            if (throwOnPrepare) throw IllegalStateException("Simulated prepare failure")
        }

        fun emitReady(audio: List<TrackOption>, subtitles: List<TrackOption>) {
            _audio.value = audio
            _subs.value = subtitles
            _connected.value = true
        }

        override fun togglePlayPause() = Unit

        override fun selectTrack(kind: PlaybackTrackKind, trackId: String) {
            if (_connected.value) lastTrackId = trackId
        }

        override fun release() {
            releaseCount++
            _connected.value = false
            _audio.value = emptyList()
            _subs.value = emptyList()
            if (throwOnRelease) throw IllegalStateException("Simulated release failure")
        }
    }
}

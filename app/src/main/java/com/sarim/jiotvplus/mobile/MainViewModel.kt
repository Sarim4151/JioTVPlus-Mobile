package com.sarim.jiotvplus.mobile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sarim.jiotvplus.mobile.core.storage.UserSettings
import com.sarim.jiotvplus.mobile.feature.auth.AuthFailure
import com.sarim.jiotvplus.mobile.feature.auth.AuthState
import com.sarim.jiotvplus.mobile.feature.auth.OtpRequestResult
import com.sarim.jiotvplus.mobile.feature.auth.OtpVerificationResult
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.catalogue.HomeCatalogue
import com.sarim.jiotvplus.mobile.feature.catalogue.ProgrammeGuide
import com.sarim.jiotvplus.mobile.feature.player.PlaybackAuthorizationResult
import com.sarim.jiotvplus.mobile.feature.player.PlaybackTrackKind
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState
import com.sarim.jiotvplus.mobile.feature.player.PlayerStateMachine
import com.sarim.jiotvplus.mobile.feature.player.TrackOption
import com.sarim.jiotvplus.mobile.feature.player.UrlValidationResult
import com.sarim.jiotvplus.mobile.feature.search.SearchFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
    data class Empty(val title: String, val message: String) : LoadState<Nothing>
    data class Error(val title: String, val message: String, val canRetry: Boolean = true) : LoadState<Nothing>
}

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val homeState: LoadState<HomeCatalogue> = LoadState.Idle,
    val liveChannelsState: LoadState<List<ChannelSummary>> = LoadState.Idle,
    val selectedCategory: String = "All",
    val guideChannel: ChannelSummary? = null,
    val guideState: LoadState<ProgrammeGuide> = LoadState.Idle,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter(),
    val searchState: LoadState<List<ChannelSummary>> = LoadState.Idle,
    val recentSearches: List<String> = emptyList(),
    val favouriteIds: Set<String> = emptySet(),
    val authState: AuthState = AuthState.SignedOut,
    val authMessage: String? = null,
    val activePlayerChannel: ChannelSummary? = null,
    val playerState: PlayerState = PlayerState.Idle,
    val isPlayerConnected: Boolean = false,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList()
)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    private val playerMachine = PlayerStateMachine()
    private var activeAdapter: PlayerAdapter? = null
    private var adapterObserverJob: Job? = null
    private var playbackRequestJob: Job? = null
    private var playbackGeneration: Long = 0L
    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = container.settingsRepository.settings.value,
            favouriteIds = container.favouritesRepository.favouriteIds.value,
            recentSearches = container.preferencesStore.loadRecentSearches()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.favouritesRepository.favouriteIds.collect { ids ->
                _uiState.update { it.copy(favouriteIds = ids) }
            }
        }
        viewModelScope.launch {
            container.settingsRepository.settings.collect { next ->
                val changedMode = next.demoPreviewEnabled != _uiState.value.settings.demoPreviewEnabled
                _uiState.update { it.copy(settings = next) }
                if (changedMode) {
                    refreshAll()
                }
            }
        }
        viewModelScope.launch {
            playerMachine.state.collect { state ->
                _uiState.update { it.copy(playerState = state) }
            }
        }
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(authState = container.authRepository.currentState()) }
        }
        loadHome()
        loadLiveChannels()
        if (_uiState.value.searchQuery.isNotBlank() || _uiState.value.searchFilter != SearchFilter()) {
            executeSearch(_uiState.value.searchQuery)
        }
    }

    fun loadHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(homeState = LoadState.Loading) }
            when (val res = container.activeCatalogue().loadHome()) {
                is CatalogueResult.Success -> {
                    val state = if (res.value.channelsById.isEmpty()) {
                        LoadState.Empty("No catalogue items", "The connected service returned an empty home feed.")
                    } else {
                        LoadState.Ready(res.value)
                    }
                    _uiState.update { it.copy(homeState = state) }
                }
                else -> _uiState.update { it.copy(homeState = mapCatalogueError(res)) }
            }
        }
    }

    fun loadLiveChannels() {
        viewModelScope.launch {
            _uiState.update { it.copy(liveChannelsState = LoadState.Loading) }
            when (val res = container.activeCatalogue().loadLiveChannels()) {
                is CatalogueResult.Success -> {
                    val state = if (res.value.channels.isEmpty()) {
                        LoadState.Empty("Your live guide is waiting", "No authorised channels are available yet.")
                    } else {
                        LoadState.Ready(res.value.channels)
                    }
                    _uiState.update { it.copy(liveChannelsState = state) }
                }
                else -> _uiState.update { it.copy(liveChannelsState = mapCatalogueError(res)) }
            }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun openGuideForChannel(channel: ChannelSummary) {
        _uiState.update { it.copy(guideChannel = channel, guideState = LoadState.Loading) }
        val now = System.currentTimeMillis()
        val end = now + 12 * 60 * 60 * 1000L
        viewModelScope.launch {
            when (val res = container.activeEpg().loadGuide(channel.id, now, end)) {
                is CatalogueResult.Success -> {
                    val next = if (res.value.programmes.isEmpty()) {
                        LoadState.Empty("No schedule yet", "Programme guide data is unavailable for this channel.")
                    } else {
                        LoadState.Ready(res.value)
                    }
                    _uiState.update { it.copy(guideState = next) }
                }
                else -> _uiState.update { it.copy(guideState = mapCatalogueError(res)) }
            }
        }
    }

    fun closeGuide() {
        _uiState.update { it.copy(guideChannel = null, guideState = LoadState.Idle) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        executeSearch(query)
    }

    fun updateSearchFilter(filter: SearchFilter) {
        _uiState.update { it.copy(searchFilter = filter) }
        executeSearch(_uiState.value.searchQuery)
    }

    fun submitSearch() {
        val repo = container.activeSearch()
        repo.recordSearch(_uiState.value.searchQuery)
        _uiState.update { it.copy(recentSearches = repo.recentSearches.value) }
        executeSearch(_uiState.value.searchQuery)
    }

    fun removeRecentSearch(query: String) {
        val repo = container.activeSearch()
        repo.removeSearch(query)
        _uiState.update { it.copy(recentSearches = repo.recentSearches.value) }
    }

    fun clearRecentSearches() {
        val repo = container.activeSearch()
        repo.clearHistory()
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    private fun executeSearch(query: String) {
        val filter = _uiState.value.searchFilter
        if (query.isBlank() && filter.category == null && !filter.freeOnly) {
            _uiState.update { it.copy(searchState = LoadState.Idle) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(searchState = LoadState.Loading) }
            when (val res = container.activeSearch().search(query, filter)) {
                is CatalogueResult.Success -> {
                    val state = if (res.value.channels.isEmpty()) {
                        LoadState.Empty("No matching results", "Try another channel name, programme title, or filter.")
                    } else {
                        LoadState.Ready(res.value.channels)
                    }
                    _uiState.update { it.copy(searchState = state) }
                }
                else -> _uiState.update { it.copy(searchState = mapCatalogueError(res)) }
            }
        }
    }

    fun toggleFavourite(channelId: String) {
        container.favouritesRepository.toggle(channelId)
    }

    fun toggleDemoPreview(enabled: Boolean) {
        container.settingsRepository.update { it.copy(demoPreviewEnabled = enabled) }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        container.settingsRepository.update(transform)
    }

    fun requestOtp(phoneNumber: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authMessage = null) }
            when (val res = container.authRepository.requestOtp(phoneNumber)) {
                is OtpRequestResult.Sent -> _uiState.update {
                    it.copy(authState = AuthState.OtpRequested(res.maskedDestination))
                }
                is OtpRequestResult.Rejected -> _uiState.update {
                    it.copy(
                        authState = AuthState.RecoverableFailure(res.reason),
                        authMessage = describeAuthFailure(res.reason)
                    )
                }
            }
        }
    }

    fun verifyOtp(phoneNumber: String, otp: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authState = AuthState.VerifyingOtp, authMessage = null) }
            when (val res = container.authRepository.verifyOtp(phoneNumber, otp)) {
                is OtpVerificationResult.Authenticated -> _uiState.update {
                    it.copy(authState = AuthState.SignedIn(res.displayLabel))
                }
                is OtpVerificationResult.Rejected -> _uiState.update {
                    it.copy(
                        authState = AuthState.RecoverableFailure(res.reason),
                        authMessage = describeAuthFailure(res.reason)
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            container.authRepository.signOut()
            _uiState.update { it.copy(authState = AuthState.SignedOut, authMessage = null) }
        }
    }

    fun currentPlayerAdapter(): PlayerAdapter? = activeAdapter

    fun openPlayer(channel: ChannelSummary) {
        val requestGeneration = ++playbackGeneration
        cancelPendingPlaybackRequest()
        releasePlayerAdapter()
        _uiState.update {
            it.copy(
                activePlayerChannel = channel,
                isPlayerConnected = false,
                audioTracks = emptyList(),
                subtitleTracks = emptyList()
            )
        }
        playerMachine.beginAuthorization()
        playbackRequestJob = viewModelScope.launch {
            val result = container.playbackRepository.authorize(channel.id)
            if (requestGeneration != playbackGeneration) return@launch
            playerMachine.onAuthorizationResult(result)

            if (result !is PlaybackAuthorizationResult.Authorized || result.authorization.requiresDrm) {
                return@launch
            }

            // Fail closed unless a verified backend resolver supplies an allowed HTTPS stream.
            val stream = container.authorizedStreamResolver.resolve(result.authorization)
            if (requestGeneration != playbackGeneration) return@launch
            if (stream == null) {
                playerMachine.onError(PlayerFailure.UNKNOWN)
                return@launch
            }

            val validation = container.playbackUrlPolicy.validate(stream.url)
            if (validation !is UrlValidationResult.Allowed) {
                playerMachine.onError(PlayerFailure.UNSUPPORTED_FORMAT)
                return@launch
            }

            val factory = container.playerAdapterFactory
            if (factory == null) {
                playerMachine.onError(PlayerFailure.UNKNOWN)
                return@launch
            }

            val adapter = try {
                factory.create(playerMachine, _uiState.value.settings.wifiOnlyHighQuality)
            } catch (_: Exception) {
                if (requestGeneration == playbackGeneration) {
                    playerMachine.onError(PlayerFailure.UNKNOWN)
                }
                return@launch
            }
            if (requestGeneration != playbackGeneration) {
                runCatching { adapter.release() }
                return@launch
            }
            activeAdapter = adapter
            observePlayerAdapter(adapter, requestGeneration)
            try {
                adapter.prepare(validation.normalizedUrl, stream.mediaKind)
            } catch (_: Exception) {
                runCatching { adapter.release() }
                if (activeAdapter === adapter) {
                    adapterObserverJob?.cancel()
                    adapterObserverJob = null
                    activeAdapter = null
                }
                if (requestGeneration == playbackGeneration) {
                    _uiState.update {
                        it.copy(
                            isPlayerConnected = false,
                            audioTracks = emptyList(),
                            subtitleTracks = emptyList()
                        )
                    }
                    playerMachine.onError(PlayerFailure.UNKNOWN)
                }
            }
        }
    }

    private fun observePlayerAdapter(adapter: PlayerAdapter, expectedGeneration: Long) {
        adapterObserverJob?.cancel()
        adapterObserverJob = viewModelScope.launch {
            launch {
                adapter.isConnected.collect { connected ->
                    if (expectedGeneration == playbackGeneration) {
                        _uiState.update { it.copy(isPlayerConnected = connected) }
                    }
                }
            }
            launch {
                adapter.audioTracks.collect { tracks ->
                    if (expectedGeneration == playbackGeneration) {
                        _uiState.update { it.copy(audioTracks = tracks) }
                    }
                }
            }
            launch {
                adapter.subtitleTracks.collect { tracks ->
                    if (expectedGeneration == playbackGeneration) {
                        _uiState.update { it.copy(subtitleTracks = tracks) }
                    }
                }
            }
        }
    }

    fun togglePlayPause() {
        val adapter = activeAdapter ?: return
        if (!_uiState.value.isPlayerConnected) return
        adapter.togglePlayPause()
    }

    fun selectTrack(kind: PlaybackTrackKind, trackId: String) {
        val adapter = activeAdapter ?: return
        if (!_uiState.value.isPlayerConnected) return
        adapter.selectTrack(kind, trackId)
    }

    fun closePlayer() {
        playbackGeneration++
        cancelPendingPlaybackRequest()
        releasePlayerAdapter()
        playerMachine.reset()
        _uiState.update {
            it.copy(
                activePlayerChannel = null,
                isPlayerConnected = false,
                audioTracks = emptyList(),
                subtitleTracks = emptyList()
            )
        }
    }

    private fun cancelPendingPlaybackRequest() {
        playbackRequestJob?.cancel()
        playbackRequestJob = null
    }

    private fun releasePlayerAdapter() {
        val observer = adapterObserverJob
        val adapter = activeAdapter
        try {
            observer?.cancel()
            if (adapter != null) {
                runCatching { adapter.release() }
            }
        } finally {
            adapterObserverJob = null
            activeAdapter = null
        }
    }

    override fun onCleared() {
        playbackGeneration++
        cancelPendingPlaybackRequest()
        releasePlayerAdapter()
        super.onCleared()
    }

    private fun mapCatalogueError(result: CatalogueResult<*>): LoadState.Error = when (result) {
        CatalogueResult.AuthenticationRequired -> LoadState.Error(
            "Sign-in required",
            "Connect an authorized account before loading live channels."
        )
        CatalogueResult.AccessDenied -> LoadState.Error(
            "Access restricted",
            "Your account does not currently have access to this catalogue."
        )
        CatalogueResult.UnsupportedDevice -> LoadState.Error(
            "Device not authorized",
            "The service has not authorized this phone client for catalogue access."
        )
        CatalogueResult.NetworkFailure -> LoadState.Error(
            "Network unavailable",
            "Check your connection and try again."
        )
        else -> LoadState.Error(
            "Service not connected",
            "No live backend is configured yet. Enable Demo Preview Mode in Settings to inspect the full UI with sanitized fixtures."
        )
    }

    private fun describeAuthFailure(reason: AuthFailure): String = when (reason) {
        AuthFailure.INVALID_INPUT -> "Enter a valid 10-digit mobile number or OTP."
        AuthFailure.INVALID_OR_EXPIRED_OTP -> "The OTP was invalid or has expired."
        AuthFailure.RATE_LIMITED -> "Too many attempts. Please wait before trying again."
        AuthFailure.NETWORK_UNAVAILABLE -> "Network unavailable. Check your connection."
        AuthFailure.SERVICE_UNAVAILABLE -> "Authentication backend is not authorized or configured for this client."
        AuthFailure.SESSION_EXPIRED -> "Your session has expired. Please sign in again."
        AuthFailure.UNSUPPORTED_DEVICE -> "This device is not authorized by the service."
        AuthFailure.UNKNOWN -> "Could not complete authentication."
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}

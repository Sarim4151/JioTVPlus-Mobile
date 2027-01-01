package com.sarim.jiotvplus.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamMobileTheme
import com.sarim.jiotvplus.mobile.ui.screens.*

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LIVE("Live TV", Icons.Rounded.LiveTv),
    SEARCH("Search", Icons.Rounded.Search),
    SAVED("My List", Icons.Rounded.Favorite),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContainer = (application as StreamMobileApplication).container
        setContent {
            StreamMobileTheme {
                val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(appContainer))
                StreamMobileRoot(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamMobileRoot(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = StreamColors.Ink,
            bottomBar = {
                NavigationBar(
                    containerColor = StreamColors.NavBar,
                    contentColor = StreamColors.TextPrimary,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 10.5.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StreamColors.Lime,
                                selectedTextColor = StreamColors.Lime,
                                indicatorColor = StreamColors.LimeSoft,
                                unselectedIconColor = StreamColors.TextMuted,
                                unselectedTextColor = StreamColors.TextMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(StreamColors.Ink)
            ) {
                StreamHeader(
                    tab = selectedTab,
                    demoActive = state.settings.demoPreviewEnabled,
                    onOpenSettings = { selectedTab = AppTab.SETTINGS }
                )
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        homeState = state.homeState,
                        demoPreviewEnabled = state.settings.demoPreviewEnabled,
                        onOpenLive = { selectedTab = AppTab.LIVE },
                        onOpenSearch = { selectedTab = AppTab.SEARCH },
                        onOpenSettings = { selectedTab = AppTab.SETTINGS },
                        onChannelClick = viewModel::openPlayer,
                        onRetry = viewModel::loadHome
                    )
                    AppTab.LIVE -> LiveScreen(
                        channelsState = state.liveChannelsState,
                        selectedCategory = state.selectedCategory,
                        favouriteIds = state.favouriteIds,
                        use24HourClock = state.settings.use24HourClock,
                        onSelectCategory = viewModel::selectCategory,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onOpenGuide = viewModel::openGuideForChannel,
                        onPlayChannel = viewModel::openPlayer,
                        onRetry = viewModel::loadLiveChannels
                    )
                    AppTab.SEARCH -> SearchScreen(
                        query = state.searchQuery,
                        filter = state.searchFilter,
                        searchState = state.searchState,
                        recentSearches = state.recentSearches,
                        favouriteIds = state.favouriteIds,
                        use24HourClock = state.settings.use24HourClock,
                        onQueryChange = viewModel::updateSearchQuery,
                        onFilterChange = viewModel::updateSearchFilter,
                        onSubmitSearch = viewModel::submitSearch,
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecent = viewModel::clearRecentSearches,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onOpenGuide = viewModel::openGuideForChannel,
                        onPlayChannel = viewModel::openPlayer
                    )
                    AppTab.SAVED -> SavedScreen(
                        channelsState = state.liveChannelsState,
                        favouriteIds = state.favouriteIds,
                        use24HourClock = state.settings.use24HourClock,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onOpenGuide = viewModel::openGuideForChannel,
                        onPlayChannel = viewModel::openPlayer
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        settings = state.settings,
                        authState = state.authState,
                        authMessage = state.authMessage,
                        onToggleDemoPreview = viewModel::toggleDemoPreview,
                        onUpdateSettings = viewModel::updateSettings,
                        onRequestOtp = viewModel::requestOtp,
                        onVerifyOtp = viewModel::verifyOtp,
                        onSignOut = viewModel::signOut
                    )
                }
            }
        }

        state.guideChannel?.let { channel ->
            ModalBottomSheet(
                onDismissRequest = viewModel::closeGuide,
                containerColor = StreamColors.SurfaceLow
            ) {
                EpgSheetContent(
                    channel = channel,
                    guideState = state.guideState,
                    use24HourClock = state.settings.use24HourClock,
                    onClose = viewModel::closeGuide
                )
            }
        }

        state.activePlayerChannel?.let { channel ->
            PlayerScreen(
                channel = channel,
                playerState = state.playerState,
                playerAdapter = viewModel.currentPlayerAdapter(),
                isPlayerConnected = state.isPlayerConnected,
                audioTracks = state.audioTracks,
                subtitleTracks = state.subtitleTracks,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSelectTrack = viewModel::selectTrack,
                onRetry = { viewModel.openPlayer(channel) },
                onClose = viewModel::closePlayer
            )
        }
    }
}

@Composable
private fun StreamHeader(
    tab: AppTab,
    demoActive: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (demoActive) "STREAM • DEMO PREVIEW" else "STREAM",
                color = if (demoActive) StreamColors.Teal else StreamColors.Lime,
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = tab.label,
                color = StreamColors.TextPrimary,
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Surface(
            onClick = onOpenSettings,
            shape = CircleShape,
            color = StreamColors.SurfaceHigh,
            border = BorderStroke(1.dp, StreamColors.Line),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("S", color = StreamColors.Lime, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

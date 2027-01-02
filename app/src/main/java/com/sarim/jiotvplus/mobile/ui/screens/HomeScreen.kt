package com.sarim.jiotvplus.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.jiotvplus.mobile.LoadState
import com.sarim.jiotvplus.mobile.core.ui.components.*
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.catalogue.DemoCatalogueFixtures
import com.sarim.jiotvplus.mobile.feature.catalogue.HomeCatalogue

@Composable
fun HomeScreen(
    homeState: LoadState<HomeCatalogue>,
    demoPreviewEnabled: Boolean,
    onOpenLive: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onChannelClick: (ChannelSummary) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        HeroCard(
            demoPreviewEnabled = demoPreviewEnabled,
            onExploreLive = onOpenLive
        )

        if (demoPreviewEnabled) {
            StatusBanner(
                title = "Demo Preview Mode active",
                message = DemoCatalogueFixtures.NOTICE,
                accent = StreamColors.Teal,
                actionLabel = "Settings",
                onAction = onOpenSettings,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        } else {
            StatusBanner(
                title = "Service not connected",
                message = "No live backend is configured. Open Settings to toggle sanitized Demo Preview fixtures.",
                accent = StreamColors.Amber,
                actionLabel = "Preview",
                onAction = onOpenSettings,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(eyebrow = "Discover", title = "Jump right in")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.LiveTv,
                    title = "Live TV",
                    subtitle = "Channels & guide",
                    tint = StreamColors.Teal,
                    onClick = onOpenLive
                )
                QuickTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Search,
                    title = "Find a show",
                    subtitle = "Search catalogue",
                    tint = StreamColors.Lime,
                    onClick = onOpenSearch
                )
            }
        }

        when (homeState) {
            LoadState.Idle, LoadState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = StreamColors.Lime, strokeWidth = 2.5.dp)
                }
            }
            is LoadState.Ready -> {
                homeState.data.sections.forEach { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            eyebrow = if (demoPreviewEnabled) "Preview shelf" else "Live shelf",
                            title = section.title,
                            actionLabel = "See all",
                            onAction = onOpenLive,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(section.channelIds, key = { "${section.id}-$it" }) { id ->
                                val channel = homeState.data.channelsById[id] ?: return@items
                                FeaturedChannelCard(
                                    channel = channel,
                                    onClick = { onChannelClick(channel) }
                                )
                            }
                        }
                    }
                }
            }
            is LoadState.Empty -> StatePanel(
                icon = Icons.Rounded.LiveTv,
                title = homeState.title,
                description = homeState.message,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            is LoadState.Error -> StatePanel(
                icon = Icons.Rounded.CloudOff,
                title = homeState.title,
                description = homeState.message,
                accent = StreamColors.Amber,
                actionLabel = if (homeState.canRetry) "Retry" else null,
                onAction = if (homeState.canRetry) onRetry else null,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun HeroCard(demoPreviewEnabled: Boolean, onExploreLive: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(236.dp)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF284336),
                        Color(0xFF172C31),
                        Color(0xFF121A24),
                        Color(0xFF0E121A)
                    )
                ),
                RoundedCornerShape(28.dp)
            )
            .padding(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0x331E2B20),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, StreamColors.LimeBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = if (demoPreviewEnabled) "PREVIEW FIXTURES" else "PHONE-FIRST BUILD",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        color = StreamColors.Lime,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StreamColors.Lime, modifier = Modifier.size(20.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Your screen.\nYour channels.",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Button(
                    onClick = onExploreLive,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StreamColors.Lime),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text("Explore Live TV", color = StreamColors.OnLime, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StreamColors.OnLime, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun FeaturedChannelCard(channel: ChannelSummary, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(196.dp)
            .clickable(onClick = onClick),
        color = StreamColors.SurfaceLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, StreamColors.Line)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChannelMonogram(name = channel.name)
                AccessBadge(channel.access)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = StreamColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.currentProgramme?.title ?: channel.category ?: "Schedule unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = StreamColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(114.dp),
        color = StreamColors.SurfaceLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, StreamColors.Line)
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = StreamColors.TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StreamColors.TextMuted, maxLines = 1)
            }
        }
    }
}

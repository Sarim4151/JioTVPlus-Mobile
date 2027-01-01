package com.sarim.jiotvplus.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.jiotvplus.mobile.LoadState
import com.sarim.jiotvplus.mobile.core.ui.components.*
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.catalogue.ProgrammeGuide
import com.sarim.jiotvplus.mobile.feature.epg.EpgTimeUtils
import java.time.ZoneId

@Composable
fun LiveScreen(
    channelsState: LoadState<List<ChannelSummary>>,
    selectedCategory: String,
    favouriteIds: Set<String>,
    use24HourClock: Boolean,
    onSelectCategory: (String) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onOpenGuide: (ChannelSummary) -> Unit,
    onPlayChannel: (ChannelSummary) -> Unit,
    onRetry: () -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }

    val categories = remember(channelsState) {
        val loaded = (channelsState as? LoadState.Ready)?.data.orEmpty()
        listOf("All", "Favourites") + loaded.mapNotNull { it.category }.distinct().sorted()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { category ->
                    FilterPill(
                        label = category,
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) }
                    )
                }
            }
        }

        when (channelsState) {
            LoadState.Idle, LoadState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StreamColors.Lime, strokeWidth = 2.5.dp)
                }
            }
            is LoadState.Ready -> {
                val filtered = channelsState.data.filter { channel ->
                    when (selectedCategory) {
                        "All" -> true
                        "Favourites" -> favouriteIds.contains(channel.id)
                        else -> channel.category.equals(selectedCategory, ignoreCase = true)
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        StatePanel(
                            icon = Icons.Rounded.FilterListOff,
                            title = "No channels in $selectedCategory",
                            description = "Try another category or save channels to your favourites."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { channel ->
                        ChannelRowCard(
                            channel = channel,
                            isFavourite = favouriteIds.contains(channel.id),
                            nowEpochMillis = now,
                            zoneId = zoneId,
                            use24HourClock = use24HourClock,
                            onToggleFavourite = { onToggleFavourite(channel.id) },
                            onOpenGuide = { onOpenGuide(channel) },
                            onPlay = { onPlayChannel(channel) }
                        )
                    }
                }
            }
            is LoadState.Empty -> item {
                StatePanel(icon = Icons.Rounded.LiveTv, title = channelsState.title, description = channelsState.message)
            }
            is LoadState.Error -> item {
                StatePanel(
                    icon = Icons.Rounded.CloudOff,
                    title = channelsState.title,
                    description = channelsState.message,
                    accent = StreamColors.Amber,
                    actionLabel = if (channelsState.canRetry) "Retry" else null,
                    onAction = if (channelsState.canRetry) onRetry else null
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ChannelRowCard(
    channel: ChannelSummary,
    isFavourite: Boolean,
    nowEpochMillis: Long,
    zoneId: ZoneId,
    use24HourClock: Boolean,
    onToggleFavourite: () -> Unit,
    onOpenGuide: () -> Unit,
    onPlay: () -> Unit
) {
    val current = channel.currentProgramme
    val progress = current?.let { EpgTimeUtils.progressFraction(it, nowEpochMillis) } ?: 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        color = StreamColors.SurfaceLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, StreamColors.Line)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChannelMonogram(name = channel.name)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = StreamColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        AccessBadge(channel.access)
                    }
                    Text(
                        text = current?.title ?: channel.unavailableMessage ?: "No programme info",
                        style = MaterialTheme.typography.bodySmall,
                        color = StreamColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (current != null) {
                        Text(
                            text = EpgTimeUtils.formatTimeRange(current, zoneId, use24HourClock),
                            fontSize = 10.5.sp,
                            color = StreamColors.TextMuted
                        )
                    }
                }
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Toggle favourite",
                        tint = if (isFavourite) StreamColors.Lime else StreamColors.TextMuted
                    )
                }
            }

            if (current != null && progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = StreamColors.Lime,
                    trackColor = StreamColors.Line
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = channel.category ?: "General",
                    fontSize = 10.5.sp,
                    color = StreamColors.TextMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onOpenGuide, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = StreamColors.Teal, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guide", color = StreamColors.Teal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun EpgSheetContent(
    channel: ChannelSummary,
    guideState: LoadState<ProgrammeGuide>,
    use24HourClock: Boolean,
    onClose: () -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("PROGRAMME GUIDE", style = MaterialTheme.typography.labelSmall, color = StreamColors.Lime)
                Text(channel.name, style = MaterialTheme.typography.titleLarge, color = StreamColors.TextPrimary)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close guide", tint = StreamColors.TextSecondary)
            }
        }

        when (guideState) {
            LoadState.Idle, LoadState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = StreamColors.Lime) }
            is LoadState.Ready -> {
                val slots = EpgTimeUtils.toSlots(guideState.data.programmes, now)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(slots) { slot ->
                        Surface(
                            color = if (slot.isLiveNow) StreamColors.LimeSoft else StreamColors.SurfaceMid,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (slot.isLiveNow) StreamColors.LimeBorder else StreamColors.Line
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = EpgTimeUtils.formatTimeRange(slot.programme, zoneId, use24HourClock),
                                        fontSize = 11.sp,
                                        color = if (slot.isLiveNow) StreamColors.Lime else StreamColors.Teal,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (slot.isLiveNow) {
                                        Text("ON NOW", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = StreamColors.Lime)
                                    }
                                }
                                Text(slot.programme.title, style = MaterialTheme.typography.titleMedium, color = StreamColors.TextPrimary)
                                slot.programme.description?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = StreamColors.TextMuted)
                                }
                            }
                        }
                    }
                }
            }
            is LoadState.Empty -> StatePanel(Icons.Rounded.Schedule, guideState.title, guideState.message)
            is LoadState.Error -> StatePanel(Icons.Rounded.CloudOff, guideState.title, guideState.message, accent = StreamColors.Amber)
        }
        Spacer(Modifier.height(16.dp))
    }
}

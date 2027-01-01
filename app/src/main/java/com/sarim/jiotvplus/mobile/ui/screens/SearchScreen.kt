package com.sarim.jiotvplus.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sarim.jiotvplus.mobile.LoadState
import com.sarim.jiotvplus.mobile.core.ui.components.FilterPill
import com.sarim.jiotvplus.mobile.core.ui.components.SectionHeader
import com.sarim.jiotvplus.mobile.core.ui.components.StatePanel
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.search.SearchFilter
import java.time.ZoneId

@Composable
fun SearchScreen(
    query: String,
    filter: SearchFilter,
    searchState: LoadState<List<ChannelSummary>>,
    recentSearches: List<String>,
    favouriteIds: Set<String>,
    use24HourClock: Boolean,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onSubmitSearch: () -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onToggleFavourite: (String) -> Unit,
    onOpenGuide: (ChannelSummary) -> Unit,
    onPlayChannel: (ChannelSummary) -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }
    val categories = listOf("News", "Sports", "Movies", "Documentary", "Kids")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search channels or programmes", color = StreamColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = StreamColors.Lime) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = StreamColors.TextMuted)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StreamColors.Lime,
                    unfocusedBorderColor = StreamColors.Line,
                    focusedContainerColor = StreamColors.SurfaceLow,
                    unfocusedContainerColor = StreamColors.SurfaceLow,
                    cursorColor = StreamColors.Lime,
                    focusedTextColor = StreamColors.TextPrimary,
                    unfocusedTextColor = StreamColors.TextPrimary
                )
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterPill(
                        label = "Free only",
                        selected = filter.freeOnly,
                        onClick = { onFilterChange(filter.copy(freeOnly = !filter.freeOnly)) }
                    )
                }
                items(categories) { cat ->
                    val selected = filter.category.equals(cat, ignoreCase = true)
                    FilterPill(
                        label = cat,
                        selected = selected,
                        onClick = { onFilterChange(filter.copy(category = if (selected) null else cat)) }
                    )
                }
            }
        }

        if (query.isBlank() && filter == SearchFilter() && recentSearches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        eyebrow = "History",
                        title = "Recent searches",
                        actionLabel = "Clear",
                        onAction = onClearRecent
                    )
                    recentSearches.forEach { term ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onQueryChange(term) },
                            color = StreamColors.SurfaceLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StreamColors.Line)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = StreamColors.TextMuted, modifier = Modifier.size(18.dp))
                                Text(term, color = StreamColors.TextPrimary, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { onRemoveRecent(term) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = StreamColors.TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        when (searchState) {
            LoadState.Idle -> item {
                StatePanel(
                    icon = Icons.Rounded.Search,
                    title = "Start with a search",
                    description = "Search channels and programmes across your authorised catalogue, or toggle Demo Preview Mode in Settings."
                )
            }
            LoadState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StreamColors.Lime, strokeWidth = 2.5.dp)
                }
            }
            is LoadState.Ready -> items(searchState.data, key = { it.id }) { channel ->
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
            is LoadState.Empty -> item {
                StatePanel(Icons.Rounded.SearchOff, searchState.title, searchState.message)
            }
            is LoadState.Error -> item {
                StatePanel(Icons.Rounded.CloudOff, searchState.title, searchState.message, accent = StreamColors.Amber)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

package com.sarim.jiotvplus.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF080A0F)
private val SurfaceLow = Color(0xFF10141C)
private val SurfaceHigh = Color(0xFF171D27)
private val Line = Color(0xFF252D39)
private val TextPrimary = Color(0xFFF4F6FA)
private val TextMuted = Color(0xFF929CAB)
private val Lime = Color(0xFFC6F36B)
private val Teal = Color(0xFF8BE0D1)

private enum class AppTab(val label: String, val glyph: String, val subtitle: String) {
    HOME("Home", "⌂", "Your entertainment, in one place"),
    LIVE("Live TV", "◉", "Browse live channels"),
    SEARCH("Search", "⌕", "Find something to watch"),
    SAVED("My List", "♡", "Your saved favourites")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StreamMobileApp() }
    }
}

@Composable
private fun StreamMobileApp() {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lime,
            onPrimary = Color(0xFF11170A),
            background = Ink,
            onBackground = TextPrimary,
            surface = SurfaceLow,
            onSurface = TextPrimary,
            secondary = Teal
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF0D1118),
                    contentColor = TextPrimary,
                    tonalElevation = 0.dp
                ) {
                    AppTab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = {
                                Text(
                                    tab.glyph,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Lime,
                                selectedTextColor = Lime,
                                indicatorColor = Color(0xFF27321C),
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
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
                    .background(Ink)
            ) {
                ScreenHeader(tab = selectedTab)
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        onOpenLive = { selectedTab = AppTab.LIVE },
                        onOpenSearch = { selectedTab = AppTab.SEARCH }
                    )
                    AppTab.LIVE -> LiveScreen()
                    AppTab.SEARCH -> SearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )
                    AppTab.SAVED -> SavedScreen()
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(tab: AppTab) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 20.dp, top = 17.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "STREAM",
                color = Lime,
                fontSize = 10.sp,
                letterSpacing = 3.2.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                tab.label,
                color = TextPrimary,
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = CircleShape,
            color = SurfaceHigh,
            border = BorderStroke(1.dp, Line),
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("S", color = Lime, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpenLive: () -> Unit, onOpenSearch: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(23.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(248.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF344C3C),
                            Color(0xFF1D3437),
                            Color(0xFF18212D),
                            Color(0xFF151923)
                        )
                    ),
                    RoundedCornerShape(28.dp)
                )
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewPill()
                    Text("✦", color = Color(0xFFD9F6A0), fontSize = 23.sp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "A BETTER WAY TO WATCH",
                        color = Color(0xFFD7EBCB),
                        fontSize = 10.sp,
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Your screen.\nYour channels.",
                        color = Color.White,
                        fontSize = 31.sp,
                        lineHeight = 35.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = onOpenLive,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Lime),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("Explore Live TV", color = Color(0xFF11170A), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("→", color = Color(0xFF11170A), fontSize = 17.sp)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            SectionTitle("Pick up where you left off", "Continue watching")
            EmptyPanel(
                glyph = "▷",
                title = "Nothing playing yet",
                description = "Your recently watched programmes will appear here when an authorised catalogue is connected."
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            SectionTitle("Made for the big moments", "Discover")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DiscoverTile(
                    modifier = Modifier.weight(1f),
                    glyph = "◉",
                    title = "Live TV",
                    subtitle = "Channels & guide",
                    tint = Teal,
                    onClick = onOpenLive
                )
                DiscoverTile(
                    modifier = Modifier.weight(1f),
                    glyph = "⌕",
                    title = "Find a show",
                    subtitle = "Search catalogue",
                    tint = Lime,
                    onClick = onOpenSearch
                )
            }
        }

        ConnectionNotice()
    }
}

@Composable
private fun LiveScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "Your channels, organised for your phone.",
            color = TextMuted,
            fontSize = 14.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CategoryChip("All channels", selected = true)
            CategoryChip("Favourites")
            CategoryChip("Guide")
        }
        EmptyPanel(
            glyph = "◉",
            title = "Your live guide is waiting",
            description = "No channel list is connected yet. Channels will appear here only after the service returns an authorised catalogue for this device."
        )
        ConnectionNotice()
    }
}

@Composable
private fun SearchScreen(query: String, onQueryChange: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "Search channels and programmes.",
            color = TextMuted,
            fontSize = 14.sp
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search your catalogue", color = TextMuted) },
            leadingIcon = { Text("⌕", color = Lime, fontSize = 22.sp) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Lime,
                unfocusedBorderColor = Line,
                focusedContainerColor = SurfaceLow,
                unfocusedContainerColor = SurfaceLow,
                cursorColor = Lime,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )
        EmptyPanel(
            glyph = "⌕",
            title = if (query.isBlank()) "Start with a search" else "Catalogue not connected",
            description = if (query.isBlank()) {
                "Search will find channels, films and programmes once your authorised catalogue is available."
            } else {
                "Your search is ready, but there are no service results to show yet. No sample results are being passed off as real content."
            }
        )
    }
}

@Composable
private fun SavedScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "Keep the channels and programmes you love close.",
            color = TextMuted,
            fontSize = 14.sp
        )
        EmptyPanel(
            glyph = "♡",
            title = "Your list is empty",
            description = "Saved channels and programmes will show up here after favourites are connected to your account."
        )
    }
}

@Composable
private fun SectionTitle(title: String, eyebrow: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            eyebrow.uppercase(),
            color = Lime,
            fontSize = 9.sp,
            letterSpacing = 1.7.sp,
            fontWeight = FontWeight.Bold
        )
        Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PreviewPill() {
    Surface(
        color = Color(0x33202A20),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color(0x557FAD72))
    ) {
        Text(
            "DESIGN PREVIEW",
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            color = Color(0xFFE1F4D4),
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean = false) {
    Surface(
        color = if (selected) Color(0xFF28351D) else SurfaceLow,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (selected) Color(0xFF536D37) else Line)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            color = if (selected) Lime else TextMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyPanel(glyph: String, title: String, description: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Line)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 19.dp, vertical = 21.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                color = Color(0xFF202A1B),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(glyph, color = Lime, fontSize = 21.sp)
                }
            }
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun DiscoverTile(
    modifier: Modifier = Modifier,
    glyph: String,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(124.dp),
        color = SurfaceLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Line)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(glyph, color = tint, fontSize = 22.sp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ConnectionNotice() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        color = Color(0xFF151B22),
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, Line)
    ) {
        Row(
            modifier = Modifier.padding(15.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(Color(0xFFE7B86A), CircleShape)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Service not connected", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "This build is a UI foundation. Sign-in, catalogue and playback are not active.",
                    color = TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

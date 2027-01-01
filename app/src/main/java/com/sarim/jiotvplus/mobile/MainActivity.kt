package com.sarim.jiotvplus.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090B10)
private val Panel = Color(0xFF171B24)
private val PanelRaised = Color(0xFF202632)
private val Accent = Color(0xFFB8F36B)
private val Muted = Color(0xFF9AA3B2)

private enum class AppTab(val title: String, val symbol: String) {
    HOME("Home", "⌂"),
    LIVE("Live", "◉"),
    SEARCH("Search", "⌕"),
    SAVED("My List", "♡")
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

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Accent,
            onPrimary = Color(0xFF10140A),
            onBackground = Color(0xFFF4F5F7),
            onSurface = Color(0xFFF4F5F7)
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF11151D),
                    contentColor = Color.White
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.symbol, fontSize = 21.sp) },
                            label = { Text(tab.title) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                indicatorColor = Color(0xFF27311C),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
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
            ) {
                TopBar(title = selectedTab.title)
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(onOpenLive = { selectedTab = AppTab.LIVE })
                    AppTab.LIVE -> LiveScreen()
                    AppTab.SEARCH -> SearchScreen()
                    AppTab.SAVED -> SavedScreen()
                }
            }
        }
    }
}

@Composable
private fun TopBar(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "STREAM MOBILE",
                color = Accent,
                fontSize = 10.sp,
                letterSpacing = 2.4.sp,
                fontWeight = FontWeight.Bold
            )
            Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
        Surface(
            shape = CircleShape,
            color = PanelRaised,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("S", color = Accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpenLive: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(236.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF40543C),
                            Color(0xFF24352F),
                            Color(0xFF171D27)
                        )
                    ),
                    RoundedCornerShape(26.dp)
                )
                .padding(22.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "YOUR ENTERTAINMENT SPACE",
                    color = Accent,
                    fontSize = 10.sp,
                    letterSpacing = 1.8.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Find your\nnext favourite.",
                    fontSize = 31.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onOpenLive,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text("Explore live TV", color = Color(0xFF10140A), fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionHeading("Continue watching")
        EmptyContentCard(
            title = "Your watch history will appear here",
            message = "Sign in and connect an authorised service to see your recent viewing."
        )

        Spacer(Modifier.height(22.dp))
        SectionHeading("Discover")
        ServiceStatusCard(onOpenLive = onOpenLive)
    }
}

@Composable
private fun LiveScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StatusPill("LIVE TV · NOT CONNECTED")
        Text(
            "Your channels,\none place.",
            fontSize = 30.sp,
            lineHeight = 35.sp,
            fontWeight = FontWeight.Bold
        )
        EmptyContentCard(
            title = "No channel list yet",
            message = "The channel catalogue will appear after a supported mobile sign-in and service response are verified."
        )
        Text(
            "We won't display sample channels as real broadcasts.",
            color = Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SearchScreen() {
    var query by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("What would you like to watch?", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search channels and programmes") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { query = "" }) { Text("Clear") }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent,
                cursorColor = Accent,
                unfocusedBorderColor = Color(0xFF343C49)
            )
        )
        EmptyContentCard(
            title = if (query.isBlank()) "Search is waiting for the catalogue" else "No connected results",
            message = if (query.isBlank()) {
                "Connect a supported service before searching its channel and programme catalogue."
            } else {
                "Search results will be shown here once the authorised catalogue is available."
            }
        )
    }
}

@Composable
private fun SavedScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Keep your favourites close.", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        EmptyContentCard(
            title = "Your list is empty",
            message = "Channels and programmes you save will be collected here when catalogue access is connected."
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        title,
        modifier = Modifier.padding(horizontal = 20.dp),
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun StatusPill(text: String) {
    Surface(
        color = Color(0xFF242B20),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            color = Accent,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyContentCard(title: String, message: String) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun ServiceStatusCard(onOpenLive: () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusPill("SERVICE NOT CONNECTED")
            Text("Live channels and on-demand content", fontWeight = FontWeight.SemiBold)
            Text(
                "The app shell is ready. Service integration will be added only after supported phone authentication, catalogue access and playback rules are confirmed.",
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            TextButton(onClick = onOpenLive, contentPadding = PaddingValues(0.dp)) {
                Text("Open Live TV", color = Accent)
            }
        }
    }
}

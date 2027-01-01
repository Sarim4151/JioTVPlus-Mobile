package com.sarim.jiotvplus.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
private val Accent = Color(0xFFB8F36B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StreamMobileApp() }
    }
}

@Composable
private fun StreamMobileApp() {
    var selected by remember { mutableStateOf("Home") }
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink, surface = Panel, primary = Accent,
            onPrimary = Color(0xFF10140A), onBackground = Color(0xFFF4F5F7),
            onSurface = Color(0xFFF4F5F7)
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF11151D)) {
                    listOf("Home", "Live", "Search", "My List").forEach { item ->
                        NavigationBarItem(
                            selected = selected == item,
                            onClick = { selected = item },
                            icon = { Text(when (item) { "Home" -> "⌂"; "Live" -> "◉"; "Search" -> "⌕"; else -> "♡" }, fontSize = 20.sp) },
                            label = { Text(item) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent, selectedTextColor = Accent,
                                indicatorColor = Color(0xFF27311C),
                                unselectedIconColor = Color(0xFF89909D),
                                unselectedTextColor = Color(0xFF89909D)
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("STREAM", color = Accent, fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                        Text(selected, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = RoundedCornerShape(50), color = Panel) {
                        Text("S", modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = Accent, fontWeight = FontWeight.Bold)
                    }
                }
                if (selected == "Home") HomeContent() else PlaceholderContent(selected)
            }
        }
    }
}

@Composable
private fun HomeContent() {
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(220.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF354638), Color(0xFF17232B), Color(0xFF171B24))), RoundedCornerShape(26.dp))
                .padding(20.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column {
                Text("YOUR NEXT WATCH", color = Accent, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Stories worth\nstaying in for.", fontSize = 29.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Accent), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                    Text("Explore", color = Color(0xFF10140A), fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Pick up where you left off", modifier = Modifier.padding(horizontal = 20.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(listOf("Continue watching", "Recently played", "Your favourites")) { label ->
                Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.width(230.dp).height(112.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(label, color = Color(0xFFB7BECA), fontSize = 12.sp)
                        Text("Content will appear here", color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Discover", modifier = Modifier.padding(horizontal = 20.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("Live channels, films and series will be connected after service/API compatibility is verified.",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp), color = Color(0xFF9AA2AF), fontSize = 13.sp)
    }
}

@Composable
private fun PlaceholderContent(section: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text("$section experience is being built.", color = Color(0xFFADB5C2), fontSize = 16.sp)
    }
}

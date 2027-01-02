package com.sarim.jiotvplus.mobile.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlaybackTrackKind
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState
import com.sarim.jiotvplus.mobile.feature.player.TrackOption

/**
 * Full-screen Media3 player shell.
 *
 * Honesty invariants:
 * - Renders PlayerView and playback controls ONLY when an authorized Media3
 *   adapter is actually connected.
 * - Never pretends a stream is playing during denied, unconfigured, or DRM-blocked states.
 */
@Composable
fun PlayerScreen(
    channel: ChannelSummary,
    playerState: PlayerState,
    playerAdapter: PlayerAdapter?,
    isPlayerConnected: Boolean,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    onTogglePlayPause: () -> Unit,
    onSelectTrack: (PlaybackTrackKind, String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isLandscape by remember { mutableStateOf(false) }
    var showTrackDialog by remember { mutableStateOf(false) }
    val exoPlayer = (playerAdapter as? Media3PlayerAdapter)?.player

    DisposableEffect(isLandscape) {
        val activity = context as? Activity
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (exoPlayer != null && isPlayerConnected) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                    }
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0A0D12), Color(0xFF050608), Color(0xFF0A0D12))
                        )
                    )
            )
        }

        // Center status overlay whenever no frame is actively playing
        if (!isPlayerConnected || playerState !is PlayerState.Playing) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (playerState) {
                    PlayerState.Idle,
                    PlayerState.Authorizing -> {
                        CircularProgressIndicator(color = StreamColors.Lime, strokeWidth = 2.5.dp)
                        Text(
                            text = "Checking playback authorization...",
                            color = StreamColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    PlayerState.Preparing,
                    PlayerState.Buffering -> {
                        CircularProgressIndicator(color = StreamColors.Lime, strokeWidth = 2.5.dp)
                        Text(
                            text = if (isPlayerConnected) {
                                if (playerState == PlayerState.Preparing) "Preparing authorized stream..." else "Buffering..."
                            } else {
                                "No player connected."
                            },
                            color = StreamColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    is PlayerState.Failed -> {
                        Surface(
                            color = StreamColors.AmberBg,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, StreamColors.Amber.copy(alpha = 0.35f)),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playerState.reason == PlayerFailure.NETWORK) {
                                        Icons.Rounded.WifiOff
                                    } else {
                                        Icons.Rounded.Lock
                                    },
                                    contentDescription = null,
                                    tint = StreamColors.Amber,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = failureTitle(playerState.reason),
                            style = MaterialTheme.typography.titleLarge,
                            color = StreamColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = failureMessage(playerState.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = StreamColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(12.dp)) {
                                Text("Back", color = StreamColors.TextPrimary)
                            }
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StreamColors.Lime)
                            ) {
                                Text("Retry", color = StreamColors.OnLime, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    PlayerState.Playing -> Unit
                    PlayerState.Paused -> if (isPlayerConnected) {
                        Icon(
                            Icons.Rounded.PauseCircle,
                            contentDescription = "Paused",
                            tint = StreamColors.TextSecondary,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    PlayerState.Ended -> if (isPlayerConnected) {
                        Text("Playback ended", color = StreamColors.TextSecondary)
                    }
                }
            }
        }

        // Top bar (always available for back + orientation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(color = Color(0x88000000), shape = CircleShape) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
                Column {
                    Text(channel.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    channel.currentProgramme?.title?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = StreamColors.TextSecondary)
                    }
                }
            }
            Surface(color = Color(0x88000000), shape = CircleShape) {
                IconButton(onClick = { isLandscape = !isLandscape }) {
                    Icon(
                        imageVector = if (isLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Toggle orientation",
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom playback controls ONLY when a real Media3 player is connected
        if (isPlayerConnected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color(0x88000000), shape = CircleShape) {
                    IconButton(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (playerState == PlayerState.Playing) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = "Play or pause",
                            tint = StreamColors.Lime
                        )
                    }
                }
                if (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty()) {
                    TextButton(onClick = { showTrackDialog = true }) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Tracks", color = Color.White)
                    }
                }
            }
        }
    }

    if (showTrackDialog && isPlayerConnected) {
        AlertDialog(
            onDismissRequest = { showTrackDialog = false },
            containerColor = StreamColors.SurfaceLow,
            title = { Text("Audio & Subtitles", color = StreamColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (audioTracks.isNotEmpty()) {
                        Text("Audio", style = MaterialTheme.typography.labelMedium, color = StreamColors.Lime)
                        audioTracks.forEach { track ->
                            TrackRow(track) {
                                onSelectTrack(PlaybackTrackKind.AUDIO, track.id)
                                showTrackDialog = false
                            }
                        }
                    }
                    if (subtitleTracks.isNotEmpty()) {
                        Text("Subtitles", style = MaterialTheme.typography.labelMedium, color = StreamColors.Lime)
                        subtitleTracks.forEach { track ->
                            TrackRow(track) {
                                onSelectTrack(PlaybackTrackKind.SUBTITLE, track.id)
                                showTrackDialog = false
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrackDialog = false }) {
                    Text("Close", color = StreamColors.Lime)
                }
            }
        )
    }
}

@Composable
private fun TrackRow(track: TrackOption, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(track.label, color = StreamColors.TextPrimary)
        if (track.selected) {
            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = StreamColors.Lime)
        }
    }
}

private fun failureTitle(reason: PlayerFailure): String = when (reason) {
    PlayerFailure.DRM -> "DRM authorization unavailable"
    PlayerFailure.ENTITLEMENT -> "Subscription or sign-in required"
    PlayerFailure.NETWORK -> "Network interruption"
    PlayerFailure.DECODER -> "Decoder error"
    PlayerFailure.UNSUPPORTED_FORMAT -> "Stream not authorized or unsupported"
    PlayerFailure.UNKNOWN -> "Playback not connected"
}

private fun failureMessage(reason: PlayerFailure): String = when (reason) {
    PlayerFailure.DRM -> "Widevine licence acquisition for independent clients is not verified or authorized. DRM is never bypassed."
    PlayerFailure.ENTITLEMENT -> "This stream requires an authorized session and active entitlement from the service backend."
    PlayerFailure.NETWORK -> "The connection was interrupted. Check your network and retry."
    PlayerFailure.DECODER -> "This device could not decode the stream format."
    PlayerFailure.UNSUPPORTED_FORMAT -> "This stream URL failed host/security policy or is unsupported on this client."
    PlayerFailure.UNKNOWN -> "No authorized playback URL is configured yet. Static APK analysis does not grant live playback access."
}

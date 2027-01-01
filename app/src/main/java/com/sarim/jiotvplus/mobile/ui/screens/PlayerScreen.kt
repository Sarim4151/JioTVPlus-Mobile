package com.sarim.jiotvplus.mobile.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import com.sarim.jiotvplus.mobile.feature.player.PlayerFailure
import com.sarim.jiotvplus.mobile.feature.player.PlayerState

/**
 * Full-screen Media3-ready player overlay.
 * Handles orientation switching, lifecycle cleanup, and honest playback
 * authorization / DRM failure states without bypassing Widevine or entitlement checks.
 */
@Composable
fun PlayerScreen(
    channel: ChannelSummary,
    playerState: PlayerState,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isLandscape by remember { mutableStateOf(false) }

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
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (playerState) {
                PlayerState.Idle,
                PlayerState.Authorizing,
                PlayerState.Preparing,
                PlayerState.Buffering -> {
                    CircularProgressIndicator(color = StreamColors.Lime)
                    Text(
                        text = if (playerState == PlayerState.Authorizing) {
                            "Checking playback authorization..."
                        } else {
                            "Preparing stream..."
                        },
                        color = StreamColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is PlayerState.Failed -> {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = StreamColors.Amber,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = failureTitle(playerState.reason),
                        style = MaterialTheme.typography.titleLarge,
                        color = StreamColors.TextPrimary
                    )
                    Text(
                        text = failureMessage(playerState.reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = StreamColors.TextMuted
                    )
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StreamColors.Lime)
                    ) {
                        Text("Retry", color = StreamColors.OnLime, fontWeight = FontWeight.Bold)
                    }
                }
                PlayerState.Playing,
                PlayerState.Paused,
                PlayerState.Ended -> {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = StreamColors.Lime,
                        modifier = Modifier.size(56.dp)
                    )
                    Text("Ready for authorized Media3 stream", color = StreamColors.TextPrimary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
    }
}

private fun failureTitle(reason: PlayerFailure): String = when (reason) {
    PlayerFailure.DRM -> "DRM authorization unavailable"
    PlayerFailure.ENTITLEMENT -> "Subscription or sign-in required"
    PlayerFailure.NETWORK -> "Network interruption"
    PlayerFailure.DECODER -> "Decoder error"
    PlayerFailure.UNSUPPORTED_FORMAT -> "Format or device unsupported"
    PlayerFailure.UNKNOWN -> "Playback not connected"
}

private fun failureMessage(reason: PlayerFailure): String = when (reason) {
    PlayerFailure.DRM -> "Widevine licence acquisition for independent clients is not verified or authorized. DRM is never bypassed."
    PlayerFailure.ENTITLEMENT -> "This stream requires an authorized session and active entitlement from the service backend."
    PlayerFailure.NETWORK -> "The connection was interrupted. Check your network and retry."
    PlayerFailure.DECODER -> "This device could not decode the stream format."
    PlayerFailure.UNSUPPORTED_FORMAT -> "This stream is not available on this phone client."
    PlayerFailure.UNKNOWN -> "No authorized playback URL is configured yet. Static APK analysis does not grant live playback access."
}

package com.sarim.jiotvplus.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sarim.jiotvplus.mobile.BuildConfig
import com.sarim.jiotvplus.mobile.LoadState
import com.sarim.jiotvplus.mobile.core.storage.UserSettings
import com.sarim.jiotvplus.mobile.core.ui.components.SectionHeader
import com.sarim.jiotvplus.mobile.core.ui.components.StatePanel
import com.sarim.jiotvplus.mobile.core.ui.theme.StreamColors
import com.sarim.jiotvplus.mobile.feature.auth.AuthState
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSummary
import java.time.ZoneId

@Composable
fun SavedScreen(
    channelsState: LoadState<List<ChannelSummary>>,
    favouriteIds: Set<String>,
    use24HourClock: Boolean,
    onToggleFavourite: (String) -> Unit,
    onOpenGuide: (ChannelSummary) -> Unit,
    onPlayChannel: (ChannelSummary) -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }
    val saved = remember(channelsState, favouriteIds) {
        (channelsState as? LoadState.Ready)?.data
            ?.filter { favouriteIds.contains(it.id) }
            .orEmpty()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (saved.isEmpty()) {
            item {
                StatePanel(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = "Your list is empty",
                    description = "Tap the heart icon on any channel in Live TV or Search to save it locally for quick access."
                )
            }
        } else {
            items(saved, key = { it.id }) { channel ->
                ChannelRowCard(
                    channel = channel,
                    isFavourite = true,
                    nowEpochMillis = now,
                    zoneId = zoneId,
                    use24HourClock = use24HourClock,
                    onToggleFavourite = { onToggleFavourite(channel.id) },
                    onOpenGuide = { onOpenGuide(channel) },
                    onPlay = { onPlayChannel(channel) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    authState: AuthState,
    authMessage: String?,
    onToggleDemoPreview: (Boolean) -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onRequestOtp: (String) -> Unit,
    onVerifyOtp: (String, String) -> Unit,
    onSignOut: () -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SectionHeader(eyebrow = "Account", title = "Authentication")
        }
        item {
            Surface(
                color = StreamColors.SurfaceLow,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, StreamColors.Line)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val statusLabel = when (authState) {
                        AuthState.SignedOut -> "Signed out"
                        is AuthState.OtpRequested -> "OTP requested (${authState.maskedDestination})"
                        AuthState.VerifyingOtp -> "Verifying OTP..."
                        is AuthState.SignedIn -> "Signed in (${authState.displayLabel ?: "Account"})"
                        AuthState.RefreshingSession -> "Refreshing session..."
                        is AuthState.RecoverableFailure -> "Sign-in unavailable"
                    }
                    Text(statusLabel, style = MaterialTheme.typography.titleMedium, color = StreamColors.TextPrimary)
                    Text(
                        "Independent client authentication is not authorized against the official backend yet. No credentials are stored or bypassed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StreamColors.TextMuted
                    )
                    if (authState is AuthState.SignedIn) {
                        OutlinedButton(onClick = onSignOut) {
                            Text("Sign out", color = StreamColors.Coral)
                        }
                    } else {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Mobile number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (authState is AuthState.OtpRequested) {
                            OutlinedTextField(
                                value = otp,
                                onValueChange = { otp = it },
                                label = { Text("OTP code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (authMessage != null) {
                            Text(authMessage, style = MaterialTheme.typography.bodySmall, color = StreamColors.Amber)
                        }
                        Button(
                            onClick = {
                                if (authState is AuthState.OtpRequested) onVerifyOtp(phone, otp) else onRequestOtp(phone)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StreamColors.Lime),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                if (authState is AuthState.OtpRequested) "Verify OTP" else "Request OTP",
                                color = StreamColors.OnLime,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(eyebrow = "Developer", title = "Catalogue & Playback")
        }
        item {
            Surface(
                color = StreamColors.SurfaceLow,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, StreamColors.Line)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsToggleRow(
                        title = "Demo Preview Mode",
                        subtitle = "Show clearly labeled sanitized fixtures for UI evaluation",
                        checked = settings.demoPreviewEnabled,
                        onCheckedChange = onToggleDemoPreview
                    )
                    HorizontalDivider(color = StreamColors.Line)
                    SettingsToggleRow(
                        title = "24-hour EPG clock",
                        subtitle = "Format programme start and end times as HH:mm",
                        checked = settings.use24HourClock,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(use24HourClock = v) } }
                    )
                    HorizontalDivider(color = StreamColors.Line)
                    SettingsToggleRow(
                        title = "Wi-Fi only HD",
                        subtitle = "Restrict high-bitrate playback on metered mobile data",
                        checked = settings.wifiOnlyHighQuality,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyHighQuality = v) } }
                    )
                }
            }
        }

        item {
            Surface(
                color = StreamColors.SurfaceMid,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StreamColors.Line)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Stream Mobile v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StreamColors.TextPrimary
                    )
                    Text(
                        "Unofficial phone-first Kotlin + Compose client. HTTPS enforced; no DRM or App Check bypasses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StreamColors.TextMuted
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = StreamColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StreamColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StreamColors.OnLime,
                checkedTrackColor = StreamColors.Lime
            )
        )
    }
}

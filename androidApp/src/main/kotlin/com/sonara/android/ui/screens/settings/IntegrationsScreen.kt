/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sonara.android.LocalMiniPlayerBottomInset
import com.sonara.android.deviceconnect.AndroidDeviceConnect
import com.sonara.android.playback.LocalPlayerConnection
import com.sonara.android.ui.screens.rememberDeviceConnectSettingsHost
import com.sonara.android.utils.copyToClipboard
import com.sonara.shared.discord.DiscordRpcManager
import com.sonara.shared.discord.openDiscordAuthorization
import com.sonara.shared.discord.openDiscordUrl
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.copied
import com.sonara.shared.generated.resources.discord_error_app_not_installed
import com.sonara.shared.ui.settings.IntegrationPlaybackState
import com.sonara.shared.ui.settings.SettingsPageId
import com.sonara.shared.ui.settings.SettingsPlatform
import com.sonara.shared.ui.settings.SharedIntegrationsHost
import com.sonara.shared.ui.settings.SharedIntegrationsScreen
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
fun IntegrationsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToListenTogether: () -> Unit,
    initialPage: SettingsPageId? = null,
) {
    val copiedMessage = stringResource(Res.string.copied)
    val discordNotInstalledMessage = stringResource(Res.string.discord_error_app_not_installed)
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val duration by playerConnection?.duration?.collectAsState(initial = 0L) ?: remember { mutableLongStateOf(0L) }
    val playbackSpeed by playerConnection?.playbackSpeedFlow?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val isLoading by playerConnection?.isPlaybackLoading?.collectAsState() ?: remember { mutableStateOf(false) }
    val playlistName by playerConnection?.discordPlaylistName?.collectAsState() ?: remember { mutableStateOf(null) }
    val discordLoginInProgress = DiscordLoginFlow.isActive
    // From API 36 other devices cannot reach the remote API until the local network permission is granted.
    val localNetworkPermission = AndroidDeviceConnect.requiredLocalNetworkPermission()
    var localNetworkResult by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val localNetworkLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            localNetworkResult?.invoke(granted)
            localNetworkResult = null
        }

    LaunchedEffect(discordLoginInProgress) {
        if (discordLoginInProgress) {
            delay(600_000L)
            if (DiscordLoginFlow.isActive && !DiscordLoginFlow.exchanging) {
                DiscordLoginFlow.clear()
                DiscordRpcManager.setError("discord_error_timeout")
            }
        }
    }

    SharedIntegrationsScreen(
        host =
            SharedIntegrationsHost(
                platform = SettingsPlatform.ANDROID,
                onClose = onNavigateBack,
                bottomContentPadding = LocalMiniPlayerBottomInset.current,
                initialPage = initialPage,
                discordLoginInProgress = discordLoginInProgress,
                playbackPosition = playerConnection?.currentPosition,
                currentPositionMs = { playerConnection?.currentPositionMs() ?: 0L },
                playback =
                    currentSong?.let { song ->
                        IntegrationPlaybackState(
                            song = song,
                            artworkUrl = song.thumbnail,
                            artistArtworkUrl = song.artists.firstOrNull()?.thumbnail,
                            durationMs = duration,
                            isPlaying = isPlaying,
                            playbackSpeed = playbackSpeed,
                            isLoading = isLoading,
                            playlistName = playlistName,
                        )
                    },
                onStartDiscordLogin = { session ->
                    // Authorization opens directly in the official Discord app.
                    // The pending session is saved first so the
                    // sonara-auth://discord/callback return can be handled
                    // even if Sonara is recreated while Discord is in front.
                    DiscordLoginFlow.start(session)
                    if (!context.openDiscordAuthorization(session.authorizeUrl)) {
                        // Native Discord app only — never a browser/WebView.
                        DiscordLoginFlow.clear()
                        Toast.makeText(context, discordNotInstalledMessage, Toast.LENGTH_SHORT).show()
                    }
                },
                deviceConnect = rememberDeviceConnectSettingsHost(),
                onOpenListenTogether = onNavigateToListenTogether,
                onOpenUrl = { url -> val _ = runCatching { context.openDiscordUrl(url) } },
                onRequestLocalNetworkAccess =
                    localNetworkPermission?.let { permission ->
                        { onResult ->
                            if (AndroidDeviceConnect.canUseLocalNetwork(context)) {
                                onResult(true)
                            } else {
                                localNetworkResult = onResult
                                localNetworkLauncher.launch(permission)
                            }
                        }
                    },
                onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
                onCopySensitiveText = { label, text -> context.copyToClipboard(label, text, copiedMessage, sensitive = true) },
                onMessage = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
                carLightsSettings = carLightsSettings(),
            ),
    )
}

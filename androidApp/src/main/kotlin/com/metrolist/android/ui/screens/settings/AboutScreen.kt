/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource as androidPainterResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.BuildConfig
import com.metrolist.android.R
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.resolveIncomingPlaybackSong
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.screens.AboutCommunityLinkKind
import com.metrolist.shared.ui.screens.AboutScreen
import com.metrolist.shared.ui.settings.AppIcon
import com.metrolist.shared.ui.settings.LocalSettingsPageHasTopBar
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun AndroidAboutScreen(
    onNavigateBack: () -> Unit,
    onDevtoolsUnlocked: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val playerConnection = LocalPlayerConnection.current
    val coroutineScope = rememberCoroutineScope()
    val youtubeMusicLabel = stringResource(Res.string.youtube_music)

    // About logo = the app icon the user currently has selected.
    val selectedIcon = AppIcon.fromPreference(Settings.shared.appIcon)
    val iconBackground = androidPainterResource(selectedIcon.previewBackgroundRes)
    val iconForeground = androidPainterResource(selectedIcon.previewRes)
    val selectedIconPainter =
        remember(selectedIcon, iconBackground, iconForeground) {
            object : Painter() {
                override val intrinsicSize: Size = Size(108f, 108f)

                override fun DrawScope.onDraw() {
                    with(iconBackground) { draw(size) }
                    // Adaptive foreground canvas is 108dp; launcher shows inner 72dp.
                    withTransform({ scale(1.5f, 1.5f, center) }) {
                        with(iconForeground) { draw(size) }
                    }
                }
            }
        }

    AboutScreen(
        logo = selectedIconPainter,
        patternLogo = androidPainterResource(R.drawable.sonara_pattern_logo),
        logoIsAppIcon = true,
        appName = stringResource(Res.string.app_name),
        version = BuildConfig.VERSION_NAME,
        isDebug = BuildConfig.DEBUG,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        bottomInset = miniPlayerInset,
        onNavigateBack = onNavigateBack.takeUnless { LocalSettingsPageHasTopBar.current },
        onOpenCommunityLink = { link ->
            val _ = runCatching { uriHandler.openUri(link.url) }
        },
        onDevtoolsUnlocked = onDevtoolsUnlocked,
        onPlayFavoriteSong =
            playerConnection?.let { connection ->
                { videoId ->
                    coroutineScope.launch {
                        val song =
                            resolveIncomingPlaybackSong(
                                videoId = videoId,
                                fallbackArtist = youtubeMusicLabel,
                                loadMetadata = GlobalYouTubeRepository.instance::getSongMetadata,
                                loadPlayerInformation = GlobalYouTubeRepository.instance::getSongPlayerInformation,
                            )
                        connection.playSong(song, "")
                    }
                }
            },
    )
}

/** Launcher layers for the selected icon, so About shows exactly the icon in use. */
private val AppIcon.previewBackgroundRes: Int
    get() =
        when (this) {
            AppIcon.ORIGINAL -> R.drawable.app_icon_original_background
            AppIcon.ZENITH_BLACK -> R.drawable.app_icon_zenith_black_background
            AppIcon.PINK -> R.drawable.app_icon_pink_background
            AppIcon.BLUE -> R.drawable.app_icon_blue_background
            AppIcon.WHITE -> R.drawable.app_icon_white_background
            AppIcon.LIME -> R.drawable.app_icon_lime_background
            AppIcon.ORANGE -> R.drawable.app_icon_orange_background
            AppIcon.TEAL -> R.drawable.app_icon_teal_background
        }

private val AppIcon.previewRes: Int
    get() =
        when (this) {
            AppIcon.ORIGINAL -> R.drawable.app_icon_original_foreground
            AppIcon.ZENITH_BLACK -> R.drawable.app_icon_zenith_black_foreground
            AppIcon.PINK -> R.drawable.app_icon_pink_foreground
            AppIcon.BLUE -> R.drawable.app_icon_blue_foreground
            AppIcon.WHITE -> R.drawable.app_icon_white_foreground
            AppIcon.LIME -> R.drawable.app_icon_lime_foreground
            AppIcon.ORANGE -> R.drawable.app_icon_orange_foreground
            AppIcon.TEAL -> R.drawable.app_icon_teal_foreground
        }

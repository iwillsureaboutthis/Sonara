package com.sonara.shared.ui.menu

import androidx.compose.runtime.Composable
import com.sonara.shared.playback.automix.Automix
import com.sonara.shared.settings.MixedPlaylists
import com.sonara.shared.ui.components.PlayerMenuAction
import com.sonara.shared.ui.components.mixingTitle
import com.sonara.shared.ui.icons.SonaraIcons

/** The playlist menu's "Mix" switch, empty where transitions cannot run; it stays open on click so the switch animates. */
@Composable
fun mixingMenuActions(playlistId: String): List<PlayerMenuAction> {
    if (!Automix.isSupported) return emptyList()
    val mixed = MixedPlaylists.isMixed(playlistId)
    return listOf(
        PlayerMenuAction(
            icon = SonaraIcons.Outlined.Tune,
            title = mixingTitle(),
            selected = mixed,
            onClick = { MixedPlaylists.setMixed(playlistId, !mixed) },
        ),
    )
}

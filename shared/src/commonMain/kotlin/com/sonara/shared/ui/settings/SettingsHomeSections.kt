/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.settings_home_section_dynamic
import com.sonara.shared.generated.resources.settings_home_section_items
import com.sonara.shared.settings.Settings
import com.sonara.shared.ui.screens.HomeShelfBuilder
import com.sonara.shared.ui.screens.homeContentText
import com.sonara.shared.viewmodels.HomeViewModel.HomeUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun settingsHomeSections(state: HomeUiState): List<SettingsHomeSection> {
    val text = homeContentText()
    // includeHidden makes the build depend only on state/text; without this every
    // Settings recomposition rebuilt all home shelves. The visible flag below is
    // still read fresh from Settings on each recomposition.
    val shelves = remember(state, text) { HomeShelfBuilder.build(state, text, includeHidden = true) }
    return shelves.map { section ->
        SettingsHomeSection(
            id = section.key,
            preferenceKey = section.visibilityKey,
            title = section.title,
            description =
                if (section.items.isNotEmpty()) {
                    stringResource(Res.string.settings_home_section_items, section.items.size)
                } else {
                    stringResource(Res.string.settings_home_section_dynamic)
                },
            visible = Settings.shared.shouldShowHomeSection(section.visibilityKey, section.title, section.legacyVisibilityKey),
        )
    }
}

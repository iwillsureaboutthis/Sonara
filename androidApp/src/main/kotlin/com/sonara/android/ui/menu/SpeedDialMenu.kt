package com.sonara.android.ui.menu

import androidx.compose.runtime.Composable
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.model.YTItem
import com.sonara.shared.ui.menu.SpeedDialToggle
import org.koin.compose.koinInject
import com.sonara.shared.ui.menu.rememberSpeedDialToggle as rememberSharedSpeedDialToggle

@Composable
internal fun rememberSpeedDialToggle(item: YTItem): SpeedDialToggle = rememberSharedSpeedDialToggle(item, koinInject<MusicDatabase>())

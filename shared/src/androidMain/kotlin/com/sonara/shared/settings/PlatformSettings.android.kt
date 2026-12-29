/**
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    com.russhwolf.settings.ExperimentalSettingsApi::class,
    com.russhwolf.settings.ExperimentalSettingsImplementation::class,
)

package com.sonara.shared.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.sonara.shared.youtube.playback.AndroidContextProvider
import com.russhwolf.settings.Settings as MultiplatformSettings

// Without a corruption handler a damaged settings file throws on every
// launch; resetting preferences keeps the library database usable.
private val Context.sonaraPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

internal actual fun defaultMultiplatformSettings(): MultiplatformSettings {
    val appContext =
        try {
            AndroidContextProvider.applicationContext
        } catch (_: UninitializedPropertyAccessException) {
            null
        } ?: error("AndroidContextProvider.applicationContext must be assigned in Application.onCreate before Settings.shared is used")
    val store = appContext.sonaraPreferencesDataStore
    val plaintextSettings = AndroidBatchSettings(store)
    return AndroidFileSettings(appContext, AndroidSecureSettings(appContext, plaintextSettings))
}

internal actual fun defaultMinimizeToTrayOnClose(): Boolean = false

internal actual fun isDesktopMac(): Boolean = false

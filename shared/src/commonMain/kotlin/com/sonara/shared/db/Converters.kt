/**
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.db

import androidx.room3.ColumnTypeConverter
import com.sonara.shared.model.AlbumItem
import com.sonara.shared.model.PlaylistItem
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlin.time.Instant

class Converters {
    private val playlistJson = Json { ignoreUnknownKeys = true }

    @ColumnTypeConverter
    fun playlistHeaderToJson(header: PlaylistItem?): String? = header?.let { playlistJson.encodeToString(it) }

    // These columns are cached metadata with null fallbacks at every call
    // site; a value written by another version must not fail every query
    // that reads the row.
    @ColumnTypeConverter
    fun playlistHeaderFromJson(value: String?): PlaylistItem? =
        value?.let { runCatching { playlistJson.decodeFromString<PlaylistItem>(it) }.getOrNull() }

    @ColumnTypeConverter
    fun albumListToJson(albums: List<AlbumItem>?): String? = albums?.let { playlistJson.encodeToString(it) }

    @ColumnTypeConverter
    fun albumListFromJson(value: String?): List<AlbumItem>? =
        value?.let { runCatching { playlistJson.decodeFromString<List<AlbumItem>>(it) }.getOrNull() }

    @ColumnTypeConverter
    fun fromTimestamp(value: Long?): LocalDateTime? =
        value?.let {
            runCatching { Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC) }.getOrNull()
        }

    @ColumnTypeConverter
    fun dateToTimestamp(date: LocalDateTime?): Long? = date?.toInstant(TimeZone.UTC)?.toEpochMilliseconds()
}

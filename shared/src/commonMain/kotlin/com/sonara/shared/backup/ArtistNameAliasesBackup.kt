package com.sonara.shared.backup

import com.sonara.shared.constants.ArtistNameAliasesJsonKey
import com.sonara.shared.settings.ArtistNameAliases
import com.sonara.shared.settings.PortableSetting
import com.sonara.shared.settings.PortableSettings
import com.sonara.shared.settings.SettingType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun PortableSettings?.withLegacyArtistNameAliases(serialized: String): PortableSettings {
    val aliases = ArtistNameAliases.deserialize(serialized)
    val settings = this ?: PortableSettings(entries = emptyList())
    return settings.copy(
        entries =
            settings.entries.filterNot { it.key == ArtistNameAliasesJsonKey } +
                PortableSetting(ArtistNameAliasesJsonKey, SettingType.STRING, Json.encodeToString(aliases)),
    )
}

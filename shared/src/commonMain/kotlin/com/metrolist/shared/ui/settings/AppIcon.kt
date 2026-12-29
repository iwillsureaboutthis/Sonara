package com.metrolist.shared.ui.settings

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_icon_blue
import com.metrolist.shared.generated.resources.app_icon_lime
import com.metrolist.shared.generated.resources.app_icon_orange
import com.metrolist.shared.generated.resources.app_icon_original
import com.metrolist.shared.generated.resources.app_icon_pink
import com.metrolist.shared.generated.resources.app_icon_teal
import com.metrolist.shared.generated.resources.app_icon_white
import com.metrolist.shared.generated.resources.app_icon_zenith_dark
import org.jetbrains.compose.resources.StringResource

/** Sonara launcher icons on Android and iOS. Names are saved as the preference value and match the iOS asset names. */
enum class AppIcon(
    val label: StringResource,
    val isPalestineVariant: Boolean = false,
) {
    ORIGINAL(Res.string.app_icon_original),
    ZENITH_BLACK(Res.string.app_icon_zenith_dark),
    PINK(Res.string.app_icon_pink),
    BLUE(Res.string.app_icon_blue),
    WHITE(Res.string.app_icon_white),
    LIME(Res.string.app_icon_lime),
    ORANGE(Res.string.app_icon_orange),
    TEAL(Res.string.app_icon_teal),
    ;

    companion object {
        fun fromPreference(value: String): AppIcon = entries.firstOrNull { it.name == value } ?: ORIGINAL

        /** The icons the picker offers today. Sonara ships the full logo pack, lavender Original by default. */
        fun available(
            regionRestricted: Boolean,
            selected: AppIcon,
        ): List<AppIcon> = entries
    }
}

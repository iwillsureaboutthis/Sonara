package com.sonara.shared.settings

import com.sonara.shared.constants.DelegatedSessionDataSyncIdKey
import com.sonara.shared.constants.DelegatedSessionIdKey
import com.sonara.shared.constants.DiscordPendingAuthSessionKey
import com.sonara.shared.constants.LyricsOpenRouterOAuthKey
import com.sonara.shared.constants.LyricsOpenRouterOAuthSessionKey
import com.sonara.shared.constants.RemoteApiClientsKey
import com.sonara.shared.constants.SendspinCredentialsKey
import com.sonara.shared.constants.SonosphereTokenKey
import com.sonara.shared.constants.TealAppPasswordKey

internal val secureSettingsKeys =
    setOf(
        DiscordPendingAuthSessionKey,
        "innerTubeCookie",
        "visitorData",
        "dataSyncId",
        DelegatedSessionIdKey,
        DelegatedSessionDataSyncIdKey,
        "innerTubeAuthUser",
        "lastFmSession",
        "listenBrainzToken",
        SonosphereTokenKey,
        TealAppPasswordKey,
        "lyricsAiApiKey",
        "lyricsAiApiKeys",
        LyricsOpenRouterOAuthKey,
        LyricsOpenRouterOAuthSessionKey,
        "lyricsDeepLApiKey",
        "accountName",
        "accountEmail",
        "accountChannelHandle",
        "accountThumbnail",
        "discordAccessToken",
        "discordRefreshToken",
        "listenTogetherDesktopSession",
        "listenTogetherServerUrl",
        "listenTogetherCustomServers",
        "listenTogetherServerMetadata",
        "deviceConnectPairedDevices",
        RemoteApiClientsKey,
        "listenTogetherPairedRoomCode",
        "spotifySession",
        SendspinCredentialsKey,
    )

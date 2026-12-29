package com.sonara.shared

import com.sonara.shared.api.artwork.AnimatedArtworkService
import com.sonara.shared.api.lastfm.LastFM
import com.sonara.shared.auth.AuthManager
import com.sonara.shared.backup.IosBackupRestoreManager
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.db.daos.DatabaseDao
import com.sonara.shared.db.getDatabaseBuilder
import com.sonara.shared.discord.DiscordRpcManager
import com.sonara.shared.playback.MusicPlayer
import com.sonara.shared.repository.LyricsRepository
import com.sonara.shared.scrobble.ScrobbleSessions
import com.sonara.shared.settings.BlockedContent
import com.sonara.shared.settings.Settings
import com.sonara.shared.settings.recoverIosCredentials
import com.sonara.shared.state.GlobalYouTube
import com.sonara.shared.state.SongLikeState
import com.sonara.shared.state.coreModule
import com.sonara.shared.youtube.di.sharedModule
import com.sonara.shared.youtube.playback.PlaybackNetworkStateStore
import com.sonara.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationProtectedDataDidBecomeAvailable

object SonaraPlatform {
    private var isInitialized = false

    fun initialize() {
        if (isInitialized) return
        IosBackupRestoreManager().recoverInterruptedRestore()
        isInitialized = true
        PlaybackNetworkStateStore.setOfflineMode(Settings.shared.offlineMode)
        startKoin {
            modules(
                coreModule,
                sharedModule,
                module {
                    single<MusicDatabase> { getDatabaseBuilder(null).build() }
                    single<DatabaseDao> { get<MusicDatabase>().dao() }
                    single { AnimatedArtworkService(GlobalYouTube.client) }
                    single { MusicPlayer(animatedArtworkService = get()) }
                },
            )
        }

        LastFM.initialize(
            apiKey = BuildConfig.LASTFM_API_KEY,
            secret = BuildConfig.LASTFM_SECRET,
        )
        LastFM.sessionKey = Settings.shared.lastFmSession.ifBlank { null }
        ScrobbleSessions.restorePersistedAccounts()

        AuthManager().restorePersistedSession()
        observeCredentialRecovery()

        val startupScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        startupScope.launch {
            BlockedContent.refreshAiSlopBlocklist()
        }
        startupScope.launch {
            val _ =
                runCatching {
                    KoinPlatform.getKoin().get<StreamResolver>().prewarm()
                }
        }
    }

    private fun observeCredentialRecovery() {
        val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        listOf(UIApplicationProtectedDataDidBecomeAvailable, UIApplicationDidBecomeActiveNotification).forEach { name ->
            NSNotificationCenter.defaultCenter.addObserverForName(name, null, NSOperationQueue.mainQueue) {
                if (recoverIosCredentials()) {
                    scope.launch {
                        refreshRestoredSettings()
                        AuthManager().restoreSession()
                    }
                }
            }
        }
    }

    suspend fun reopenDatabaseAfterRestore(): MusicDatabase {
        val koin = KoinPlatform.getKoin()
        val database = getDatabaseBuilder(null).build()
        koin.declare(database)
        koin.declare(database.dao())
        koin.declare(MusicPlayer(animatedArtworkService = koin.get()))
        koin.declare(
            LyricsRepository(
                lyricsClient = koin.get(),
                lyricsTranslationClient = koin.get(),
                databaseDao = database.dao(),
                youtubeLyricsApi = koin.get(),
                aiModelCatalog = koin.get(),
            ),
        )
        refreshRestoredSettings()
        return database
    }

    suspend fun refreshRestoredSettings() {
        DiscordRpcManager.reloadAfterRestore(GlobalYouTube.client)
        AuthManager().restorePersistedSession()
        ScrobbleSessions.restorePersistedAccounts()
        SongLikeState.refreshFromSettings()
    }
}

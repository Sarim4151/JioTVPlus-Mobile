package com.sarim.jiotvplus.mobile

import android.app.Application
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.core.storage.EncryptedTokenStore
import com.sarim.jiotvplus.mobile.core.storage.InMemoryTokenStore
import com.sarim.jiotvplus.mobile.core.storage.PreferencesStore
import com.sarim.jiotvplus.mobile.core.storage.SharedPrefsPreferencesStore
import com.sarim.jiotvplus.mobile.core.storage.TokenStore
import com.sarim.jiotvplus.mobile.feature.auth.AuthRepository
import com.sarim.jiotvplus.mobile.feature.auth.DefaultAuthRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.DemoCatalogueRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.RemoteCatalogueRepository
import com.sarim.jiotvplus.mobile.feature.epg.DefaultEpgRepository
import com.sarim.jiotvplus.mobile.feature.epg.EpgRepository
import com.sarim.jiotvplus.mobile.feature.favourites.DefaultFavouritesRepository
import com.sarim.jiotvplus.mobile.feature.favourites.FavouritesRepository
import com.sarim.jiotvplus.mobile.feature.player.AuthorizedStreamResolver
import com.sarim.jiotvplus.mobile.feature.player.DefaultPlaybackRepository
import com.sarim.jiotvplus.mobile.feature.player.Media3PlayerAdapter
import com.sarim.jiotvplus.mobile.feature.player.PlaybackRedirectValidator
import com.sarim.jiotvplus.mobile.feature.player.PlaybackRepository
import com.sarim.jiotvplus.mobile.feature.player.PlaybackUrlPolicy
import com.sarim.jiotvplus.mobile.feature.player.PlayerAdapterFactory
import com.sarim.jiotvplus.mobile.feature.search.DefaultSearchRepository
import com.sarim.jiotvplus.mobile.feature.search.SearchRepository
import com.sarim.jiotvplus.mobile.feature.settings.DefaultSettingsRepository
import com.sarim.jiotvplus.mobile.feature.settings.SettingsRepository

/**
 * Lightweight manual dependency container. Keeps object wiring explicit
 * without heavyweight DI code generation overhead.
 */
class AppContainer(
    val apiTransport: ApiTransport,
    val tokenStore: TokenStore,
    val preferencesStore: PreferencesStore,
    val playbackUrlPolicy: PlaybackUrlPolicy = PlaybackUrlPolicy.FAIL_CLOSED,
    val authorizedStreamResolver: AuthorizedStreamResolver = AuthorizedStreamResolver.FAIL_CLOSED,
    val playerAdapterFactory: PlayerAdapterFactory? = null,
    val playbackRepository: PlaybackRepository = DefaultPlaybackRepository(apiTransport)
) {
    val settingsRepository: SettingsRepository = DefaultSettingsRepository(preferencesStore)
    val favouritesRepository: FavouritesRepository = DefaultFavouritesRepository(preferencesStore)
    val authRepository: AuthRepository = DefaultAuthRepository(apiTransport, tokenStore)

    private val remoteCatalogue = RemoteCatalogueRepository(apiTransport)
    private val demoCatalogue = DemoCatalogueRepository()

    fun activeCatalogue(): CatalogueRepository =
        if (settingsRepository.settings.value.demoPreviewEnabled) demoCatalogue else remoteCatalogue

    fun activeEpg(): EpgRepository = DefaultEpgRepository(activeCatalogue())

    fun activeSearch(): SearchRepository =
        DefaultSearchRepository(activeCatalogue(), preferencesStore)
}

class StreamMobileApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val tokenStore: TokenStore = runCatching { EncryptedTokenStore(this) }
            .getOrElse { InMemoryTokenStore() }
        val prefsStore: PreferencesStore = SharedPrefsPreferencesStore(this)
        val urlPolicy = PlaybackUrlPolicy.FAIL_CLOSED
        val redirectValidator = PlaybackRedirectValidator(urlPolicy)
        container = AppContainer(
            apiTransport = UnconfiguredApiTransport(),
            tokenStore = tokenStore,
            preferencesStore = prefsStore,
            playbackUrlPolicy = urlPolicy,
            authorizedStreamResolver = AuthorizedStreamResolver.FAIL_CLOSED,
            playerAdapterFactory = PlayerAdapterFactory { stateMachine, wifiOnly ->
                Media3PlayerAdapter(
                    context = this,
                    stateMachine = stateMachine,
                    wifiOnlyHighQuality = wifiOnly,
                    urlPolicy = urlPolicy,
                    redirectValidator = redirectValidator
                )
            }
        )
    }
}

package com.sarim.jiotvplus.mobile.core.storage

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight local storage for non-sensitive user preferences:
 * favourite channel IDs, recent search queries, and app settings.
 */
data class UserSettings(
    val demoPreviewEnabled: Boolean = false,
    val preferredLanguage: String = "System",
    val autoplayPreviews: Boolean = false,
    val wifiOnlyHighQuality: Boolean = true,
    val use24HourClock: Boolean = false
)

interface PreferencesStore {
    fun loadFavouriteIds(): Set<String>
    fun saveFavouriteIds(ids: Set<String>)
    fun loadRecentSearches(): List<String>
    fun saveRecentSearches(queries: List<String>)
    fun loadSettings(): UserSettings
    fun saveSettings(settings: UserSettings)
}

class InMemoryPreferencesStore(
    favourites: Set<String> = emptySet(),
    recentSearches: List<String> = emptyList(),
    settings: UserSettings = UserSettings()
) : PreferencesStore {
    private var favs = favourites
    private var searches = recentSearches
    private var currentSettings = settings

    override fun loadFavouriteIds(): Set<String> = favs
    override fun saveFavouriteIds(ids: Set<String>) { favs = ids.toSet() }
    override fun loadRecentSearches(): List<String> = searches
    override fun saveRecentSearches(queries: List<String>) { searches = queries.toList() }
    override fun loadSettings(): UserSettings = currentSettings
    override fun saveSettings(settings: UserSettings) { currentSettings = settings }
}

class SharedPrefsPreferencesStore(context: Context) : PreferencesStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadFavouriteIds(): Set<String> =
        prefs.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()

    override fun saveFavouriteIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVOURITES, ids.toSet()).apply()
    }

    override fun loadRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_SEARCHES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(DELIMITER).filter { it.isNotBlank() }
    }

    override fun saveRecentSearches(queries: List<String>) {
        val joined = queries.filter { it.isNotBlank() }.take(MAX_RECENT_SEARCHES).joinToString(DELIMITER)
        prefs.edit().putString(KEY_SEARCHES, joined).apply()
    }

    override fun loadSettings(): UserSettings = UserSettings(
        demoPreviewEnabled = prefs.getBoolean(KEY_DEMO_MODE, false),
        preferredLanguage = prefs.getString(KEY_LANGUAGE, "System") ?: "System",
        autoplayPreviews = prefs.getBoolean(KEY_AUTOPLAY, false),
        wifiOnlyHighQuality = prefs.getBoolean(KEY_WIFI_HQ, true),
        use24HourClock = prefs.getBoolean(KEY_24H_CLOCK, false)
    )

    override fun saveSettings(settings: UserSettings) {
        prefs.edit()
            .putBoolean(KEY_DEMO_MODE, settings.demoPreviewEnabled)
            .putString(KEY_LANGUAGE, settings.preferredLanguage)
            .putBoolean(KEY_AUTOPLAY, settings.autoplayPreviews)
            .putBoolean(KEY_WIFI_HQ, settings.wifiOnlyHighQuality)
            .putBoolean(KEY_24H_CLOCK, settings.use24HourClock)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "stream_mobile_prefs"
        const val KEY_FAVOURITES = "favourite_channel_ids"
        const val KEY_SEARCHES = "recent_searches"
        const val KEY_DEMO_MODE = "demo_preview_enabled"
        const val KEY_LANGUAGE = "preferred_language"
        const val KEY_AUTOPLAY = "autoplay_previews"
        const val KEY_WIFI_HQ = "wifi_only_hq"
        const val KEY_24H_CLOCK = "use_24h_clock"
        const val DELIMITER = "\u001F"
        const val MAX_RECENT_SEARCHES = 10
    }
}

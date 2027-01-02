package com.sarim.jiotvplus.mobile.feature.favourites

import com.sarim.jiotvplus.mobile.core.storage.PreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface FavouritesRepository {
    val favouriteIds: StateFlow<Set<String>>
    fun isFavourite(channelId: String): Boolean
    fun toggle(channelId: String): Boolean
    fun clearAll()
}

class DefaultFavouritesRepository(
    private val preferencesStore: PreferencesStore
) : FavouritesRepository {
    private val _favouriteIds = MutableStateFlow(preferencesStore.loadFavouriteIds())
    override val favouriteIds: StateFlow<Set<String>> = _favouriteIds.asStateFlow()

    override fun isFavourite(channelId: String): Boolean =
        _favouriteIds.value.contains(channelId)

    override fun toggle(channelId: String): Boolean {
        val current = _favouriteIds.value.toMutableSet()
        val added = if (current.contains(channelId)) {
            current.remove(channelId)
            false
        } else {
            current.add(channelId)
            true
        }
        _favouriteIds.value = current.toSet()
        preferencesStore.saveFavouriteIds(_favouriteIds.value)
        return added
    }

    override fun clearAll() {
        _favouriteIds.value = emptySet()
        preferencesStore.saveFavouriteIds(emptySet())
    }
}

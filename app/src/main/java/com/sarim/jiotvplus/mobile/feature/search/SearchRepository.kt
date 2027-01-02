package com.sarim.jiotvplus.mobile.feature.search

import com.sarim.jiotvplus.mobile.core.storage.PreferencesStore
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ChannelSearchResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ContentAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SearchFilter(
    val category: String? = null,
    val freeOnly: Boolean = false
)

interface SearchRepository {
    val recentSearches: StateFlow<List<String>>
    suspend fun search(query: String, filter: SearchFilter = SearchFilter()): CatalogueResult<ChannelSearchResult>
    fun recordSearch(query: String)
    fun removeSearch(query: String)
    fun clearHistory()
}

class DefaultSearchRepository(
    private val catalogueRepository: CatalogueRepository,
    private val preferencesStore: PreferencesStore
) : SearchRepository {
    private val _recentSearches = MutableStateFlow(preferencesStore.loadRecentSearches())
    override val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    override suspend fun search(
        query: String,
        filter: SearchFilter
    ): CatalogueResult<ChannelSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() && filter.category == null && !filter.freeOnly) {
            return CatalogueResult.Success(ChannelSearchResult(emptyList(), null))
        }
        val raw = if (trimmed.isNotEmpty()) {
            catalogueRepository.searchChannels(trimmed)
        } else {
            catalogueRepository.loadLiveChannels()
        }
        return when (raw) {
            is CatalogueResult.Success -> {
                val filtered = raw.value.channels.filter { channel ->
                    val categoryMatches = filter.category == null ||
                        channel.category.equals(filter.category, ignoreCase = true)
                    val accessMatches = !filter.freeOnly || channel.access == ContentAccess.FREE
                    categoryMatches && accessMatches
                }
                CatalogueResult.Success(ChannelSearchResult(filtered, raw.value.nextPageToken))
            }
            CatalogueResult.AuthenticationRequired -> CatalogueResult.AuthenticationRequired
            CatalogueResult.AccessDenied -> CatalogueResult.AccessDenied
            CatalogueResult.UnsupportedDevice -> CatalogueResult.UnsupportedDevice
            CatalogueResult.NetworkFailure -> CatalogueResult.NetworkFailure
            CatalogueResult.ServiceFailure -> CatalogueResult.ServiceFailure
        }
    }

    override fun recordSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        val updated = (listOf(cleaned) + _recentSearches.value.filterNot { it.equals(cleaned, ignoreCase = true) })
            .take(MAX_HISTORY)
        _recentSearches.value = updated
        preferencesStore.saveRecentSearches(updated)
    }

    override fun removeSearch(query: String) {
        val updated = _recentSearches.value.filterNot { it.equals(query, ignoreCase = true) }
        _recentSearches.value = updated
        preferencesStore.saveRecentSearches(updated)
    }

    override fun clearHistory() {
        _recentSearches.value = emptyList()
        preferencesStore.saveRecentSearches(emptyList())
    }

    private companion object {
        const val MAX_HISTORY = 10
    }
}

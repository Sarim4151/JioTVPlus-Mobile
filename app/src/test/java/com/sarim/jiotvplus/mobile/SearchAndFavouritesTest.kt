package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.core.storage.InMemoryPreferencesStore
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ContentAccess
import com.sarim.jiotvplus.mobile.feature.catalogue.DemoCatalogueRepository
import com.sarim.jiotvplus.mobile.feature.favourites.DefaultFavouritesRepository
import com.sarim.jiotvplus.mobile.feature.search.DefaultSearchRepository
import com.sarim.jiotvplus.mobile.feature.search.SearchFilter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndFavouritesTest {

    @Test
    fun search_filtersByCategoryAndFreeOnly() = runTest {
        val prefs = InMemoryPreferencesStore()
        val search = DefaultSearchRepository(DemoCatalogueRepository(), prefs)

        val freeOnly = search.search("", SearchFilter(freeOnly = true)) as CatalogueResult.Success
        assertTrue(freeOnly.value.channels.isNotEmpty())
        assertTrue(freeOnly.value.channels.all { it.access == ContentAccess.FREE })

        val sports = search.search("", SearchFilter(category = "Sports")) as CatalogueResult.Success
        assertEquals(1, sports.value.channels.size)
        assertEquals("Sports", sports.value.channels.first().category)
    }

    @Test
    fun searchHistory_deduplicatesMovesToFrontAndClears() {
        val prefs = InMemoryPreferencesStore()
        val search = DefaultSearchRepository(DemoCatalogueRepository(), prefs)

        search.recordSearch("news")
        search.recordSearch("sports")
        search.recordSearch("News")
        assertEquals(listOf("News", "sports"), search.recentSearches.value)

        search.removeSearch("sports")
        assertEquals(listOf("News"), search.recentSearches.value)

        search.clearHistory()
        assertTrue(search.recentSearches.value.isEmpty())
    }

    @Test
    fun favourites_togglesAndPersists() {
        val prefs = InMemoryPreferencesStore()
        val favs = DefaultFavouritesRepository(prefs)

        assertTrue(favs.toggle("demo-news-1"))
        assertTrue(favs.isFavourite("demo-news-1"))
        assertEquals(setOf("demo-news-1"), prefs.loadFavouriteIds())

        assertFalse(favs.toggle("demo-news-1"))
        assertFalse(favs.isFavourite("demo-news-1"))
        assertTrue(prefs.loadFavouriteIds().isEmpty())
    }
}

package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.core.network.ApiError
import com.sarim.jiotvplus.mobile.core.network.ApiRequest
import com.sarim.jiotvplus.mobile.core.network.ApiResponse
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.HostPolicy
import com.sarim.jiotvplus.mobile.core.network.NetworkResult
import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueParser
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ContentAccess
import com.sarim.jiotvplus.mobile.feature.catalogue.RemoteCatalogueRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueParserAndRepoTest {

    @Test
    fun parseHomeCatalogue_ignoresUnknownFieldsAndDropsInvalidItems() {
        val raw = """
            {
              "unexpectedField": true,
              "channels": [
                {
                  "id": "ch-1",
                  "name": "Sample News",
                  "logoUrl": "http://insecure.example/logo.png",
                  "category": "News",
                  "access": "FREE",
                  "isAvailable": true
                },
                {
                  "id": "",
                  "name": "Missing Id"
                }
              ],
              "sections": [
                { "id": "top", "title": "Top", "channelIds": ["ch-1", "missing-id"] },
                { "id": "empty", "title": "Empty", "channelIds": ["missing-id"] }
              ]
            }
        """.trimIndent()

        val result = CatalogueParser.parseHomeCatalogue(raw)

        assertEquals(1, result.channelsById.size)
        val ch = result.channelsById["ch-1"]!!
        assertEquals("Sample News", ch.name)
        assertNull("Insecure HTTP logo URL must be dropped", ch.logoUrl)
        assertEquals(ContentAccess.FREE, ch.access)
        assertEquals(1, result.sections.size)
        assertEquals(listOf("ch-1"), result.sections.first().channelIds)
    }

    @Test
    fun hostPolicy_enforcesHttpsAndAllowlist() {
        assertTrue(HostPolicy.isAllowedHttpsUrl("https://api-jiotvplus.media.jio.com/config/v1"))
        assertTrue(HostPolicy.isAllowedHttpsUrl("https://jiotvapi.cdn.jio.com/apis/v3.1/test"))
        assertFalse(HostPolicy.isAllowedHttpsUrl("http://api-jiotvplus.media.jio.com/config/v1"))
        assertFalse(HostPolicy.isAllowedHttpsUrl("https://evil.example.com/config/v1"))
    }

    @Test
    fun remoteCatalogue_returnsServiceFailureWhenUnconfigured() = runTest {
        val repo = RemoteCatalogueRepository(UnconfiguredApiTransport(), baseUrl = null)
        assertEquals(CatalogueResult.ServiceFailure, repo.loadHome())
        assertEquals(CatalogueResult.ServiceFailure, repo.loadLiveChannels())
    }

    @Test
    fun remoteCatalogue_mapsUnauthorizedAndForbidden() = runTest {
        val unauthTransport = object : ApiTransport {
            override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> =
                NetworkResult.Failure(ApiError.Unauthorized)
        }
        val forbiddenTransport = object : ApiTransport {
            override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> =
                NetworkResult.Failure(ApiError.Forbidden)
        }

        val r1 = RemoteCatalogueRepository(unauthTransport, "https://api-jiotvplus.media.jio.com")
        val r2 = RemoteCatalogueRepository(forbiddenTransport, "https://api-jiotvplus.media.jio.com")

        assertEquals(CatalogueResult.AuthenticationRequired, r1.loadHome())
        assertEquals(CatalogueResult.AccessDenied, r2.loadLiveChannels())
    }

    @Test
    fun remoteCatalogue_parsesValidChannelListResponse() = runTest {
        val okTransport = object : ApiTransport {
            override suspend fun execute(request: ApiRequest): NetworkResult<ApiResponse> =
                NetworkResult.Success(
                    ApiResponse(
                        statusCode = 200,
                        body = """{"channels":[{"id":"c1","name":"One","access":"PREMIUM"}],"nextPageToken":"p2"}"""
                    )
                )
        }
        val repo = RemoteCatalogueRepository(okTransport, "https://api-jiotvplus.media.jio.com")
        val result = repo.loadLiveChannels() as CatalogueResult.Success
        assertEquals(1, result.value.channels.size)
        assertEquals(ContentAccess.SUBSCRIPTION_REQUIRED, result.value.channels[0].access)
        assertEquals("p2", result.value.nextPageToken)
    }
}

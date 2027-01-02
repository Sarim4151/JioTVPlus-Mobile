package com.sarim.jiotvplus.mobile.feature.catalogue

import com.sarim.jiotvplus.mobile.core.network.ApiError
import com.sarim.jiotvplus.mobile.core.network.ApiRequest
import com.sarim.jiotvplus.mobile.core.network.ApiTransport
import com.sarim.jiotvplus.mobile.core.network.HttpMethod
import com.sarim.jiotvplus.mobile.core.network.NetworkResult
import java.net.URLEncoder

/**
 * Remote catalogue repository backed by an abstract [ApiTransport].
 * When [baseUrl] is blank or the transport is unconfigured, returns honest
 * failures instead of fabricating backend responses.
 */
class RemoteCatalogueRepository(
    private val transport: ApiTransport,
    private val baseUrl: String? = null
) : CatalogueRepository {

    override suspend fun loadHome(): CatalogueResult<HomeCatalogue> {
        val url = resolveUrl("/home") ?: return CatalogueResult.ServiceFailure
        return executeAndMap(ApiRequest(HttpMethod.GET, url)) { body ->
            CatalogueParser.parseHomeCatalogue(body)
        }
    }

    override suspend fun loadLiveChannels(pageToken: String?): CatalogueResult<ChannelSearchResult> {
        val suffix = if (pageToken.isNullOrBlank()) {
            "/channels"
        } else {
            "/channels?pageToken=${encode(pageToken)}"
        }
        val url = resolveUrl(suffix) ?: return CatalogueResult.ServiceFailure
        return executeAndMap(ApiRequest(HttpMethod.GET, url)) { body ->
            CatalogueParser.parseChannelList(body)
        }
    }

    override suspend fun searchChannels(query: String, pageToken: String?): CatalogueResult<ChannelSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return CatalogueResult.Success(ChannelSearchResult(emptyList(), null))
        }
        val pagePart = pageToken?.takeIf { it.isNotBlank() }?.let { "&pageToken=${encode(it)}" }.orEmpty()
        val url = resolveUrl("/search?q=${encode(trimmed)}$pagePart") ?: return CatalogueResult.ServiceFailure
        return executeAndMap(ApiRequest(HttpMethod.GET, url)) { body ->
            CatalogueParser.parseChannelList(body)
        }
    }

    override suspend fun loadProgrammeGuide(
        channelId: String,
        fromEpochMillis: Long,
        toEpochMillis: Long
    ): CatalogueResult<ProgrammeGuide> {
        val url = resolveUrl(
            "/epg/${encode(channelId)}?from=$fromEpochMillis&to=$toEpochMillis"
        ) ?: return CatalogueResult.ServiceFailure
        return executeAndMap(ApiRequest(HttpMethod.GET, url)) { body ->
            CatalogueParser.parseProgrammeGuide(body)
        }
    }

    private fun resolveUrl(path: String): String? {
        val base = baseUrl?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return null
        return base + path
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private suspend fun <T> executeAndMap(
        request: ApiRequest,
        parser: (String) -> T
    ): CatalogueResult<T> = when (val result = transport.execute(request)) {
        is NetworkResult.Success -> try {
            CatalogueResult.Success(parser(result.value.body))
        } catch (_: Exception) {
            CatalogueResult.ServiceFailure
        }
        is NetworkResult.Failure -> when (result.error) {
            ApiError.Unauthorized -> CatalogueResult.AuthenticationRequired
            ApiError.Forbidden -> CatalogueResult.AccessDenied
            ApiError.NetworkUnavailable -> CatalogueResult.NetworkFailure
            ApiError.DisallowedHost,
            ApiError.NotConfigured,
            ApiError.RateLimited,
            is ApiError.HttpFailure,
            is ApiError.ParseFailure,
            is ApiError.Unknown -> CatalogueResult.ServiceFailure
        }
    }
}

/**
 * Explicitly sanitized, non-proprietary preview fixtures for UI layout testing
 * and unit tests. Never represented as live JioTV+ backend data.
 */
object DemoCatalogueFixtures {
    const val NOTICE = "Sanitized local preview fixtures — not live service data."

    fun buildHome(nowEpochMillis: Long): HomeCatalogue {
        val halfHour = 30 * 60 * 1000L
        val slotStart = (nowEpochMillis / halfHour) * halfHour

        val channels = listOf(
            ChannelSummary(
                id = "demo-news-1",
                name = "World Desk 24",
                logoUrl = null,
                category = "News",
                access = ContentAccess.FREE,
                isAvailable = true,
                unavailableMessage = null,
                currentProgramme = ProgrammeSummary("Evening Briefing (Demo)", slotStart, slotStart + halfHour, "Simulated global news summary."),
                nextProgramme = ProgrammeSummary("Market Pulse (Demo)", slotStart + halfHour, slotStart + halfHour * 2, "Preview schedule slot.")
            ),
            ChannelSummary(
                id = "demo-sports-1",
                name = "Arena One HD",
                logoUrl = null,
                category = "Sports",
                access = ContentAccess.SUBSCRIPTION_REQUIRED,
                isAvailable = true,
                unavailableMessage = null,
                currentProgramme = ProgrammeSummary("Matchday Live (Demo)", slotStart, slotStart + halfHour * 2, "Sample live sports slot."),
                nextProgramme = ProgrammeSummary("Post-Match Analysis (Demo)", slotStart + halfHour * 2, slotStart + halfHour * 3, "Preview schedule slot.")
            ),
            ChannelSummary(
                id = "demo-cinema-1",
                name = "Silver Screen",
                logoUrl = null,
                category = "Movies",
                access = ContentAccess.SUBSCRIPTION_REQUIRED,
                isAvailable = true,
                unavailableMessage = null,
                currentProgramme = ProgrammeSummary("Midnight Horizon (Demo)", slotStart - halfHour, slotStart + halfHour * 2, "Sanitized movie fixture."),
                nextProgramme = ProgrammeSummary("Director's Cut (Demo)", slotStart + halfHour * 2, slotStart + halfHour * 4, "Preview schedule slot.")
            ),
            ChannelSummary(
                id = "demo-doc-1",
                name = "Earth & Science",
                logoUrl = null,
                category = "Documentary",
                access = ContentAccess.FREE,
                isAvailable = true,
                unavailableMessage = null,
                currentProgramme = ProgrammeSummary("Deep Ocean Frontiers (Demo)", slotStart, slotStart + halfHour * 2, "Sample documentary fixture."),
                nextProgramme = ProgrammeSummary("Orbital Views (Demo)", slotStart + halfHour * 2, slotStart + halfHour * 3, "Preview schedule slot.")
            ),
            ChannelSummary(
                id = "demo-kids-1",
                name = "Junior Orbit",
                logoUrl = null,
                category = "Kids",
                access = ContentAccess.FREE,
                isAvailable = false,
                unavailableMessage = "Preview unavailable in demo mode",
                currentProgramme = ProgrammeSummary("Sky Builders (Demo)", slotStart, slotStart + halfHour, "Sample kids fixture."),
                nextProgramme = ProgrammeSummary("Tiny Explorers (Demo)", slotStart + halfHour, slotStart + halfHour * 2, "Preview schedule slot.")
            )
        )

        val byId = channels.associateBy { it.id }
        return HomeCatalogue(
            sections = listOf(
                CatalogueSection("featured", "Featured Preview", listOf("demo-sports-1", "demo-cinema-1", "demo-news-1")),
                CatalogueSection("free-to-watch", "Free Preview Slots", listOf("demo-news-1", "demo-doc-1", "demo-kids-1"))
            ),
            channelsById = byId
        )
    }

    fun buildGuide(channelId: String, fromEpochMillis: Long, toEpochMillis: Long): ProgrammeGuide {
        val hour = 60 * 60 * 1000L
        val start = (fromEpochMillis / hour) * hour
        val programmes = mutableListOf<ProgrammeSummary>()
        var cursor = start
        var index = 1
        while (cursor < toEpochMillis && index <= 12) {
            programmes += ProgrammeSummary(
                title = "Demo Programme $index ($channelId)",
                startTimeEpochMillis = cursor,
                endTimeEpochMillis = cursor + hour,
                description = "Sanitized mock schedule block for UI and time-calculation testing."
            )
            cursor += hour
            index++
        }
        return ProgrammeGuide(
            channelId = channelId,
            programmes = programmes,
            windowStartEpochMillis = fromEpochMillis,
            windowEndEpochMillis = toEpochMillis
        )
    }
}

class DemoCatalogueRepository(
    private val clock: () -> Long = { System.currentTimeMillis() }
) : CatalogueRepository {
    override suspend fun loadHome(): CatalogueResult<HomeCatalogue> =
        CatalogueResult.Success(DemoCatalogueFixtures.buildHome(clock()))

    override suspend fun loadLiveChannels(pageToken: String?): CatalogueResult<ChannelSearchResult> {
        val channels = DemoCatalogueFixtures.buildHome(clock()).channelsById.values.toList()
        return CatalogueResult.Success(ChannelSearchResult(channels = channels, nextPageToken = null))
    }

    override suspend fun searchChannels(query: String, pageToken: String?): CatalogueResult<ChannelSearchResult> {
        val q = query.trim().lowercase()
        val channels = DemoCatalogueFixtures.buildHome(clock()).channelsById.values.filter { ch ->
            q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.category?.lowercase()?.contains(q) == true ||
                ch.currentProgramme?.title?.lowercase()?.contains(q) == true ||
                ch.nextProgramme?.title?.lowercase()?.contains(q) == true
        }
        return CatalogueResult.Success(ChannelSearchResult(channels = channels, nextPageToken = null))
    }

    override suspend fun loadProgrammeGuide(
        channelId: String,
        fromEpochMillis: Long,
        toEpochMillis: Long
    ): CatalogueResult<ProgrammeGuide> =
        CatalogueResult.Success(DemoCatalogueFixtures.buildGuide(channelId, fromEpochMillis, toEpochMillis))
}

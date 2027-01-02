package com.sarim.jiotvplus.mobile.feature.catalogue

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Defensive DTOs for future verified backend responses.
 * Uses ignoreUnknownKeys so evolving API envelopes fail gracefully.
 */
@Serializable
data class ProgrammeDto(
    val title: String? = null,
    @SerialName("startTimeEpochMillis") val startTimeEpochMillis: Long? = null,
    @SerialName("endTimeEpochMillis") val endTimeEpochMillis: Long? = null,
    val description: String? = null
)

@Serializable
data class ChannelDto(
    val id: String? = null,
    val name: String? = null,
    val logoUrl: String? = null,
    val category: String? = null,
    val access: String? = null,
    val isAvailable: Boolean = true,
    val unavailableMessage: String? = null,
    val currentProgramme: ProgrammeDto? = null,
    val nextProgramme: ProgrammeDto? = null
)

@Serializable
data class CatalogueSectionDto(
    val id: String? = null,
    val title: String? = null,
    val channelIds: List<String> = emptyList()
)

@Serializable
data class HomeCatalogueResponseDto(
    val sections: List<CatalogueSectionDto> = emptyList(),
    val channels: List<ChannelDto> = emptyList()
)

@Serializable
data class ChannelListResponseDto(
    val channels: List<ChannelDto> = emptyList(),
    val nextPageToken: String? = null
)

@Serializable
data class ProgrammeGuideResponseDto(
    val channelId: String? = null,
    val programmes: List<ProgrammeDto> = emptyList(),
    val windowStartEpochMillis: Long = 0L,
    val windowEndEpochMillis: Long = 0L
)

object CatalogueParser {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parseAccess(raw: String?): ContentAccess = when (raw?.trim()?.uppercase()) {
        "FREE", "OPEN" -> ContentAccess.FREE
        "SUBSCRIPTION", "SUBSCRIPTION_REQUIRED", "PREMIUM" -> ContentAccess.SUBSCRIPTION_REQUIRED
        "ACCOUNT_RESTRICTED", "RESTRICTED" -> ContentAccess.ACCOUNT_RESTRICTED
        "PARENTAL_CONTROL", "PARENTAL_CONTROL_RESTRICTED" -> ContentAccess.PARENTAL_CONTROL_RESTRICTED
        "DEVICE_UNSUPPORTED", "TV_ONLY" -> ContentAccess.DEVICE_UNSUPPORTED
        else -> ContentAccess.UNKNOWN
    }

    fun mapProgramme(dto: ProgrammeDto?): ProgrammeSummary? {
        val title = dto?.title?.trim().orEmpty()
        if (title.isEmpty()) return null
        return ProgrammeSummary(
            title = title,
            startTimeEpochMillis = dto?.startTimeEpochMillis,
            endTimeEpochMillis = dto?.endTimeEpochMillis,
            description = dto?.description?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun mapChannel(dto: ChannelDto): ChannelSummary? {
        val id = dto.id?.trim().orEmpty()
        val name = dto.name?.trim().orEmpty()
        if (id.isEmpty() || name.isEmpty()) return null
        val safeLogo = dto.logoUrl?.trim()?.takeIf { it.startsWith("https://") }
        return ChannelSummary(
            id = id,
            name = name,
            logoUrl = safeLogo,
            category = dto.category?.trim()?.takeIf { it.isNotEmpty() },
            access = parseAccess(dto.access),
            isAvailable = dto.isAvailable,
            unavailableMessage = dto.unavailableMessage?.trim()?.takeIf { it.isNotEmpty() },
            currentProgramme = mapProgramme(dto.currentProgramme),
            nextProgramme = mapProgramme(dto.nextProgramme)
        )
    }

    fun parseHomeCatalogue(rawJson: String): HomeCatalogue {
        val dto = json.decodeFromString(HomeCatalogueResponseDto.serializer(), rawJson)
        val channelsById = dto.channels.mapNotNull(::mapChannel).associateBy { it.id }
        val sections = dto.sections.mapNotNull { section ->
            val id = section.id?.trim().orEmpty()
            val title = section.title?.trim().orEmpty()
            if (id.isEmpty() || title.isEmpty()) return@mapNotNull null
            val validIds = section.channelIds.filter { channelsById.containsKey(it) }
            if (validIds.isEmpty()) return@mapNotNull null
            CatalogueSection(id = id, title = title, channelIds = validIds)
        }
        return HomeCatalogue(sections = sections, channelsById = channelsById)
    }

    fun parseChannelList(rawJson: String): ChannelSearchResult {
        val dto = json.decodeFromString(ChannelListResponseDto.serializer(), rawJson)
        return ChannelSearchResult(
            channels = dto.channels.mapNotNull(::mapChannel),
            nextPageToken = dto.nextPageToken?.takeIf { it.isNotBlank() }
        )
    }

    fun parseProgrammeGuide(rawJson: String): ProgrammeGuide {
        val dto = json.decodeFromString(ProgrammeGuideResponseDto.serializer(), rawJson)
        return ProgrammeGuide(
            channelId = dto.channelId.orEmpty(),
            programmes = dto.programmes.mapNotNull(::mapProgramme),
            windowStartEpochMillis = dto.windowStartEpochMillis,
            windowEndEpochMillis = dto.windowEndEpochMillis
        )
    }
}

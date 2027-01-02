package com.sarim.jiotvplus.mobile.feature.catalogue

data class ProgrammeSummary(
    val title: String,
    val startTimeEpochMillis: Long?,
    val endTimeEpochMillis: Long?,
    val description: String?
)

enum class ContentAccess {
    FREE,
    SUBSCRIPTION_REQUIRED,
    ACCOUNT_RESTRICTED,
    PARENTAL_CONTROL_RESTRICTED,
    DEVICE_UNSUPPORTED,
    UNKNOWN
}

data class ChannelSummary(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val category: String?,
    val access: ContentAccess,
    val isAvailable: Boolean,
    val unavailableMessage: String?,
    val currentProgramme: ProgrammeSummary?,
    val nextProgramme: ProgrammeSummary?
)

data class CatalogueSection(
    val id: String,
    val title: String,
    val channelIds: List<String>
)

data class HomeCatalogue(
    val sections: List<CatalogueSection>,
    val channelsById: Map<String, ChannelSummary>
)

data class ChannelSearchResult(
    val channels: List<ChannelSummary>,
    val nextPageToken: String?
)

data class ProgrammeGuide(
    val channelId: String,
    val programmes: List<ProgrammeSummary>,
    val windowStartEpochMillis: Long,
    val windowEndEpochMillis: Long
)

sealed interface CatalogueResult<out T> {
    data class Success<T>(val value: T) : CatalogueResult<T>
    data object AuthenticationRequired : CatalogueResult<Nothing>
    data object AccessDenied : CatalogueResult<Nothing>
    data object UnsupportedDevice : CatalogueResult<Nothing>
    data object NetworkFailure : CatalogueResult<Nothing>
    data object ServiceFailure : CatalogueResult<Nothing>
}

interface CatalogueRepository {
    suspend fun loadHome(): CatalogueResult<HomeCatalogue>
    suspend fun loadLiveChannels(pageToken: String? = null): CatalogueResult<ChannelSearchResult>
    suspend fun searchChannels(query: String, pageToken: String? = null): CatalogueResult<ChannelSearchResult>
    suspend fun loadProgrammeGuide(
        channelId: String,
        fromEpochMillis: Long,
        toEpochMillis: Long
    ): CatalogueResult<ProgrammeGuide>
}

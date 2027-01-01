package com.sarim.jiotvplus.mobile.feature.epg

import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.ProgrammeGuide
import com.sarim.jiotvplus.mobile.feature.catalogue.ProgrammeSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ProgrammeSlot(
    val programme: ProgrammeSummary,
    val isLiveNow: Boolean,
    val isUpcoming: Boolean,
    val progress: Float
)

object EpgTimeUtils {
    private val formatter12h = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val formatter24h = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val dayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

    fun isAiringNow(programme: ProgrammeSummary, nowEpochMillis: Long): Boolean {
        val start = programme.startTimeEpochMillis ?: return false
        val end = programme.endTimeEpochMillis ?: return false
        if (end <= start) return false
        return nowEpochMillis in start until end
    }

    fun isUpcoming(programme: ProgrammeSummary, nowEpochMillis: Long): Boolean {
        val start = programme.startTimeEpochMillis ?: return false
        return start > nowEpochMillis
    }

    fun progressFraction(programme: ProgrammeSummary, nowEpochMillis: Long): Float {
        val start = programme.startTimeEpochMillis ?: return 0f
        val end = programme.endTimeEpochMillis ?: return 0f
        if (end <= start) return 0f
        if (nowEpochMillis <= start) return 0f
        if (nowEpochMillis >= end) return 1f
        return ((nowEpochMillis - start).toDouble() / (end - start).toDouble()).toFloat()
    }

    fun formatTime(epochMillis: Long, zoneId: ZoneId, use24Hour: Boolean = false): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val fmt = if (use24Hour) formatter24h else formatter12h
        return zoned.format(fmt)
    }

    fun formatTimeRange(
        programme: ProgrammeSummary,
        zoneId: ZoneId,
        use24Hour: Boolean = false
    ): String {
        val start = programme.startTimeEpochMillis ?: return "Time TBD"
        val end = programme.endTimeEpochMillis ?: return formatTime(start, zoneId, use24Hour)
        return "${formatTime(start, zoneId, use24Hour)} – ${formatTime(end, zoneId, use24Hour)}"
    }

    fun formatDayLabel(epochMillis: Long, zoneId: ZoneId): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(dayFormatter)

    fun toSlots(programmes: List<ProgrammeSummary>, nowEpochMillis: Long): List<ProgrammeSlot> =
        programmes
            .sortedBy { it.startTimeEpochMillis ?: Long.MAX_VALUE }
            .map { prog ->
                ProgrammeSlot(
                    programme = prog,
                    isLiveNow = isAiringNow(prog, nowEpochMillis),
                    isUpcoming = isUpcoming(prog, nowEpochMillis),
                    progress = progressFraction(prog, nowEpochMillis)
                )
            }

    fun currentAndNext(
        programmes: List<ProgrammeSummary>,
        nowEpochMillis: Long
    ): Pair<ProgrammeSummary?, ProgrammeSummary?> {
        val sorted = programmes.sortedBy { it.startTimeEpochMillis ?: Long.MAX_VALUE }
        val current = sorted.firstOrNull { isAiringNow(it, nowEpochMillis) }
        val next = sorted.firstOrNull { isUpcoming(it, nowEpochMillis) }
        return current to next
    }
}

interface EpgRepository {
    suspend fun loadGuide(
        channelId: String,
        fromEpochMillis: Long,
        toEpochMillis: Long
    ): CatalogueResult<ProgrammeGuide>
}

class DefaultEpgRepository(
    private val catalogueRepository: CatalogueRepository
) : EpgRepository {
    override suspend fun loadGuide(
        channelId: String,
        fromEpochMillis: Long,
        toEpochMillis: Long
    ): CatalogueResult<ProgrammeGuide> {
        if (channelId.isBlank() || toEpochMillis <= fromEpochMillis) {
            return CatalogueResult.ServiceFailure
        }
        return catalogueRepository.loadProgrammeGuide(channelId, fromEpochMillis, toEpochMillis)
    }
}

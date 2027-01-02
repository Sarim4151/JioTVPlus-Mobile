package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.feature.catalogue.CatalogueResult
import com.sarim.jiotvplus.mobile.feature.catalogue.DemoCatalogueRepository
import com.sarim.jiotvplus.mobile.feature.catalogue.ProgrammeSummary
import com.sarim.jiotvplus.mobile.feature.epg.DefaultEpgRepository
import com.sarim.jiotvplus.mobile.feature.epg.EpgTimeUtils
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class EpgTimeUtilsTest {

    private val base = Instant.parse("2027-01-01T12:00:00Z").toEpochMilli()
    private val hour = 3_600_000L

    @Test
    fun airingAndUpcomingCalculations_areAccurate() {
        val current = ProgrammeSummary("Now", base, base + hour, null)
        val future = ProgrammeSummary("Later", base + hour, base + 2 * hour, null)
        val past = ProgrammeSummary("Earlier", base - hour, base, null)

        val now = base + 30 * 60_000L
        assertTrue(EpgTimeUtils.isAiringNow(current, now))
        assertFalse(EpgTimeUtils.isUpcoming(current, now))
        assertFalse(EpgTimeUtils.isAiringNow(future, now))
        assertTrue(EpgTimeUtils.isUpcoming(future, now))
        assertFalse(EpgTimeUtils.isAiringNow(past, now))
        assertFalse(EpgTimeUtils.isUpcoming(past, now))
    }

    @Test
    fun progressFraction_clampsBetweenZeroAndOne() {
        val prog = ProgrammeSummary("Show", base, base + hour, null)
        assertEquals(0f, EpgTimeUtils.progressFraction(prog, base - 10_000L), 0.001f)
        assertEquals(0.5f, EpgTimeUtils.progressFraction(prog, base + hour / 2), 0.001f)
        assertEquals(1f, EpgTimeUtils.progressFraction(prog, base + hour + 10_000L), 0.001f)
    }

    @Test
    fun formatTimeRange_respectsTimezoneAnd24HourPreference() {
        val prog = ProgrammeSummary("UTC Noon", base, base + hour, null)
        val utc = ZoneId.of("UTC")
        val ist = ZoneId.of("Asia/Kolkata")

        assertEquals("12:00 – 13:00", EpgTimeUtils.formatTimeRange(prog, utc, use24Hour = true))
        assertEquals("17:30 – 18:30", EpgTimeUtils.formatTimeRange(prog, ist, use24Hour = true))
    }

    @Test
    fun currentAndNext_selectsSortedSlots() {
        val programmes = listOf(
            ProgrammeSummary("Next", base + hour, base + 2 * hour, null),
            ProgrammeSummary("Now", base, base + hour, null),
            ProgrammeSummary("Later", base + 2 * hour, base + 3 * hour, null)
        )
        val (cur, nxt) = EpgTimeUtils.currentAndNext(programmes, base + 15 * 60_000L)
        assertEquals("Now", cur?.title)
        assertEquals("Next", nxt?.title)
    }

    @Test
    fun epgRepository_rejectsInvalidWindowOrChannel() = runTest {
        val epg = DefaultEpgRepository(DemoCatalogueRepository { base })
        assertEquals(CatalogueResult.ServiceFailure, epg.loadGuide("", base, base + hour))
        assertEquals(CatalogueResult.ServiceFailure, epg.loadGuide("ch-1", base + hour, base))
    }
}

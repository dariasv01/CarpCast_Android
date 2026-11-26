package com.david.carpcast.journal

import com.google.gson.Gson
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class JournalStatisticsTest {
    private val at = Instant.parse("2026-01-31T23:30:00Z").toEpochMilli()
    private fun session(catches: List<CatchRecord> = emptyList()) = FishingSession(
        startedAtMs = at - 3_600_000, endedAtMs = at + 3_600_000, locationName = "Example", catches = catches)

    @Test fun oldCapturesLoadWithOptionalFieldsEmpty() {
        val json = """{"id":"old","atMs":$at,"species":"carp","weightKg":2.5,"notes":"old note"}"""
        val record = Gson().fromJson(json, CatchRecord::class.java)
        assertNull(record.lengthCm)
        assertEquals("", record.bait)
        assertEquals("", record.technique)
        session(listOf(record)).validate()
    }

    @Test fun newFieldsSurviveTheJournalJsonRoundTrip() {
        val original = JournalArchive(sessions = listOf(session(listOf(CatchRecord(atMs = at,
            weightKg = 3.5, lengthCm = 58.0, bait = "Maíz", technique = "Fondo")))))
        val gson = Gson()
        assertEquals(original, gson.fromJson(gson.toJson(original), JournalArchive::class.java))
    }

    @Test fun summaryIncludesBlankSessionsAndCountsOnlyKnownWeights() {
        val sessions = listOf(session(), session(listOf(
            CatchRecord(atMs = at, weightKg = 3.5, bait = " Maíz ", technique = "Fondo"),
            CatchRecord(atMs = at, bait = "maíz", technique = " fondo "),
            CatchRecord(atMs = at, species = "bass", weightKg = 1.0))))
        val stats = journalStatistics(sessions, ZoneId.of("Europe/Madrid"))
        assertEquals(2, stats.sessions)
        assertEquals(1, stats.sessionsWithoutCatches)
        assertEquals(3, stats.catches)
        assertEquals(2, stats.weighedCatches)
        assertEquals(4.5, stats.recordedWeightKg, 0.0)
        assertEquals(3.5, stats.largestCatchKg!!, 0.0)
        assertEquals(mapOf("carp" to 2, "bass" to 1), stats.bySpecies)
        assertEquals(mapOf(YearMonth.of(2026, 2) to 3), stats.byMonth)
        assertEquals(mapOf(0 to 3), stats.byHour)
        assertEquals(mapOf("maíz" to 2), stats.byBait)
        assertEquals(mapOf("fondo" to 2), stats.byTechnique)
    }

    @Test fun emptyDiaryHasNoInventedWeightsOrCategories() {
        val stats = journalStatistics(emptyList())
        assertEquals(0, stats.sessions)
        assertEquals(0, stats.catches)
        assertEquals(0, stats.weighedCatches)
        assertNull(stats.largestCatchKg)
        assertTrue(stats.byBait.isEmpty())
    }

    @Test fun nonPositiveAndNonFiniteLengthsAreRejected() {
        for (length in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertTrue(runCatching { session(listOf(CatchRecord(atMs = at, lengthCm = length))).validate() }.isFailure)
        }
    }
}

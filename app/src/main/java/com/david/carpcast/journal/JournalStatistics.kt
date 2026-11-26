package com.david.carpcast.journal

import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.util.Locale

/** Descriptive counts only: they are not catch probabilities or CPUE estimates. */
data class JournalStatistics(
    val sessions: Int,
    val sessionsWithoutCatches: Int,
    val catches: Int,
    val recordedWeightKg: Double,
    val weighedCatches: Int,
    val largestCatchKg: Double?,
    val bySpecies: Map<String, Int>,
    val byMonth: Map<YearMonth, Int>,
    val byHour: Map<Int, Int>,
    val byBait: Map<String, Int>,
    val byTechnique: Map<String, Int>
)

fun journalStatistics(sessions: List<FishingSession>, zone: ZoneId = ZoneId.systemDefault()): JournalStatistics {
    val catches = sessions.flatMap { it.catches }
    val weights = catches.mapNotNull { it.weightKg?.takeIf { w -> w.isFinite() && w > 0 } }
    fun labels(values: List<String>): Map<String, Int> = values.map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }.groupingBy { it }.eachCount().toSortedMap()
    return JournalStatistics(
        sessions.size, sessions.count { it.catches.isEmpty() }, catches.size,
        weights.sum(), weights.size, weights.maxOrNull(),
        catches.groupingBy { it.species }.eachCount().toSortedMap(),
        catches.groupingBy { YearMonth.from(Instant.ofEpochMilli(it.atMs).atZone(zone)) }.eachCount().toSortedMap(),
        catches.groupingBy { Instant.ofEpochMilli(it.atMs).atZone(zone).hour }.eachCount().toSortedMap(),
        labels(catches.map { it.bait }), labels(catches.map { it.technique })
    )
}

package com.david.carpcast.journal

import com.david.carpcast.model.LocationModel
import com.david.carpcast.ui.HourlyEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONObject

data class SharedForecast(
    val date: String,
    val species: String,
    val generatedAt: String,
    val score: Int?,
    val windows: List<Pair<String, Int>>,
    val hours: List<HourlyEntry>,
    val location: LocationModel?,
    val historical: Boolean = false
) {
    fun locationLink(includeLocation: Boolean): String? = location?.takeIf {
        includeLocation && it.latitude.isFinite() && it.longitude.isFinite() &&
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
    }?.let { "https://www.google.com/maps/search/?api=1&query=${it.latitude},${it.longitude}" }
}

/** Share the saved values, never reconstruct or rescore an old journal silently. */
fun sessionSharedForecast(session: FishingSession): SharedForecast? = runCatching {
    val json = session.forecastJson ?: session.historicalForecastJson ?: return null
    val root = JSONObject(json)
    val zone = runCatching { ZoneId.of(root.optString("timezone")) }.getOrDefault(ZoneId.systemDefault())
    val day = Instant.ofEpochMilli(session.startedAtMs).atZone(ZoneId.systemDefault()).toLocalDate()
    val points = root.getJSONArray("forecasts")
    val hours = (0 until points.length()).mapNotNull { i ->
        val time = points.getJSONObject(i).optString("time")
        val ms = com.david.carpcast.util.TimeUtils.parseTimeMs(time) ?: return@mapNotNull null
        if (Instant.ofEpochMilli(ms).atZone(zone).toLocalDate() != day) return@mapNotNull null
        forecastAtCatch(json, ms, session.targetSpecies)?.hour
    }.distinctBy { it.time }.sortedBy { it.time }
    if (hours.isEmpty()) return null
    val scores = hours.mapNotNull { it.score }
    val location = if (session.latitude != null && session.longitude != null)
        LocationModel(session.locationName, session.latitude, session.longitude) else null
    SharedForecast(day.toString(), session.targetSpecies, root.optString("generatedAt"),
        scores.takeIf { it.isNotEmpty() }?.average()?.toInt(),
        com.david.carpcast.ui.ForecastWindows.upcoming(hours, 0L), hours, location,
        historical = root.optString("source") == "historical_reanalysis" || session.forecastJson == null)
}.getOrNull()

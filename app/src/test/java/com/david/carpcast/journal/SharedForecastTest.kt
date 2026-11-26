package com.david.carpcast.journal

import com.david.carpcast.model.LocationModel
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedForecastTest {
    private val snapshot = """{
        "species":"carp","timezone":"UTC","generatedAt":"2026-01-01T00:00:00Z",
        "forecasts":[
        {"time":"2026-01-01T12:00:00Z","activity":{"overall":15},"activityBySpecies":{"pike":{"overall":73}},"weather":{"temperature":9.0}},
        {"time":"2026-01-01T13:00:00Z","activity":{"overall":25},"activityBySpecies":{"pike":{"overall":75}},"weather":{"temperature":10.0}},
        {"time":"2026-01-02T12:00:00Z","activity":{"overall":99},"weather":{"temperature":20.0}}
        ]} """
    private fun session() = FishingSession(startedAtMs = Instant.parse("2026-01-01T12:00:00Z").toEpochMilli(),
        locationName = "Example reservoir", targetSpecies = "pike", latitude = 40.0, longitude = -3.0,
        forecastJson = snapshot)

    @Test fun sharingUsesTheSavedSpeciesAndSelectedDayWithoutRescoring() {
        val shared = sessionSharedForecast(session())!!
        assertEquals("pike", shared.species)
        assertEquals(74, shared.score)
        assertEquals(2, shared.hours.size)
        assertEquals(listOf(73, 75), shared.hours.map { it.score })
        assertEquals("2026-01-01", shared.date)
        assertEquals("2026-01-01T00:00:00Z", shared.generatedAt)
        assertFalse(shared.historical)
        assertEquals(1, shared.windows.size)
    }

    @Test fun missingSpeciesIndexIsNeverBorrowedFromAnotherSpecies() {
        assertNull(sessionSharedForecast(session().copy(targetSpecies = "catfish"))!!.score)
    }

    @Test fun reconstructionIsClearlyMarkedAndOriginalHasPrecedence() {
        val reconstruction = snapshot.replace("\"species\":\"carp\"", "\"source\":\"historical_reanalysis\",\"species\":\"carp\"")
        assertTrue(sessionSharedForecast(session().copy(forecastJson = null, historicalForecastJson = reconstruction))!!.historical)
        assertFalse(sessionSharedForecast(session().copy(historicalForecastJson = reconstruction))!!.historical)
    }

    @Test fun locationIsIncludedOnlyWhenEnabledAndValid() {
        val shared = sessionSharedForecast(session())!!
        assertEquals("https://www.google.com/maps/search/?api=1&query=40.0,-3.0", shared.locationLink(true))
        assertNull(shared.locationLink(false))
        assertNull(shared.copy(location = null).locationLink(true))
        assertNull(shared.copy(location = LocationModel("Bad", Double.NaN, -3.0)).locationLink(true))
        assertNull(shared.copy(location = LocationModel("Bad", 91.0, -3.0)).locationLink(true))
    }

    @Test fun missingOrMalformedSnapshotsDoNotOfferSharing() {
        assertNull(sessionSharedForecast(session().copy(forecastJson = null)))
        assertNull(sessionSharedForecast(session().copy(forecastJson = "invalid")))
    }
}

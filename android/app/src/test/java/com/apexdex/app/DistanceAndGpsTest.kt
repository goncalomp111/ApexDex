package com.apexdex.app

import com.apexdex.app.core.hardware.LocationPoint
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.service.RecordedRoutePoint
import com.apexdex.app.service.RoadTripRecordingCoordinator
import com.apexdex.app.service.simplifyRoutePoints
import com.apexdex.app.ui.components.RoutePoint
import com.apexdex.app.ui.components.buildGpxXml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceAndGpsTest {

    @Test
    fun `formatDistance shows meters below 1000m and Portuguese km at or above 1000m`() {
        assertEquals("0 m", formatDistance(0.0))
        assertEquals("450 m", formatDistance(0.45))
        assertEquals("999 m", formatDistance(0.999))
        assertEquals("1,0 km", formatDistance(1.0))
        assertEquals("12,4 km", formatDistance(12.43))
    }

    @Test
    fun `recording coordinator filters low accuracy and stationary GPS drift`() {
        val coordinator = RoadTripRecordingCoordinator()
        coordinator.startFresh()

        // Ponto inicial válido
        coordinator.onNewLocation(
            LocationPoint(latitude = 40.3219, longitude = -7.6131, speedKmh = 0.0, speedMps = 0.0, accuracyMeters = 8f)
        )
        // Ponto com baixa precisão (> 30m) deve ser ignorado
        coordinator.onNewLocation(
            LocationPoint(latitude = 40.3250, longitude = -7.6131, speedKmh = 30.0, speedMps = 8.3, accuracyMeters = 45f)
        )
        assertEquals(0.0, coordinator.metrics.value.distanceKm, 0.0001)

        // Micro-oscilação parado (< 2m com speed < 0.5 m/s) não deve somar metros fantasma
        coordinator.onNewLocation(
            LocationPoint(latitude = 40.321908, longitude = -7.6131, speedKmh = 0.0, speedMps = 0.0, accuracyMeters = 10f)
        )
        assertEquals(0.0, coordinator.metrics.value.distanceKm, 0.0001)

        // Movimento real (~111m a norte) com boa precisão deve somar corretamente
        coordinator.onNewLocation(
            LocationPoint(latitude = 40.3229, longitude = -7.6131, speedKmh = 45.0, speedMps = 12.5, accuracyMeters = 6f)
        )
        assertTrue(coordinator.metrics.value.distanceKm in 0.10..0.12)
    }

    @Test
    fun `simplifyRoutePoints caps above 500 points preserving endpoints and buildGpxXml emits valid GPX`() {
        val raw = (0 until 750).map { i ->
            RecordedRoutePoint(
                lat = 40.30 + i * 0.0001,
                lng = -7.60 - i * 0.0001,
                alt = 1200.0 + i * 0.5,
                speedKmh = 60.0,
                gForce = 0.4,
                timestamp = 1700000000000L + i * 1000L
            )
        }
        val simplified = simplifyRoutePoints(raw, maxPoints = 500)
        assertEquals(500, simplified.size)
        assertEquals(raw.first().lat, simplified.first().lat, 0.000001)
        assertEquals(raw.last().lat, simplified.last().lat, 0.000001)

        val item = ContentItem(
            id = 42,
            authorId = 1,
            authorUsername = "diogo_gt",
            title = "Serra da Estrela N339",
            description = "Curvas",
            category = ContentCategory.ROAD_TRIP,
            captureMode = "LIVE",
            imageUrl = null,
            latitude = 40.32,
            longitude = -7.61,
            locationName = "Torre",
            distanceKm = 42.0,
            avgSpeedKmh = 64.0,
            maxGForce = 0.9,
            roadSmoothness = 88.0,
            routePointsJson = null,
            vehicleMake = null,
            vehicleModel = null,
            vehicleYear = null,
            rarity = null,
            likesCount = 0,
            commentsCount = 0,
            ratingsCount = 0,
            avgRating = 0.0,
            viewsCount = 0,
            createdAt = "2026-12-12T12:00:00Z"
        )
        val gpx = buildGpxXml(
            item,
            listOf(
                RoutePoint(lat = 40.30, lng = -7.60, alt = 1200.0, timestamp = 1700000000000L),
                RoutePoint(lat = 40.32, lng = -7.61, alt = 1993.0, timestamp = 1700000600000L)
            )
        )
        assertTrue(gpx.contains("<gpx version=\"1.1\""))
        assertTrue(gpx.contains("<trkpt lat=\"40.300000\" lon=\"-7.600000\">"))
        assertTrue(gpx.contains("<ele>1993.0</ele>"))
        assertTrue(gpx.contains("</gpx>"))
    }
}

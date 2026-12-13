package com.project.argus.data.navigation

import com.project.argus.domain.navigation.GeoPoint
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenRouteServiceClientTest {

    private val clientWithKey = OpenRouteServiceClient(apiKey = "test-ors-key")

    @Test
    fun parseGeocodeResponse_mapsGeoJsonLonLatOrderToGeoPointLatLon() {
        val geocodeJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [74.6076, 42.8765]
                  },
                  "properties": {
                    "label": "Дубовый парк, Бишкек, Кыргызстан"
                  }
                }
              ]
            }
        """.trimIndent()

        val point = clientWithKey.parseGeocodeResponse(geocodeJson)

        assertNotNull(point)
        assertEquals(42.8765, point!!.latitude, 1e-6)
        assertEquals(74.6076, point.longitude, 1e-6)
    }

    @Test
    fun parseDirectionsResponse_extractsRussianStepsWayPointsAndSanitizesTypography() {
        val directionsJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [
                      [74.6037, 42.8756],
                      [74.6050, 42.8756],
                      [74.6063, 42.8762],
                      [74.6076, 42.8765]
                    ]
                  },
                  "properties": {
                    "segments": [
                      {
                        "distance": 205.4,
                        "duration": 148.0,
                        "steps": [
                          {
                            "distance": 110.2,
                            "duration": 79.0,
                            "type": 11,
                            "instruction": "Двигайтесь на восток по проспекту Чуй",
                            "name": "Чүй",
                            "maneuver": { "bearing_after": 90 },
                            "way_points": [0, 1]
                          },
                          {
                            "distance": 65.0,
                            "duration": 47.0,
                            "type": 0,
                            "instruction": "Поверните налево на перекрестке",
                            "way_points": [1, 2]
                          },
                          {
                            "distance": 30.2,
                            "duration": 22.0,
                            "type": 10,
                            "instruction": "Вы прибудете в пункт назначения",
                            "way_points": [2, 3]
                          }
                        ]
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val route = clientWithKey.parseDirectionsResponse(directionsJson, destinationName = "Дубовый парк")

        assertNotNull(route)
        assertEquals("Дубовый парк", route!!.destinationName)
        assertEquals(205.4, route.totalDistanceMeters, 0.01)
        assertEquals(3, route.steps.size)
        assertTrue(route.steps.first().kyrgyzInstruction!!.startsWith("Чыгыш тарапка жүрүңүз. Чүй"))
        assertEquals("Көздөгөн жерге келдиңиз", route.steps.last().kyrgyzInstruction)

        assertEquals("Двигайтесь на восток по проспекту Чуй", route.steps[0].instruction)
        assertEquals(42.8756, route.steps[0].targetPoint.latitude, 1e-6)
        assertEquals(74.6050, route.steps[0].targetPoint.longitude, 1e-6)

        assertEquals("Поверните налево на перекрестке", route.steps[1].instruction)
        assertEquals(42.8762, route.steps[1].targetPoint.latitude, 1e-6)
        assertEquals(74.6063, route.steps[1].targetPoint.longitude, 1e-6)

        assertEquals(42.8765, route.steps[2].targetPoint.latitude, 1e-6)
        assertEquals(74.6076, route.steps[2].targetPoint.longitude, 1e-6)
    }

    @Test
    fun blankApiKey_immediatelyFailsWithoutNetworkCall() = runTest {
        val unconfigured = OpenRouteServiceClient(apiKey = "   ")

        val geoRes = unconfigured.geocodeDestination("Дубовый парк")
        assertTrue(geoRes.isFailure)
        assertTrue(geoRes.exceptionOrNull() is IllegalStateException)

        val routeRes = unconfigured.fetchWalkingRoute(
            start = GeoPoint(42.8756, 74.6037),
            destination = GeoPoint(42.8765, 74.6076),
            destinationName = "Дубовый парк"
        )
        assertTrue(routeRes.isFailure)
        assertTrue(routeRes.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun buildDirectionsRequestJson_serializesLonLatOrderAndRussianInstructionsFlag() {
        val json = clientWithKey.buildDirectionsRequestJson(
            start = GeoPoint(latitude = 42.8756, longitude = 74.6037),
            destination = GeoPoint(latitude = 42.8765, longitude = 74.6076)
        )
        assertTrue(json.contains("\"language\":\"ru\""))
        assertTrue(json.contains("\"instructions\":true"))
        assertTrue(json.contains("[74.6037,42.8756]"))
        assertTrue(json.contains("[74.6076,42.8765]"))
    }

    @Test
    fun malformedOrEmptyJson_returnsNullSafelyWithoutThrowing() {
        assertNull(clientWithKey.parseGeocodeResponse("{not-valid-json"))
        assertNull(clientWithKey.parseGeocodeResponse("""{"features":[]}"""))
        assertNull(clientWithKey.parseDirectionsResponse("[]", "Парк"))
        assertNull(clientWithKey.parseDirectionsResponse("""{"features":[{"properties":{"segments":[]}}]}""", "Парк"))
    }

    @Test
    fun parseDirectionsResponse_outOfRangeLatOrLon_returnsNull() {
        val outOfBoundsJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [
                      [74.6037, 42.8756],
                      [220.0, 95.0]
                    ]
                  },
                  "properties": {
                    "segments": [
                      {
                        "distance": 50.0,
                        "steps": [
                          {
                            "distance": 50.0,
                            "instruction": "Идите прямо",
                            "way_points": [0, 1]
                          }
                        ]
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        assertNull(clientWithKey.parseDirectionsResponse(outOfBoundsJson, "Парк"))
    }

    @Test
    fun defaultBaseUrl_usesUnifiedHeigitEndpoint() {
        assertEquals("https://api.heigit.org", OpenRouteServiceClient.DEFAULT_BASE_URL)
    }

    @Test
    fun buildGeocodeUrl_usesPeliasPathWithFocusAndExcludesApiKeyFromQuery() {
        val url = clientWithKey.buildGeocodeUrl(
            query = "Дубовый парк",
            focus = GeoPoint(latitude = 42.8746, longitude = 74.5698)
        )

        assertTrue(url.startsWith("https://api.heigit.org/pelias/v1/search?text="))
        assertTrue(url.contains("&focus.point.lat=42.8746"))
        assertTrue(url.contains("&focus.point.lon=74.5698"))
        assertTrue(url.contains("&boundary.country=KG"))
        assertTrue(url.contains("&size=1"))
        assertFalse("API key must be sent in Authorization header, never in URL query", url.contains("api_key"))
        assertFalse("Raw API key value must never appear in URL", url.contains("test-ors-key"))
    }

    @Test
    fun buildDirectionsUrl_usesHeigitFootWalkingGeoJsonEndpointAndTrimsTrailingSlash() {
        assertEquals(
            "https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson",
            clientWithKey.buildDirectionsUrl()
        )
        val customClient = OpenRouteServiceClient(
            apiKey = "test-ors-key",
            baseUrl = "https://proxy.example.org/"
        )
        assertEquals(
            "https://proxy.example.org/openrouteservice/v2/directions/foot-walking/geojson",
            customClient.buildDirectionsUrl()
        )
    }
}

package com.project.argus.domain.navigation

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewWalkingRouteTest {
    private val start = GeoPoint(42.88, 74.59)
    private val end = GeoPoint(42.88, 74.61)
    private val calls = mutableListOf<Pair<String, GeoPoint>>()
    private val provider = object : RouteProvider {
        override suspend fun geocodeDestination(query: String, focus: GeoPoint): Result<GeoPoint> {
            calls += query to focus
            return when (query) {
                "ЦУМ" -> Result.success(end)
                "?" -> Result.failure(IllegalArgumentException())
                else -> Result.success(start)
            }
        }

        override suspend fun fetchWalkingRoute(
            start: GeoPoint, destination: GeoPoint, destinationName: String
        ): Result<NavigationRoute> {
            assertEquals(this@PreviewWalkingRouteTest.start, start)
            assertEquals(end, destination)
            return Result.success(NavigationRoute(destinationName, listOf(RouteStep("Прямо", 80.0, end)), 80.0))
        }
    }

    @Test
    fun `preview works without location and focuses destination on resolved start`() = runTest {
        val result = PreviewWalkingRoute(provider)(" Площадь ", " ЦУМ ") as RoutePreview.Ready
        assertEquals(listOf("Площадь" to BISHKEK_CENTER, "ЦУМ" to start), calls)
        assertEquals("ЦУМ", result.route.destinationName)
        assertEquals("Прямо", result.route.steps.single().instruction)
    }

    @Test
    fun `invalid requests do not contact provider`() = runTest {
        assertTrue(PreviewWalkingRoute(null)("А", "Б") is RoutePreview.Error)
        assertTrue(PreviewWalkingRoute(provider)(" ", "Б") is RoutePreview.Error)
        assertTrue(PreviewWalkingRoute(provider)("А", "а ") is RoutePreview.Error)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `unknown start stops early and same coordinates are rejected`() = runTest {
        assertTrue(PreviewWalkingRoute(provider)("?", "ЦУМ") is RoutePreview.Error)
        assertEquals(1, calls.size)
        assertTrue(PreviewWalkingRoute(provider)("А", "Б") is RoutePreview.Error)
    }
}

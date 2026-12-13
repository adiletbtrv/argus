package com.project.argus.domain.navigation

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class RouteStep(
    val instruction: String,
    val distanceMeters: Double,
    val targetPoint: GeoPoint,
    val kyrgyzInstruction: String? = null
)

data class NavigationRoute(
    val destinationName: String,
    val steps: List<RouteStep>,
    val totalDistanceMeters: Double
)

data class RouteProgress(
    val isActive: Boolean = false,
    val destinationName: String = "",
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentInstruction: String = "",
    val distanceToNextMeters: Double = 0.0,
    val hasArrived: Boolean = false,
    val kyrgyzInstruction: String? = null
)

val BISHKEK_CENTER = GeoPoint(latitude = 42.8746, longitude = 74.5698)

object Haversine {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(from: GeoPoint, to: GeoPoint): Double {
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)

        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val a = (sinLat * sinLat + cos(lat1) * cos(lat2) * sinLon * sinLon).coerceIn(0.0, 1.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }
}

interface RouteProvider {
    suspend fun geocodeDestination(
        query: String,
        focus: GeoPoint = BISHKEK_CENTER
    ): Result<GeoPoint>

    suspend fun fetchWalkingRoute(
        start: GeoPoint,
        destination: GeoPoint,
        destinationName: String
    ): Result<NavigationRoute>

    companion object {
        val BISHKEK_CENTER = GeoPoint(latitude = 42.8746, longitude = 74.5698)
    }
}

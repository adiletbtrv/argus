package com.project.argus.data.navigation

import com.project.argus.domain.navigation.GeoPoint
import com.project.argus.domain.navigation.NavigationRoute
import com.project.argus.domain.navigation.RouteProvider
import com.project.argus.domain.navigation.RouteStep
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// OpenRouteService HTTP client for geocoding and turn-by-turn pedestrian routing in Russian.
class OpenRouteServiceClient(
    private val apiKey: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val baseUrl: String = DEFAULT_BASE_URL
) : RouteProvider {

    override suspend fun geocodeDestination(
        query: String,
        focus: GeoPoint
    ): Result<GeoPoint> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalStateException("ORS API key is not configured"))
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return Result.failure(IllegalArgumentException("Destination query is blank"))
        }

        return withContext(ioDispatcher) {
            runCatching {
                val urlString = buildGeocodeUrl(cleanQuery, focus)

                val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", cleanKey)
                    setRequestProperty("Accept", "application/json")
                }

                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        throw IOException("ORS geocode failed with HTTP $code")
                    }
                    val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                    parseGeocodeResponse(body)
                        ?: throw NoSuchElementException("No coordinates found for '$cleanQuery'")
                } finally {
                    connection.disconnect()
                }
            }
        }
    }

    override suspend fun fetchWalkingRoute(
        start: GeoPoint,
        destination: GeoPoint,
        destinationName: String
    ): Result<NavigationRoute> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalStateException("ORS API key is not configured"))
        }

        return withContext(ioDispatcher) {
            runCatching {
                val url = URL(buildDirectionsUrl())
                val payloadBytes = buildDirectionsRequestJson(start, destination)
                    .toByteArray(StandardCharsets.UTF_8)

                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", cleanKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/geo+json, application/json")
                }

                try {
                    connection.outputStream.use { stream ->
                        stream.write(payloadBytes)
                        stream.flush()
                    }
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        throw IOException("ORS directions failed with HTTP $code")
                    }
                    val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                    parseDirectionsResponse(body, destinationName)
                        ?: throw IOException("Unable to parse ORS walking route")
                } finally {
                    connection.disconnect()
                }
            }
        }
    }

    internal fun buildGeocodeUrl(query: String, focus: GeoPoint): String {
        val encodedQuery = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return "${baseUrl.trimEnd('/')}/pelias/v1/search" +
            "?text=$encodedQuery" +
            "&focus.point.lat=${focus.latitude}" +
            "&focus.point.lon=${focus.longitude}" +
            "&boundary.country=KG" +
            "&size=1"
    }

    internal fun buildDirectionsUrl(): String {
        return "${baseUrl.trimEnd('/')}/openrouteservice/v2/directions/foot-walking/geojson"
    }

    internal fun buildDirectionsRequestJson(start: GeoPoint, destination: GeoPoint): String {
        val coordinates = JSONArray()
            .put(JSONArray().put(start.longitude).put(start.latitude))
            .put(JSONArray().put(destination.longitude).put(destination.latitude))
        return JSONObject()
            .put("coordinates", coordinates)
            .put("language", "ru")
            .put("instructions", true)
            .put("maneuvers", true)
            .toString()
    }

    internal fun parseGeocodeResponse(json: String): GeoPoint? = runCatching {
        val root = JSONObject(json)
        val features = root.optJSONArray("features") ?: return null
        if (features.length() == 0) return null

        val coords = features.getJSONObject(0)
            .optJSONObject("geometry")
            ?.optJSONArray("coordinates")
            ?: return null
        if (coords.length() < 2) return null

        val longitude = coords.getDouble(0)
        val latitude = coords.getDouble(1)
        if (latitude.isNaN() || longitude.isNaN() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            return null
        }
        GeoPoint(latitude = latitude, longitude = longitude)
    }.getOrNull()

    internal fun parseDirectionsResponse(json: String, destinationName: String): NavigationRoute? = runCatching {
        val root = JSONObject(json)
        val features = root.optJSONArray("features") ?: return null
        if (features.length() == 0) return null

        val feature = features.getJSONObject(0)
        val coordsArray = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return null
        if (coordsArray.length() == 0) return null

        val segments = feature.optJSONObject("properties")?.optJSONArray("segments") ?: return null
        if (segments.length() == 0) return null

        val segment = segments.getJSONObject(0)
        val totalDistance = segment.optDouble("distance", 0.0)
        val stepsArray = segment.optJSONArray("steps") ?: return null
        if (stepsArray.length() == 0) return null

        val parsedSteps = ArrayList<RouteStep>(stepsArray.length())
        for (i in 0 until stepsArray.length()) {
            val stepObj = stepsArray.getJSONObject(i)
            val rawInstruction = stepObj.optString("instruction", "").trim()
            if (rawInstruction.isEmpty()) continue

            val sanitizedInstruction = normalizeRussianTypography(rawInstruction)
            val stepDistance = stepObj.optDouble("distance", 0.0)
            val wayPoints = stepObj.optJSONArray("way_points")
            val targetIdx = if (wayPoints != null && wayPoints.length() >= 2) {
                wayPoints.getInt(1).coerceIn(0, coordsArray.length() - 1)
            } else {
                coordsArray.length() - 1
            }
            val coordPair = coordsArray.getJSONArray(targetIdx)
            if (coordPair.length() < 2) return null
            val lon = coordPair.getDouble(0)
            val lat = coordPair.getDouble(1)
            if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return null
            }
            val targetPoint = GeoPoint(
                latitude = lat,
                longitude = lon
            )
            parsedSteps.add(
                RouteStep(
                    instruction = sanitizedInstruction,
                    distanceMeters = stepDistance,
                    targetPoint = targetPoint,
                    kyrgyzInstruction = KyrgyzManeuver.describe(
                        stepObj.optInt("type", -1),
                        stepObj.optString("name").trim(),
                        stepDistance,
                        stepObj.optInt("exit_number", 0),
                        stepObj.optJSONObject("maneuver")?.optInt("bearing_after", -1) ?: -1
                    )
                )
            )
        }

        if (parsedSteps.isEmpty()) return null

        val cleanDestination = normalizeRussianTypography(destinationName.trim())
            .ifEmpty { "Точка назначения" }
        val resolvedTotal = if (totalDistance > 0.0) {
            totalDistance
        } else {
            parsedSteps.sumOf { it.distanceMeters }
        }

        NavigationRoute(
            destinationName = cleanDestination,
            steps = parsedSteps,
            totalDistanceMeters = resolvedTotal
        )
    }.getOrNull()

    private fun normalizeRussianTypography(text: String): String {
        return text
            .replace('\u0451', 'е')
            .replace('\u0401', 'Е')
            .replace('\u2014', '-')
            .replace('\u2013', '-')
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.heigit.org"
        private const val TIMEOUT_MS = 10_000
    }
}

package com.project.argus.ui.eyesfree

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import com.project.argus.domain.navigation.GeoPoint

private const val LOCATION_MIN_TIME_MS = 3_000L
private const val LOCATION_MIN_DISTANCE_M = 3f

// Streams live GPS and network location updates via standard Android LocationManager.
@Composable
fun LocationTracker(
    hasLocationPermission: Boolean,
    onLocationUpdated: (GeoPoint) -> Unit
) {
    if (!hasLocationPermission) return

    val context = LocalContext.current
    val currentOnLocationUpdated by rememberUpdatedState(onLocationUpdated)

    DisposableEffect(context, hasLocationPermission) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            return@DisposableEffect onDispose { }
        }

        val locationManager = runCatching {
            context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull() ?: return@DisposableEffect onDispose { }

        val listener = LocationListenerCompat { location ->
            location.toValidGeoPoint()?.let(currentOnLocationUpdated)
        }

        val initialLocation = pickBestLastKnownLocation(locationManager, hasFine = hasFine)
        initialLocation?.toValidGeoPoint()?.let(currentOnLocationUpdated)

        registerLocationUpdates(
            locationManager = locationManager,
            hasFine = hasFine,
            listener = listener
        )

        onDispose {
            runCatching { locationManager.removeUpdates(listener) }
        }
    }
}

@SuppressLint("MissingPermission")
private fun pickBestLastKnownLocation(
    locationManager: LocationManager,
    hasFine: Boolean
): Location? {
    val candidates = buildList {
        if (hasFine) {
            runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }
                .getOrNull()?.let(::add)
        }
        runCatching { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }
            .getOrNull()?.let(::add)
    }
    return candidates.maxWithOrNull(
        compareBy<Location> { it.time }.thenByDescending { if (it.hasAccuracy()) it.accuracy else Float.MAX_VALUE }
    )
}

@SuppressLint("MissingPermission")
private fun registerLocationUpdates(
    locationManager: LocationManager,
    hasFine: Boolean,
    listener: LocationListenerCompat
) {
    val providers = buildList {
        if (hasFine) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }
    for (provider in providers) {
        runCatching {
            if (locationManager.isProviderEnabled(provider)) {
                locationManager.requestLocationUpdates(
                    provider,
                    LOCATION_MIN_TIME_MS,
                    LOCATION_MIN_DISTANCE_M,
                    listener,
                    Looper.getMainLooper()
                )
            }
        }
    }
}

private fun Location.toValidGeoPoint(): GeoPoint? {
    if (latitude.isNaN() || longitude.isNaN()) return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return GeoPoint(latitude = latitude, longitude = longitude)
}

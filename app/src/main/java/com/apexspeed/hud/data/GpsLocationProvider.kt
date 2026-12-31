package com.apexspeed.hud.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.apexspeed.hud.model.GpsSignalQuality
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

data class GpsReading(
    val speedKmh: Float,
    val distanceDeltaKm: Float,
    val accuracyMeters: Float,
    val quality: GpsSignalQuality,
    val timestampMs: Long,
    val latitude: Double,
    val longitude: Double,
    val bearingDegrees: Float?
)

class GpsLocationProvider(context: Context) {

    private val client: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)

    @SuppressLint("MissingPermission")
    fun locationUpdates(): Flow<GpsReading> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 600L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        var previousLocation: Location? = null
        var filteredSpeedKmh = 0f

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val accuracy = if (loc.hasAccuracy()) loc.accuracy else 99f
                val quality = when {
                    accuracy <= 6f -> GpsSignalQuality.EXCELLENT
                    accuracy <= 14f -> GpsSignalQuality.GOOD
                    accuracy <= 30f -> GpsSignalQuality.WEAK
                    else -> GpsSignalQuality.SEARCHING
                }

                // Prefer Doppler hardware speed when available; fallback to displacement / time
                val rawSpeedMs = when {
                    loc.hasSpeed() && (!loc.hasSpeedAccuracy() || loc.speedAccuracyMetersPerSecond < 3.5f) -> {
                        loc.speed.coerceAtLeast(0f)
                    }
                    previousLocation != null -> {
                        val dtSec = (loc.time - previousLocation!!.time) / 1000f
                        if (dtSec in 0.2f..5f) {
                            val distM = previousLocation!!.distanceTo(loc)
                            if (distM > accuracy * 0.6f) distM / dtSec else 0f
                        } else 0f
                    }
                    else -> 0f
                }

                val rawKmh = rawSpeedMs * 3.6f

                // Anti-noise filter: clamp residual GPS drift under 2 km/h when stopped
                val clampedKmh = if (rawKmh < 2.0f) 0f else rawKmh.coerceAtMost(360f)

                // Reject impossible single-frame spikes unless acceleration is plausible
                val delta = clampedKmh - filteredSpeedKmh
                val maxPlausibleJump = 38f // ~1g+ over ~1s margin
                val cleanTarget = if (abs(delta) > maxPlausibleJump && accuracy > 12f) {
                    filteredSpeedKmh + delta.coerceIn(-maxPlausibleJump, maxPlausibleJump)
                } else {
                    clampedKmh
                }

                // Adaptive EMA smoothing for rock-solid highway reads + crisp launches
                val alpha = if (cleanTarget == 0f) 0.55f else if (abs(cleanTarget - filteredSpeedKmh) > 8f) 0.50f else 0.35f
                filteredSpeedKmh = if (cleanTarget == 0f && filteredSpeedKmh < 1.2f) {
                    0f
                } else {
                    filteredSpeedKmh + (cleanTarget - filteredSpeedKmh) * alpha
                }

                // Accumulate distance only when moving and accuracy is usable
                var distanceDeltaKm = 0f
                val prev = previousLocation
                val movedMeters = prev?.distanceTo(loc) ?: 0f
                if (prev != null && accuracy <= 25f && filteredSpeedKmh >= 2.0f) {
                    if (movedMeters in 0.5f..250f) {
                        distanceDeltaKm = movedMeters / 1000f
                    }
                }

                // Extract GPS bearing when available or derive from real displacement
                val resolvedBearing: Float? = when {
                    loc.hasBearing() && filteredSpeedKmh >= 2.5f -> ((loc.bearing % 360f) + 360f) % 360f
                    prev != null && movedMeters >= 3.0f && filteredSpeedKmh >= 2.5f -> {
                        ((prev.bearingTo(loc) % 360f) + 360f) % 360f
                    }
                    else -> null
                }

                previousLocation = loc

                trySend(
                    GpsReading(
                        speedKmh = filteredSpeedKmh,
                        distanceDeltaKm = distanceDeltaKm,
                        accuracyMeters = accuracy,
                        quality = quality,
                        timestampMs = loc.time,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        bearingDegrees = resolvedBearing
                    )
                )
            }
        }

        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (se: SecurityException) {
            close(se)
        }

        awaitClose {
            client.removeLocationUpdates(callback)
        }
    }
}

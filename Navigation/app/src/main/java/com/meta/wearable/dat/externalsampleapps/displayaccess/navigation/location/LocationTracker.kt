package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.TrackingQuality
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.UserPose

data class LocationTrackerConfig(
    val intervalMs: Long = 1_500L,
    val minUpdateDistanceM: Float = 3f,
    val maxGoodAccuracyM: Float = 30f,
)

data class PoseSample(
    val pose: UserPose,
    val quality: TrackingQuality,
    val movementBearingDeg: Float?,
)

class AndroidLocationTracker(
    private val context: Context,
    private val config: LocationTrackerConfig = LocationTrackerConfig(),
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context),
) {
  private var callback: LocationCallback? = null

  @SuppressLint("MissingPermission")
  fun getCurrentPose(
      onPose: (PoseSample) -> Unit,
      onError: (String) -> Unit,
  ) {
    if (!hasLocationPermission()) {
      onError("Location permission is not granted")
      return
    }

    val request =
        CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
            .build()

    fusedClient
        .getCurrentLocation(request, null)
        .addOnSuccessListener { location ->
          if (location == null) {
            onError("Current location is unavailable")
          } else {
            onPose(location.toPoseSample(config.maxGoodAccuracyM))
          }
        }
        .addOnFailureListener { error -> onError(error.message ?: "Current location failed") }
  }

  @SuppressLint("MissingPermission")
  fun startLocationUpdates(
      onPose: (PoseSample) -> Unit,
      onError: (String) -> Unit,
  ) {
    if (!hasLocationPermission()) {
      onError("Location permission is not granted")
      return
    }
    if (callback != null) return

    val request =
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, config.intervalMs)
            .setMinUpdateIntervalMillis(config.intervalMs)
            .setMinUpdateDistanceMeters(config.minUpdateDistanceM)
            .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
            .build()

    val nextCallback =
        object : LocationCallback() {
          override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { onPose(it.toPoseSample(config.maxGoodAccuracyM)) }
          }
        }
    callback = nextCallback
    fusedClient
        .requestLocationUpdates(request, nextCallback, Looper.getMainLooper())
        .addOnFailureListener { error -> onError(error.message ?: "Location updates failed") }
  }

  fun stop() {
    callback?.let(fusedClient::removeLocationUpdates)
    callback = null
  }

  private fun hasLocationPermission(): Boolean =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
          PackageManager.PERMISSION_GRANTED ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
              PackageManager.PERMISSION_GRANTED
}

private fun Location.toPoseSample(maxGoodAccuracyM: Float): PoseSample {
  val accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE
  val quality =
      when {
        accuracyM == Float.MAX_VALUE -> TrackingQuality.LOW
        accuracyM <= maxGoodAccuracyM -> TrackingQuality.GOOD
        else -> TrackingQuality.LOW
      }
  val bearing = if (hasBearing()) ((bearing % 360f) + 360f) % 360f else null
  return PoseSample(
      pose =
          UserPose(
              latitude = latitude,
              longitude = longitude,
              locationAccuracyM = accuracyM,
              trueHeadingDeg = null,
              headingAccuracyDeg = null,
          ),
      quality = quality,
      movementBearingDeg = bearing,
  )
}

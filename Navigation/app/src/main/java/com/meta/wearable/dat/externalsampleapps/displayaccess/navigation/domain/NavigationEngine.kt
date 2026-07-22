package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class NavigationEngineConfig(
    val arrivalRadiusM: Float = 20f,
    val arrivalDwellMs: Long = 3_000L,
    val smoothingAlpha: Float = 0.35f,
    val sectorHysteresisDeg: Float = 8f,
)

class NavigationEngine(
    private val config: NavigationEngineConfig = NavigationEngineConfig(),
) {
  private var smoothedHeadingDeg: Float? = null
  private var previousSector: ArrowSector = ArrowSector.UNKNOWN
  private var arrivalStartedAtMs: Long? = null

  fun update(
      pose: UserPose,
      destination: Destination,
      observedAtEpochMs: Long,
  ): NavigationSnapshot {
    val distanceM =
        distanceMeters(
            pose.latitude,
            pose.longitude,
            destination.latitude,
            destination.longitude,
        )
    val targetBearingDeg =
        bearingDegrees(
            pose.latitude,
            pose.longitude,
            destination.latitude,
            destination.longitude,
        )
    val heading = pose.trueHeadingDeg?.let(::smoothHeading)
    val relativeBearingDeg = heading?.let { normalizeToMinus180To180(targetBearingDeg - it) }
    val sector = relativeBearingDeg?.let(::sectorForRelativeBearing) ?: ArrowSector.UNKNOWN
    val arrived = updateArrival(distanceM, observedAtEpochMs)

    return NavigationSnapshot(
        destination = destination,
        distanceM = distanceM.toFloat(),
        targetBearingDeg = targetBearingDeg,
        relativeBearingDeg = relativeBearingDeg,
        arrowSector = sector,
        arrived = arrived,
        observedAtEpochMs = observedAtEpochMs,
    )
  }

  fun reset() {
    smoothedHeadingDeg = null
    previousSector = ArrowSector.UNKNOWN
    arrivalStartedAtMs = null
  }

  fun normalizeToMinus180To180(degrees: Float): Float {
    var normalized = ((degrees + 180f) % 360f + 360f) % 360f - 180f
    if (normalized == -180f) normalized = 180f
    return normalized
  }

  fun bearingDegrees(
      fromLatitude: Double,
      fromLongitude: Double,
      toLatitude: Double,
      toLongitude: Double,
  ): Float {
    val fromLatRad = Math.toRadians(fromLatitude)
    val toLatRad = Math.toRadians(toLatitude)
    val deltaLon = Math.toRadians(toLongitude - fromLongitude)
    val y = sin(deltaLon) * cos(toLatRad)
    val x =
        cos(fromLatRad) * sin(toLatRad) -
            sin(fromLatRad) * cos(toLatRad) * cos(deltaLon)
    return ((Math.toDegrees(atan2(y, x)).toFloat() + 360f) % 360f)
  }

  fun distanceMeters(
      fromLatitude: Double,
      fromLongitude: Double,
      toLatitude: Double,
      toLongitude: Double,
  ): Double {
    val earthRadiusM = 6_371_000.0
    val fromLatRad = Math.toRadians(fromLatitude)
    val toLatRad = Math.toRadians(toLatitude)
    val deltaLat = Math.toRadians(toLatitude - fromLatitude)
    val deltaLon = Math.toRadians(toLongitude - fromLongitude)
    val haversine =
        sin(deltaLat / 2).pow(2) +
            cos(fromLatRad) * cos(toLatRad) * sin(deltaLon / 2).pow(2)
    return earthRadiusM * 2 * atan2(sqrt(haversine), sqrt(1 - haversine))
  }

  fun smoothHeading(nextHeadingDeg: Float): Float {
    val current = smoothedHeadingDeg
    if (current == null) {
      smoothedHeadingDeg = nextHeadingDeg
      return nextHeadingDeg
    }

    val delta = normalizeToMinus180To180(nextHeadingDeg - current)
    val smoothed = ((current + delta * config.smoothingAlpha) + 360f) % 360f
    smoothedHeadingDeg = smoothed
    return smoothed
  }

  fun sectorForRelativeBearing(relativeBearingDeg: Float): ArrowSector {
    val normalized = normalizeToMinus180To180(relativeBearingDeg)
    if (previousSector != ArrowSector.UNKNOWN &&
        isInsideSector(normalized, previousSector, 22.5f + config.sectorHysteresisDeg)) {
      return previousSector
    }

    val sector =
        when {
          isInsideSector(normalized, ArrowSector.FORWARD, 22.5f) -> ArrowSector.FORWARD
          normalized in 22.5f..67.5f -> ArrowSector.FORWARD_RIGHT
          normalized in 67.5f..112.5f -> ArrowSector.RIGHT
          normalized in 112.5f..157.5f -> ArrowSector.BACK_RIGHT
          normalized >= 157.5f || normalized <= -157.5f -> ArrowSector.BACKWARD
          normalized in -157.5f..-112.5f -> ArrowSector.BACK_LEFT
          normalized in -112.5f..-67.5f -> ArrowSector.LEFT
          else -> ArrowSector.FORWARD_LEFT
        }
    previousSector = sector
    return sector
  }

  private fun isInsideSector(
      relativeBearingDeg: Float,
      sector: ArrowSector,
      halfWidthDeg: Float,
  ): Boolean {
    val center =
        when (sector) {
          ArrowSector.UNKNOWN -> return false
          ArrowSector.FORWARD -> 0f
          ArrowSector.FORWARD_RIGHT -> 45f
          ArrowSector.RIGHT -> 90f
          ArrowSector.BACK_RIGHT -> 135f
          ArrowSector.BACKWARD -> 180f
          ArrowSector.BACK_LEFT -> -135f
          ArrowSector.LEFT -> -90f
          ArrowSector.FORWARD_LEFT -> -45f
        }
    return abs(normalizeToMinus180To180(relativeBearingDeg - center)) <= halfWidthDeg
  }

  private fun updateArrival(distanceM: Double, observedAtEpochMs: Long): Boolean {
    if (distanceM > config.arrivalRadiusM) {
      arrivalStartedAtMs = null
      return false
    }

    val startedAt = arrivalStartedAtMs ?: observedAtEpochMs.also { arrivalStartedAtMs = it }
    return observedAtEpochMs - startedAt >= config.arrivalDwellMs
  }
}

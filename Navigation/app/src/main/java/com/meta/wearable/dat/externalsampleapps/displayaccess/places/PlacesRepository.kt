package com.meta.wearable.dat.externalsampleapps.displayaccess.places

import android.util.Log
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.Destination
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.UserPose
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.coroutineContext

internal class PlacesRepository(
    private val transport: PlacesTextSearchTransport = HttpPlacesTextSearchTransport(),
) {
  private companion object {
    private const val TAG = "PlacesRepository"
  }

  suspend fun searchDestination(
      intent: PlaceIntent,
      currentPose: UserPose?,
  ): PlacesSearchResult {
    if (currentPose == null) return PlacesSearchResult.LocationUnavailable
    if (intent.needsClarification || intent.searchText.isBlank()) {
      return PlacesSearchResult.NoResults
    }

    val request = buildRequest(intent, currentPose)
    val maxAttempts = 3
    var lastError: Throwable? = null

    for (index in 0 until maxAttempts) {
      coroutineContext.ensureActive()
      try {
        runCatching { Log.d(TAG, "Requesting Places Text Search") }
        val response = withTimeout(10_000L) { transport.searchText(request) }
        val destinations =
            response.places
                .mapNotNull(::toValidDestination)
                .sortedBy { distanceMeters(currentPose.latitude, currentPose.longitude, it.latitude, it.longitude) }

        if (destinations.isEmpty()) return PlacesSearchResult.NoResults
        if (destinations.size == 1) return PlacesSearchResult.Confirmed(destinations.first())
        return PlacesSearchResult.Candidates(destinations.take(3))
      } catch (error: Throwable) {
        if (error is CancellationException) throw error
        runCatching {
          Log.w(TAG, "Places search failed: ${error.javaClass.simpleName}: ${error.message}")
        }
        lastError = error
        if (!shouldRetry(error) || index == maxAttempts - 1) break
        delay(min(1_500L, 300L * (index + 1)))
      }
    }

    return PlacesSearchResult.ApiError(lastError?.message ?: "Unknown Places failure")
  }

  internal fun buildRequest(intent: PlaceIntent, pose: UserPose): PlacesTextSearchRequest =
      PlacesTextSearchRequest(
          textQuery = buildTextQuery(intent),
          languageCode = "ko",
          pageSize = 5,
          locationBias =
              PlacesLocationBias(
                  circle =
                      PlacesCircle(
                          center = PlacesLatLng(latitude = pose.latitude, longitude = pose.longitude),
                          radius = 3_000.0,
                      ),
              ),
      )

  private fun buildTextQuery(intent: PlaceIntent): String =
      buildList {
            add(intent.searchText)
            intent.placeType?.takeIf { it.isNotBlank() }?.let(::add)
            intent.localityHint?.takeIf { it.isNotBlank() }?.let(::add)
          }
          .joinToString(" ")
          .trim()

  private fun toValidDestination(place: PlaceDto): Destination? =
      try {
        PlacesDestinationMapper.toDomain(place)
      } catch (_: RuntimeException) {
        null
      } catch (_: IllegalArgumentException) {
        null
      }

  private fun shouldRetry(error: Throwable): Boolean =
      error is PlacesHttpException && (error.code == 429 || error.code in 500..599)

  private fun distanceMeters(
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
}

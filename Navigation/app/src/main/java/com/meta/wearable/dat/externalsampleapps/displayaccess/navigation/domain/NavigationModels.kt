/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain

enum class VoiceState {
  IDLE,
  LISTENING,
  PROCESSING,
  SPEAKING,
  RETRY_WAIT,
  ERROR,
}

data class VoiceQuery(
    val partialText: String = "",
    val finalText: String? = null,
    val confidence: Float? = null,
)

data class PlaceIntent(
    val searchText: String,
    val placeType: String? = null,
    val localityHint: String? = null,
    val qualifiers: Set<String> = emptySet(),
    val needsClarification: Boolean = false,
)

data class Destination(
    val placeId: String,
    val name: String,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
) {
  init {
    require(latitude in -90.0..90.0) { "latitude must be between -90 and 90 degrees" }
    require(longitude in -180.0..180.0) { "longitude must be between -180 and 180 degrees" }
  }
}

data class UserPose(
    val latitude: Double,
    val longitude: Double,
    /** Horizontal location accuracy in meters. */
    val locationAccuracyM: Float,
    /** True-north heading in degrees clockwise from north, or null when unavailable. */
    val trueHeadingDeg: Float?,
    /** Heading accuracy in degrees, or null when unavailable. */
    val headingAccuracyDeg: Float?,
) {
  init {
    require(latitude in -90.0..90.0) { "latitude must be between -90 and 90 degrees" }
    require(longitude in -180.0..180.0) { "longitude must be between -180 and 180 degrees" }
    require(locationAccuracyM >= 0f) { "locationAccuracyM must not be negative" }
    trueHeadingDeg?.let { require(it in 0f..360f) { "trueHeadingDeg must be in [0, 360]" } }
    headingAccuracyDeg?.let { require(it >= 0f) { "headingAccuracyDeg must not be negative" } }
  }
}

enum class ArrowSector {
  UNKNOWN,
  FORWARD,
  FORWARD_RIGHT,
  RIGHT,
  BACK_RIGHT,
  BACKWARD,
  BACK_LEFT,
  LEFT,
  FORWARD_LEFT,
}

data class NavigationSnapshot(
    val destination: Destination,
    /** Straight-line distance from the current pose to the destination in meters. */
    val distanceM: Float,
    /** Bearing from current position to destination, degrees clockwise from true north. */
    val targetBearingDeg: Float,
    /** Target bearing relative to the user's heading, normalized to [-180, 180] degrees. */
    val relativeBearingDeg: Float?,
    val arrowSector: ArrowSector,
    val arrived: Boolean,
    val observedAtEpochMs: Long,
) {
  init {
    require(distanceM >= 0f) { "distanceM must not be negative" }
    require(targetBearingDeg in 0f..360f) { "targetBearingDeg must be in [0, 360]" }
    relativeBearingDeg?.let {
      require(it in -180f..180f) { "relativeBearingDeg must be in [-180, 180]" }
    }
  }
}

sealed interface MapState {
  data object Idle : MapState

  data class Loading(val lastGoodUri: String? = null) : MapState

  data class Ready(
      val uri: String,
      val anchorLatitude: Double,
      val anchorLongitude: Double,
      val generatedAtEpochMs: Long,
  ) : MapState

  data class Stale(val uri: String, val reason: String) : MapState

  data class Failed(val lastGoodUri: String? = null, val reason: String) : MapState
}

sealed interface DestinationSearchState {
  data object Idle : DestinationSearchState

  data object Searching : DestinationSearchState

  data object LocationUnavailable : DestinationSearchState

  data object NoResults : DestinationSearchState

  data class Candidates(val destinations: List<Destination>) : DestinationSearchState

  data class Confirmed(val destination: Destination) : DestinationSearchState

  data class Failed(val reason: String) : DestinationSearchState
}

enum class DatConnectionState {
  NOT_INITIALIZED,
  INITIALIZED,
  NOT_REGISTERED,
  REGISTERED,
  SESSION_STARTING,
  SESSION_STARTED,
  DISPLAY_STARTING,
  DISPLAY_STARTED,
  STOPPED,
  ERROR,
}

enum class TrackingQuality {
  UNAVAILABLE,
  LOW,
  GOOD,
}

data class NavigationUiState(
    val voiceState: VoiceState = VoiceState.IDLE,
    val voiceQuery: VoiceQuery = VoiceQuery(),
    val placeIntent: PlaceIntent? = null,
    val destination: Destination? = null,
    val destinationCandidates: List<Destination> = emptyList(),
    val destinationSearchState: DestinationSearchState = DestinationSearchState.Idle,
    val userPose: UserPose? = null,
    val locationQuality: TrackingQuality = TrackingQuality.UNAVAILABLE,
    val headingQuality: TrackingQuality = TrackingQuality.UNAVAILABLE,
    val navigation: NavigationSnapshot? = null,
    val mapState: MapState = MapState.Idle,
    val datState: DatConnectionState = DatConnectionState.NOT_INITIALIZED,
    val errorMessage: String? = null,
)

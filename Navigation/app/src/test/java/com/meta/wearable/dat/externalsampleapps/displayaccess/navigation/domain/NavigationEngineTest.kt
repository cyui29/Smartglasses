package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationEngineTest {
  @Test
  fun normalizesAcrossZeroDegreeBoundaryContinuously() {
    val engine = NavigationEngine()

    assertEquals(2f, engine.normalizeToMinus180To180(1f - 359f))
    assertEquals(-2f, engine.normalizeToMinus180To180(359f - 1f))
  }

  @Test
  fun calculatesDistanceTargetBearingAndRelativeBearing() {
    val engine = NavigationEngine()
    val destination =
        Destination(
            placeId = "east",
            name = "East",
            address = null,
            latitude = 0.0,
            longitude = 0.001,
        )
    val pose =
        UserPose(
            latitude = 0.0,
            longitude = 0.0,
            locationAccuracyM = 5f,
            trueHeadingDeg = 0f,
            headingAccuracyDeg = 5f,
        )

    val snapshot = engine.update(pose, destination, observedAtEpochMs = 0L)

    assertTrue(snapshot.distanceM in 110f..112f)
    assertTrue(snapshot.targetBearingDeg in 89f..91f)
    assertTrue(snapshot.relativeBearingDeg!! in 89f..91f)
    assertEquals(ArrowSector.RIGHT, snapshot.arrowSector)
  }

  @Test
  fun smoothingUsesShortestCircularPathAcrossNorth() {
    val engine = NavigationEngine(NavigationEngineConfig(smoothingAlpha = 0.5f))

    assertEquals(350f, engine.smoothHeading(350f))
    val smoothed = engine.smoothHeading(10f)

    assertTrue(smoothed < 1f || smoothed > 359f)
  }

  @Test
  fun sectorHysteresisPreventsBoundaryFlapping() {
    val engine = NavigationEngine(NavigationEngineConfig(sectorHysteresisDeg = 10f))

    assertEquals(ArrowSector.FORWARD, engine.sectorForRelativeBearing(20f))
    assertEquals(ArrowSector.FORWARD, engine.sectorForRelativeBearing(28f))
    assertEquals(ArrowSector.FORWARD_RIGHT, engine.sectorForRelativeBearing(40f))
  }

  @Test
  fun missingHeadingStillMaintainsDistanceGuidance() {
    val engine = NavigationEngine()
    val destination = Destination("north", "North", null, 0.001, 0.0)
    val pose =
        UserPose(
            latitude = 0.0,
            longitude = 0.0,
            locationAccuracyM = 35f,
            trueHeadingDeg = null,
            headingAccuracyDeg = null,
        )

    val snapshot = engine.update(pose, destination, observedAtEpochMs = 0L)

    assertTrue(snapshot.distanceM > 0f)
    assertEquals(null, snapshot.relativeBearingDeg)
    assertEquals(ArrowSector.UNKNOWN, snapshot.arrowSector)
  }

  @Test
  fun arrivalRequiresRadiusAndDwellTime() {
    val engine =
        NavigationEngine(
            NavigationEngineConfig(arrivalRadiusM = 20f, arrivalDwellMs = 3_000L),
        )
    val destination = Destination("near", "Near", null, 0.0, 0.0)
    val pose =
        UserPose(
            latitude = 0.0,
            longitude = 0.00005,
            locationAccuracyM = 5f,
            trueHeadingDeg = 0f,
            headingAccuracyDeg = 5f,
        )

    assertFalse(engine.update(pose, destination, observedAtEpochMs = 1_000L).arrived)
    assertFalse(engine.update(pose, destination, observedAtEpochMs = 3_000L).arrived)
    assertTrue(engine.update(pose, destination, observedAtEpochMs = 4_001L).arrived)
  }
}

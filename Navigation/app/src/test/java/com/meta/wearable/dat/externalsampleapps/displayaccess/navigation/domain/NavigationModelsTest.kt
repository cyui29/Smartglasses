/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NavigationModelsTest {
  @Test
  fun voiceStateMachineAllowsDocumentedLoopAndRejectsInvalidSkip() {
    val machine = VoiceStateMachine()

    assertTrue(machine.transition(VoiceState.LISTENING))
    assertTrue(machine.transition(VoiceState.PROCESSING))
    assertTrue(machine.transition(VoiceState.SPEAKING))
    assertTrue(machine.transition(VoiceState.LISTENING))
    assertFalse(machine.transition(VoiceState.SPEAKING))
    assertEquals(VoiceState.LISTENING, machine.state)
  }

  @Test
  fun mapFailureDoesNotRemoveValidNavigationSnapshot() {
    val destination = Destination("place-1", "Starbucks", null, 37.5, 127.0)
    val snapshot =
        NavigationSnapshot(
            destination = destination,
            distanceM = 320f,
            targetBearingDeg = 90f,
            relativeBearingDeg = 15f,
            arrowSector = ArrowSector.FORWARD_RIGHT,
            arrived = false,
            observedAtEpochMs = 1L,
        )
    val state = NavigationUiState(navigation = snapshot, mapState = MapState.Failed(reason = "timeout"))

    assertNotNull(state.navigation)
    assertEquals(320f, state.navigation?.distanceM)
    assertTrue(state.mapState is MapState.Failed)
  }
}

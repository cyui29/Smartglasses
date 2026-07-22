/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain

class VoiceStateMachine(initialState: VoiceState = VoiceState.IDLE) {
  var state: VoiceState = initialState
    private set

  fun transition(next: VoiceState): Boolean {
    if (next !in allowedTransitions[state].orEmpty()) return false
    state = next
    return true
  }

  companion object {
    private val allowedTransitions: Map<VoiceState, Set<VoiceState>> =
        VoiceState.entries.associateWith { current ->
          buildSet {
            add(VoiceState.IDLE)
            add(VoiceState.ERROR)
            when (current) {
              VoiceState.IDLE -> add(VoiceState.LISTENING)
              VoiceState.LISTENING -> {
                add(VoiceState.PROCESSING)
                add(VoiceState.RETRY_WAIT)
              }
              VoiceState.PROCESSING -> {
                add(VoiceState.LISTENING)
                add(VoiceState.SPEAKING)
              }
              VoiceState.SPEAKING -> add(VoiceState.LISTENING)
              VoiceState.RETRY_WAIT -> add(VoiceState.LISTENING)
              VoiceState.ERROR -> add(VoiceState.LISTENING)
            }
          }
        }
  }
}

/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.stream

internal data class VoiceListeningSnapshot(
    val isStreaming: Boolean,
    val hasAudioPermission: Boolean,
    val isTtsSpeaking: Boolean,
    val isScreenActive: Boolean = true,
)

internal fun shouldVoiceRecognitionBeActive(state: VoiceListeningSnapshot): Boolean =
    state.isStreaming && state.hasAudioPermission && state.isScreenActive && !state.isTtsSpeaking

internal interface VoiceRecognitionSession {
  fun startListening()
  fun stopListening()
}

internal class VoiceRecognitionStateController(
    private val session: VoiceRecognitionSession,
) {
  private var current =
      VoiceListeningSnapshot(
          isStreaming = false,
          hasAudioPermission = false,
          isTtsSpeaking = false,
          isScreenActive = true,
      )
  private var active = false

  fun update(next: VoiceListeningSnapshot) {
    val shouldBeActive = shouldVoiceRecognitionBeActive(next)
    when {
      shouldBeActive && !active -> session.startListening()
      !shouldBeActive && active -> session.stopListening()
    }
    current = next
    active = shouldBeActive
  }

  fun onScreenDisposed() {
    update(current.copy(isScreenActive = false))
  }
}

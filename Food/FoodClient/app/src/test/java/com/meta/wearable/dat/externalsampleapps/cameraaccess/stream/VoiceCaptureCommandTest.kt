/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.stream

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureCommandTest {
  @Test
  fun `recognizes the capture command`() {
    assertTrue(isCaptureVoiceCommand("사진 찍어줘"))
    assertTrue(isCaptureVoiceCommand("사진찍어줘"))
    assertTrue(isCaptureVoiceCommand("사진 찍어 줘"))
  }

  @Test
  fun `normalizes surrounding repeated whitespace and punctuation`() {
    assertTrue(isCaptureVoiceCommand("  사진    찍어줘?!  "))
    assertTrue(isCaptureVoiceCommand("사진, 찍어줘."))
  }

  @Test
  fun `rejects non capture speech`() {
    assertFalse(isCaptureVoiceCommand("사진 보여줘"))
    assertFalse(isCaptureVoiceCommand("사진 찍어줘 그리고 공유해줘"))
  }

  @Test
  fun `partial result updates do not trigger capture`() {
    val gate = VoiceCaptureCommandGate()

    assertFalse(gate.shouldCapture("사진 찍어줘", false, false, 1_000L))
    assertTrue(gate.shouldCapture("사진 찍어줘", true, false, 1_100L))
  }

  @Test
  fun `duplicate final result is blocked during cooldown`() {
    val gate = VoiceCaptureCommandGate(cooldownMs = 2_000L)

    assertTrue(gate.shouldCapture("사진 찍어줘", true, false, 1_000L))
    assertFalse(gate.shouldCapture("사진 찍어줘", true, false, 2_999L))
    assertTrue(gate.shouldCapture("사진 찍어줘", true, false, 3_000L))
  }

  @Test
  fun `capture is blocked while capture or analysis is busy`() {
    val gate = VoiceCaptureCommandGate()

    assertFalse(gate.shouldCapture("사진 찍어줘", true, true, 1_000L))
    assertTrue(gate.shouldCapture("사진 찍어줘", true, false, 1_100L))
  }

  @Test
  fun `voice recognition pauses while tts is speaking`() {
    assertTrue(
        shouldVoiceRecognitionBeActive(
            VoiceListeningSnapshot(
                isStreaming = true,
                hasAudioPermission = true,
                isTtsSpeaking = false,
            )
        )
    )
    assertFalse(
        shouldVoiceRecognitionBeActive(
            VoiceListeningSnapshot(
                isStreaming = true,
                hasAudioPermission = true,
                isTtsSpeaking = true,
            )
        )
    )
  }

  @Test
  fun `voice recognition stops when stream or screen is inactive`() {
    assertFalse(
        shouldVoiceRecognitionBeActive(
            VoiceListeningSnapshot(
                isStreaming = false,
                hasAudioPermission = true,
                isTtsSpeaking = false,
            )
        )
    )
    assertFalse(
        shouldVoiceRecognitionBeActive(
            VoiceListeningSnapshot(
                isStreaming = true,
                hasAudioPermission = true,
                isTtsSpeaking = false,
                isScreenActive = false,
            )
        )
    )
  }


  @Test
  fun `state controller starts listening when streaming with microphone permission`() {
    val fakeSession = FakeVoiceRecognitionSession()
    val controller = VoiceRecognitionStateController(fakeSession)

    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = false,
        )
    )

    assertTrue(fakeSession.isListening)
    assertTrue(fakeSession.startCount == 1)
  }

  @Test
  fun `state controller pauses listening while tts speaks and resumes after completion`() {
    val fakeSession = FakeVoiceRecognitionSession()
    val controller = VoiceRecognitionStateController(fakeSession)

    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = false,
        )
    )
    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = true,
        )
    )
    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = false,
        )
    )

    assertTrue(fakeSession.isListening)
    assertTrue(fakeSession.startCount == 2)
    assertTrue(fakeSession.stopCount == 1)
  }

  @Test
  fun `state controller keeps stream usable when microphone permission is denied`() {
    val fakeSession = FakeVoiceRecognitionSession()
    val controller = VoiceRecognitionStateController(fakeSession)

    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = false,
            isTtsSpeaking = false,
        )
    )

    assertFalse(fakeSession.isListening)
    assertTrue(fakeSession.startCount == 0)
    assertTrue(fakeSession.stopCount == 0)
  }

  @Test
  fun `late tts completion after screen disposal does not restart listening`() {
    val fakeSession = FakeVoiceRecognitionSession()
    val controller = VoiceRecognitionStateController(fakeSession)

    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = false,
        )
    )
    controller.onScreenDisposed()
    controller.update(
        VoiceListeningSnapshot(
            isStreaming = true,
            hasAudioPermission = true,
            isTtsSpeaking = false,
            isScreenActive = false,
        )
    )

    assertFalse(fakeSession.isListening)
    assertTrue(fakeSession.startCount == 1)
    assertTrue(fakeSession.stopCount == 1)
  }

  private class FakeVoiceRecognitionSession : VoiceRecognitionSession {
    var isListening = false
      private set
    var startCount = 0
      private set
    var stopCount = 0
      private set

    override fun startListening() {
      if (isListening) return
      isListening = true
      startCount += 1
    }

    override fun stopListening() {
      if (!isListening) return
      isListening = false
      stopCount += 1
    }
  }

}

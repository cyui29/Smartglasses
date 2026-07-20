/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.stream

import java.util.Locale

private const val CAPTURE_COMMAND_KEY = "사진찍어줘"
private val PUNCTUATION = Regex("[\\p{P}\\p{S}]+")
private val WHITESPACE = Regex("\\s+")

internal fun normalizeVoiceCommand(speech: String): String =
    speech
        .lowercase(Locale.ROOT)
        .replace(PUNCTUATION, " ")
        .trim()
        .replace(WHITESPACE, " ")

internal fun isCaptureVoiceCommand(speech: String): Boolean =
    normalizeVoiceCommand(speech).replace(" ", "") == CAPTURE_COMMAND_KEY

internal class VoiceCaptureCommandGate(private val cooldownMs: Long = 2_000L) {
  private var lastAcceptedAtMs: Long? = null

  fun shouldCapture(
      speech: String,
      isFinal: Boolean,
      isCaptureBlocked: Boolean,
      nowMs: Long,
  ): Boolean {
    if (!isFinal || isCaptureBlocked || !isCaptureVoiceCommand(speech)) return false

    val previousAcceptedAtMs = lastAcceptedAtMs
    if (previousAcceptedAtMs != null && nowMs - previousAcceptedAtMs < cooldownMs) return false

    lastAcceptedAtMs = nowMs
    return true
  }

  fun reset() {
    lastAcceptedAtMs = null
  }
}

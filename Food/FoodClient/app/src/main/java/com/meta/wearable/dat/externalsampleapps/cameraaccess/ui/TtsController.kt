/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.ui

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class TtsController(
    context: Context,
    private val callbacks: Callbacks,
) {
  interface Callbacks {
    fun onReady()
    fun onStart()
    fun onDone()
    fun onError()
  }

  private var ready = false
  private var pendingText: String? = null
  private var released = false
  private var activeUtteranceId: String? = null
  private var nextUtteranceId = 0
  private lateinit var textToSpeech: TextToSpeech

  init {
    textToSpeech =
        TextToSpeech(context.applicationContext) { status ->
          if (released) return@TextToSpeech
          ready = status == TextToSpeech.SUCCESS
          if (ready) {
            textToSpeech.language = Locale.KOREAN
            callbacks.onReady()
            pendingText?.let { text ->
              pendingText = null
              speak(text)
            }
          } else {
            callbacks.onError()
          }
        }
    textToSpeech.setOnUtteranceProgressListener(
        object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {
            if (isCurrentUtterance(utteranceId)) callbacks.onStart()
          }

          override fun onDone(utteranceId: String?) {
            if (isCurrentUtterance(utteranceId)) {
              activeUtteranceId = null
              callbacks.onDone()
            }
          }

          @Suppress("OVERRIDE_DEPRECATION")
          @Deprecated("Deprecated in Android")
          override fun onError(utteranceId: String?) {
            handleUtteranceError(utteranceId)
          }

          override fun onError(utteranceId: String?, errorCode: Int) {
            handleUtteranceError(utteranceId)
          }
        }
    )
  }

  fun speak(text: String) {
    if (released) return
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    if (!ready) {
      pendingText = trimmed
      return
    }
    val utteranceId = "food-analysis-tts-${nextUtteranceId++}"
    activeUtteranceId = utteranceId
    val result = textToSpeech.speak(trimmed, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
    if (result == TextToSpeech.ERROR) {
      activeUtteranceId = null
      callbacks.onError()
    }
  }

  fun stop() {
    pendingText = null
    activeUtteranceId = null
    textToSpeech.stop()
  }

  fun release() {
    if (released) return
    released = true
    stop()
    textToSpeech.shutdown()
  }

  private fun isCurrentUtterance(utteranceId: String?): Boolean =
      !released && utteranceId != null && utteranceId == activeUtteranceId

  private fun handleUtteranceError(utteranceId: String?) {
    if (isCurrentUtterance(utteranceId)) {
      activeUtteranceId = null
      callbacks.onError()
    }
  }
}

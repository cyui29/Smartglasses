/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class SpeechRecognitionController(
    context: Context,
    private val callbacks: Callbacks,
) {
  interface Callbacks {
    fun onListeningStarted()
    fun onListeningStopped()
    fun onPartialResult(text: String)
    fun onFinalResult(text: String)
    fun onRecoverableError(error: Int)
    fun onFatalError(error: Int)
  }

  private val recognizer: SpeechRecognizer? =
      if (SpeechRecognizer.isRecognitionAvailable(context)) {
        SpeechRecognizer.createSpeechRecognizer(context)
      } else {
        null
      }

  private val recognitionIntent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.KOREAN.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      }

  private var listening = false
  private var active = false

  init {
    recognizer?.setRecognitionListener(
        object : RecognitionListener {
          override fun onReadyForSpeech(params: Bundle?) {
            listening = true
            callbacks.onListeningStarted()
          }

          override fun onBeginningOfSpeech() {
            listening = true
            callbacks.onListeningStarted()
          }

          override fun onRmsChanged(rmsdB: Float) = Unit
          override fun onBufferReceived(buffer: ByteArray?) = Unit

          override fun onEndOfSpeech() {
            listening = false
            callbacks.onListeningStopped()
          }

          override fun onError(error: Int) {
            listening = false
            callbacks.onListeningStopped()
            if (error.isRecoverableSpeechError()) {
              callbacks.onRecoverableError(error)
              if (active) start()
            } else {
              callbacks.onFatalError(error)
            }
          }

          override fun onResults(results: Bundle?) {
            listening = false
            callbacks.onFinalResult(results.firstRecognitionResult())
            if (active) start()
          }

          override fun onPartialResults(partialResults: Bundle?) {
            callbacks.onPartialResult(partialResults.firstRecognitionResult())
          }

          override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    )
  }

  fun isAvailable(): Boolean = recognizer != null

  fun start() {
    active = true
    if (listening) return
    val activeRecognizer = recognizer ?: return
    listening = true
    callbacks.onListeningStarted()
    activeRecognizer.startListening(recognitionIntent)
  }

  fun cancel() {
    active = false
    listening = false
    recognizer?.cancel()
    callbacks.onListeningStopped()
  }

  fun release() {
    active = false
    cancel()
    recognizer?.destroy()
  }
}

private fun Bundle?.firstRecognitionResult(): String =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

private fun Int.isRecoverableSpeechError(): Boolean =
    this == SpeechRecognizer.ERROR_NO_MATCH ||
        this == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
        this == SpeechRecognizer.ERROR_RECOGNIZER_BUSY

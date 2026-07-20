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
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

class SpeechRecognitionController(
    context: Context,
    private val callbacks: Callbacks,
    private val restartDelayMs: Long = 350L,
) {
  companion object {
    private const val TAG = "CameraAccess:SpeechRecognition"
  }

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
  private var released = false
  private val mainHandler = Handler(Looper.getMainLooper())

  init {
    recognizer?.setRecognitionListener(
        object : RecognitionListener {
          override fun onReadyForSpeech(params: Bundle?) {
            if (!active || released) return
            Log.i(TAG, "STT stage=READY_FOR_SPEECH active=$active listening=$listening")
            listening = true
            callbacks.onListeningStarted()
          }

          override fun onBeginningOfSpeech() {
            if (!active || released) return
            Log.i(TAG, "STT stage=BEGINNING_OF_SPEECH")
            listening = true
            callbacks.onListeningStarted()
          }

          override fun onRmsChanged(rmsdB: Float) = Unit
          override fun onBufferReceived(buffer: ByteArray?) = Unit

          override fun onEndOfSpeech() {
            if (released) return
            Log.i(TAG, "STT stage=END_OF_SPEECH active=$active")
            listening = false
            callbacks.onListeningStopped()
          }

          override fun onError(error: Int) {
            if (released) return
            listening = false
            val shouldRestart = active && error.isRecoverableSpeechError()
            Log.w(
                TAG,
                "STT stage=ERROR code=$error name=${error.speechErrorName()} recoverable=$shouldRestart active=$active",
            )
            if (active) callbacks.onListeningStopped()
            if (shouldRestart) {
              callbacks.onRecoverableError(error)
              scheduleRestart()
            } else if (active) {
              callbacks.onFatalError(error)
            }
          }

          override fun onResults(results: Bundle?) {
            if (!active || released) return
            listening = false
            val text = results.firstRecognitionResult()
            Log.i(TAG, "STT stage=FINAL_RESULT blank=${text.isBlank()} length=${text.length}")
            callbacks.onFinalResult(text)
            scheduleRestart()
          }

          override fun onPartialResults(partialResults: Bundle?) {
            if (!active || released) return
            val text = partialResults.firstRecognitionResult()
            Log.d(TAG, "STT stage=PARTIAL_RESULT blank=${text.isBlank()} length=${text.length}")
            callbacks.onPartialResult(text)
          }

          override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    )
  }

  fun isAvailable(): Boolean = recognizer != null

  fun start() {
    if (released) return
    active = true
    if (listening) return
    val activeRecognizer =
        recognizer
            ?: run {
              Log.e(TAG, "STT stage=START_SKIPPED reason=recognizer_unavailable")
              return
            }
    mainHandler.removeCallbacksAndMessages(null)
    listening = true
    Log.i(TAG, "STT stage=START_LISTENING")
    callbacks.onListeningStarted()
    try {
      activeRecognizer.startListening(recognitionIntent)
      Log.d(TAG, "STT stage=START_LISTENING_DISPATCHED")
    } catch (e: RuntimeException) {
      listening = false
      Log.e(TAG, "STT stage=START_FAILED error=${SpeechRecognizer.ERROR_RECOGNIZER_BUSY}", e)
      callbacks.onListeningStopped()
      callbacks.onFatalError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
    }
  }

  fun cancel() {
    active = false
    mainHandler.removeCallbacksAndMessages(null)
    val wasListening = listening
    listening = false
    recognizer?.cancel()
    Log.i(TAG, "STT stage=CANCEL wasListening=$wasListening")
    if (wasListening) callbacks.onListeningStopped()
  }

  fun release() {
    if (released) return
    released = true
    active = false
    cancel()
    recognizer?.destroy()
    Log.i(TAG, "STT stage=RELEASE")
  }

  private fun scheduleRestart() {
    if (!active || released) return
    mainHandler.removeCallbacksAndMessages(null)
    Log.d(TAG, "STT stage=RESTART_SCHEDULED delayMs=$restartDelayMs")
    mainHandler.postDelayed(
        {
          if (active && !released && !listening) {
            Log.d(TAG, "STT stage=RESTART_EXECUTING")
            start()
          }
        },
        restartDelayMs,
    )
  }
}

private fun Bundle?.firstRecognitionResult(): String =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

private fun Int.isRecoverableSpeechError(): Boolean =
    this == SpeechRecognizer.ERROR_NO_MATCH ||
        this == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
        this == SpeechRecognizer.ERROR_RECOGNIZER_BUSY

private fun Int.speechErrorName(): String =
    when (this) {
      SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO"
      SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT"
      SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS"
      SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK"
      SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
      SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH"
      SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY"
      SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER"
      SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT"
      else -> "UNKNOWN"
    }

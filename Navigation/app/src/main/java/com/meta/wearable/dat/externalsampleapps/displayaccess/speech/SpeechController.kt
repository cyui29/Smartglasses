package com.meta.wearable.dat.externalsampleapps.displayaccess.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/** Owns one recognition session and serializes restart requests from callbacks. */
class SpeechController(
    context: Context,
    private val onListeningStarted: () -> Unit = {},
    private val onListeningEnded: () -> Unit = {},
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (SpeechError) -> Unit,
) {
  private companion object {
    private const val TAG = "SpeechController"
  }

  private val recognizer: SpeechRecognizer? =
      if (SpeechRecognizer.isRecognitionAvailable(context)) {
        SpeechRecognizer.createSpeechRecognizer(context)
      } else null
  private var listening = false
  private val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.KOREAN.toLanguageTag())
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, Locale.KOREAN.toLanguageTag())
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1_500L)
    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3_500L)
    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
  }
  val isAvailable: Boolean get() = recognizer != null

  init {
    recognizer?.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        Log.d(TAG, "Ready for speech")
        onListeningStarted()
      }
      override fun onBeginningOfSpeech() {
        Log.d(TAG, "Beginning of speech")
      }
      override fun onRmsChanged(rmsdB: Float) = Unit
      override fun onBufferReceived(buffer: ByteArray?) = Unit
      override fun onEndOfSpeech() {
        Log.d(TAG, "End of speech")
        listening = false
        onListeningEnded()
      }
      override fun onResults(results: Bundle?) {
        listening = false
        Log.d(TAG, "Final speech results received")
        onListeningEnded()
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let(onFinal)
      }
      override fun onPartialResults(results: Bundle?) {
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            ?.let(onPartial)
      }
      override fun onEvent(eventType: Int, params: Bundle?) = Unit
      override fun onError(error: Int) {
        listening = false
        Log.w(TAG, "Speech recognizer error: $error")
        onListeningEnded()
        onError(
            when (error) {
              SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechError.BUSY
              SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechError.TIMEOUT
              SpeechRecognizer.ERROR_NO_MATCH -> SpeechError.NO_MATCH
              SpeechRecognizer.ERROR_CLIENT -> SpeechError.CLIENT
              else -> SpeechError.TRANSIENT
            },
        )
      }
    })
  }

  fun startListening() {
    if (recognizer == null) { onError(SpeechError.UNAVAILABLE); return }
    if (listening) return
    listening = true
    recognizer.startListening(intent)
  }

  fun stop() { listening = false; recognizer?.stopListening() }
  fun release() { listening = false; recognizer?.cancel(); recognizer?.destroy() }
}

enum class SpeechError { BUSY, TIMEOUT, NO_MATCH, CLIENT, TRANSIENT, UNAVAILABLE }

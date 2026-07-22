package com.meta.wearable.dat.externalsampleapps.displayaccess.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Serializes speech output and reports completion through one callback path. */
class TtsController(
    context: Context,
    private val onStateChanged: (TtsControllerState) -> Unit,
    private val onFinished: (Boolean) -> Unit,
) {
  private var ready = false
  private lateinit var tts: TextToSpeech

  init {
    onStateChanged(TtsControllerState.INITIALIZING)
    tts = TextToSpeech(context.applicationContext) { status ->
      ready = status == TextToSpeech.SUCCESS
      if (ready) {
        tts.language = Locale.KOREAN
        onStateChanged(TtsControllerState.READY)
      } else {
        onStateChanged(TtsControllerState.ERROR)
      }
    }
    tts.setOnUtteranceProgressListener(
        object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {
            onStateChanged(TtsControllerState.SPEAKING)
          }

          override fun onDone(utteranceId: String?) {
            onStateChanged(TtsControllerState.READY)
            onFinished(true)
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            onStateChanged(TtsControllerState.ERROR)
            onFinished(false)
          }

          override fun onError(utteranceId: String?, errorCode: Int) {
            onStateChanged(TtsControllerState.ERROR)
            onFinished(false)
          }
        },
    )
  }

  fun speak(text: String): Boolean {
    if (!ready || text.isBlank()) return false
    return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "navigation-response") == TextToSpeech.SUCCESS
  }

  fun stop() { tts.stop() }
  fun release() { tts.stop(); tts.shutdown() }
}

enum class TtsControllerState { INITIALIZING, READY, SPEAKING, ERROR }

/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

// StreamScreen - DAT Camera Streaming UI
//
// This composable demonstrates the main streaming UI for DAT camera functionality. It shows how to
// display live video from wearable devices and handle photo capture.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.ui

import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meta.wearable.dat.camera.types.StreamState
import com.meta.wearable.dat.externalsampleapps.cameraaccess.R
import com.meta.wearable.dat.externalsampleapps.cameraaccess.stream.StreamUiState
import com.meta.wearable.dat.externalsampleapps.cameraaccess.stream.StreamViewModel
import com.meta.wearable.dat.externalsampleapps.cameraaccess.stream.VoiceListeningSnapshot
import com.meta.wearable.dat.externalsampleapps.cameraaccess.stream.VoiceRecognitionSession
import com.meta.wearable.dat.externalsampleapps.cameraaccess.stream.VoiceRecognitionStateController
import com.meta.wearable.dat.externalsampleapps.cameraaccess.wearables.WearablesViewModel

@Composable
fun StreamScreen(
    wearablesViewModel: WearablesViewModel,
    modifier: Modifier = Modifier,
    streamViewModel: StreamViewModel =
        viewModel(
            factory =
                StreamViewModel.Factory(
                    application = (LocalActivity.current as ComponentActivity).application,
                    wearablesViewModel = wearablesViewModel,
                ),
        ),
) {
  val streamUiState by streamViewModel.uiState.collectAsStateWithLifecycle()
  val listenRequest = androidx.compose.runtime.remember { mutableIntStateOf(0) }

  LaunchedEffect(Unit) { streamViewModel.startStream() }
  SpeechRecognitionEffect(
      streamState = streamUiState.streamState,
      listenRequest = listenRequest.intValue,
      isSpeaking = streamUiState.isSpeaking,
      streamViewModel = streamViewModel,
  )
  TtsEffect(
      streamState = streamUiState.streamState,
      ttsText = streamUiState.ttsText,
      streamViewModel = streamViewModel,
  )

  Box(modifier = modifier.fillMaxSize()) {
    streamUiState.videoFrame?.let { videoFrame ->
      // Use key() to force recomposition when frame counter changes,
      // even if the bitmap reference is the same (due to caching optimization)
      key(streamUiState.videoFrameCount) {
        Image(
            bitmap = videoFrame.asImageBitmap(),
            contentDescription = stringResource(R.string.live_stream),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
      }
    }
    if (streamUiState.streamState == StreamState.STARTING) {
      CircularProgressIndicator(
          modifier = Modifier.align(Alignment.Center),
      )
    }

    VoiceAndAnalysisStatus(
        state = streamUiState,
        onListenClick = { listenRequest.intValue += 1 },
        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp),
    )

    Box(modifier = Modifier.fillMaxSize().padding(all = 24.dp)) {
      Row(
          modifier =
              Modifier.align(Alignment.BottomCenter)
                  .navigationBarsPadding()
                  .fillMaxWidth()
                  .height(56.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        SwitchButton(
            label = stringResource(R.string.stop_stream_button_title),
            onClick = {
              streamViewModel.stopStream()
              wearablesViewModel.navigateToDeviceSelection()
            },
            isDestructive = true,
            modifier = Modifier.weight(1f),
        )

        // Photo capture button
        CaptureButton(
            onClick = { streamViewModel.capturePhoto() },
        )
      }
    }
  }

  streamUiState.capturedPhoto?.let { photo ->
    if (streamUiState.isShareDialogVisible) {
      SharePhotoDialog(
          photo = photo,
          onDismiss = { streamViewModel.hideShareDialog() },
          onShare = { bitmap ->
            streamViewModel.sharePhoto(bitmap)
            streamViewModel.hideShareDialog()
          },
      )
    }
  }
}

@Composable
private fun VoiceAndAnalysisStatus(
    state: StreamUiState,
    onListenClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  Surface(
      modifier = modifier.fillMaxWidth().heightIn(max = 360.dp),
      shape = RoundedCornerShape(4.dp),
      color = Color.Black.copy(alpha = 0.72f),
      contentColor = Color.White,
  ) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
            text =
                if (state.isListening) {
                  stringResource(R.string.voice_listening)
                } else {
                  stringResource(R.string.voice_standby)
                },
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(
            onClick = onListenClick,
            enabled = !state.isListening && !state.isCapturing && !state.analysisInFlight,
        ) {
          Icon(
              imageVector = Icons.Default.Mic,
              contentDescription = stringResource(R.string.voice_listen_again),
          )
        }
      }
      Text(
          text =
              stringResource(
                  R.string.recognized_speech,
                  state.recognizedSpeech.ifBlank {
                    stringResource(R.string.recognized_speech_empty)
                  },
              )
      )
      if (state.isSpeaking) {
        Text(text = stringResource(R.string.voice_speaking))
      }
      if (state.analysisInFlight) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Text(text = stringResource(R.string.analysis_in_progress))
        }
      }
      if (state.foodName.isNotBlank()) {
        Text(
            text = stringResource(R.string.analysis_food_name, state.foodName),
            fontWeight = FontWeight.SemiBold,
        )
      }
      if (state.recipeText.isNotBlank()) {
        Text(text = state.recipeText)
      }
      state.voiceError?.let { error ->
        Text(
            text = stringResource(R.string.voice_error, error),
            color = MaterialTheme.colorScheme.error,
        )
      }
      state.analysisError?.let { error ->
        Text(
            text = stringResource(R.string.analysis_error, error),
            color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun SpeechRecognitionEffect(
    streamState: StreamState,
    listenRequest: Int,
    isSpeaking: Boolean,
    streamViewModel: StreamViewModel,
) {
  val context = LocalContext.current
  val microphoneGranted =
      androidx.compose.runtime.remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
      }
  val permissionLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        microphoneGranted.value = granted
        if (!granted) {
          streamViewModel.onVoiceError(context.getString(R.string.voice_permission_denied))
        }
      }
  val speechController =
      androidx.compose.runtime.remember(context, streamViewModel) {
        SpeechRecognitionController(
            context = context,
            callbacks =
                object : SpeechRecognitionController.Callbacks {
                  override fun onListeningStarted() {
                    streamViewModel.onSpeechRecognitionStarted()
                  }

                  override fun onListeningStopped() {
                    streamViewModel.onSpeechRecognitionStopped()
                  }

                  override fun onPartialResult(text: String) {
                    streamViewModel.onSpeechPartialResult(text)
                  }

                  override fun onFinalResult(text: String) {
                    streamViewModel.onSpeechFinalResult(text)
                  }

                  override fun onRecoverableError(error: Int) {
                    streamViewModel.onVoiceError(context.getString(speechErrorMessage(error)))
                  }

                  override fun onFatalError(error: Int) {
                    streamViewModel.onVoiceError(context.getString(speechErrorMessage(error)))
                  }
                },
        )
      }

  val voiceStateController =
      androidx.compose.runtime.remember(speechController, streamViewModel, context) {
        VoiceRecognitionStateController(
            object : VoiceRecognitionSession {
              override fun startListening() {
                runCatching { speechController.start() }
                    .onFailure {
                      streamViewModel.onVoiceError(
                          context.getString(R.string.voice_recognition_start_failed)
                      )
                    }
              }

              override fun stopListening() {
                speechController.cancel()
              }
            }
        )
      }

  DisposableEffect(speechController, streamViewModel) {
    onDispose {
      voiceStateController.onScreenDisposed()
      speechController.release()
      streamViewModel.onSpeechRecognitionStopped()
    }
  }

  LaunchedEffect(
      streamState,
      listenRequest,
      microphoneGranted.value,
      isSpeaking,
      voiceStateController,
  ) {
    val inactiveSnapshot =
        VoiceListeningSnapshot(
            isStreaming = false,
            hasAudioPermission = microphoneGranted.value,
            isTtsSpeaking = isSpeaking,
        )
    if (streamState != StreamState.STREAMING) {
      voiceStateController.update(inactiveSnapshot)
      return@LaunchedEffect
    }
    if (!microphoneGranted.value) {
      voiceStateController.update(inactiveSnapshot)
      permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
      return@LaunchedEffect
    }
    if (!speechController.isAvailable()) {
      voiceStateController.update(inactiveSnapshot)
      streamViewModel.onVoiceError(context.getString(R.string.voice_recognition_unavailable))
      return@LaunchedEffect
    }

    voiceStateController.update(
        VoiceListeningSnapshot(
            isStreaming = streamState == StreamState.STREAMING,
            hasAudioPermission = microphoneGranted.value,
            isTtsSpeaking = isSpeaking,
        )
    )
  }
}

@Composable
private fun TtsEffect(
    streamState: StreamState,
    ttsText: String,
    streamViewModel: StreamViewModel,
) {
  val context = LocalContext.current
  val lastSpokenText = androidx.compose.runtime.remember { mutableStateOf("") }
  val ttsController =
      androidx.compose.runtime.remember(context, streamViewModel) {
        TtsController(
            context = context,
            callbacks =
                object : TtsController.Callbacks {
                  override fun onReady() = Unit

                  override fun onStart() {
                    streamViewModel.onTtsPlaybackStarting()
                  }

                  override fun onDone() {
                    streamViewModel.onTtsPlaybackCompleted()
                  }

                  override fun onError() {
                    streamViewModel.onTtsPlaybackFailed()
                  }
                },
        )
      }

  DisposableEffect(ttsController) { onDispose { ttsController.release() } }

  LaunchedEffect(streamState, ttsText, ttsController) {
    if (streamState != StreamState.STREAMING) {
      ttsController.stop()
      streamViewModel.onTtsPlaybackCompleted()
      return@LaunchedEffect
    }
    if (ttsText.isBlank() || ttsText == lastSpokenText.value) return@LaunchedEffect

    lastSpokenText.value = ttsText
    streamViewModel.onTtsPlaybackStarting()
    ttsController.speak(ttsText)
  }
}

private fun speechErrorMessage(error: Int): Int =
    when (error) {
      SpeechRecognizer.ERROR_AUDIO -> R.string.voice_error_audio
      SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_permission_denied
      SpeechRecognizer.ERROR_NETWORK,
      SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> R.string.voice_error_network
      SpeechRecognizer.ERROR_NO_MATCH -> R.string.voice_error_no_match
      SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> R.string.voice_error_busy
      SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.voice_error_timeout
      else -> R.string.voice_error_unknown
    }

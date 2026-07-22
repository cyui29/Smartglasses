package com.meta.wearable.dat.externalsampleapps.displayaccess.speech

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.Destination
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.NavigationUiState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.DestinationSearchState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.NavigationEngine
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.TrackingQuality
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.UserPose
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.VoiceQuery
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.VoiceState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location.AndroidHeadingTracker
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location.AndroidLocationTracker
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location.HeadingSample
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location.PoseSample
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.ui.NavigationViewModel
import com.meta.wearable.dat.externalsampleapps.displayaccess.openai.OpenAiPlaceIntentRepository
import com.meta.wearable.dat.externalsampleapps.displayaccess.openai.PlaceIntentAnalysisResult
import com.meta.wearable.dat.externalsampleapps.displayaccess.places.PlacesRepository
import com.meta.wearable.dat.externalsampleapps.displayaccess.places.PlacesSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SpeechTestViewModel(application: Application) : AndroidViewModel(application) {
  private val navigationViewModel = InternalNavigationState()
  private val _uiState = MutableStateFlow(SpeechTestUiState())
  val uiState: StateFlow<SpeechTestUiState> = _uiState.asStateFlow()
  private val placeIntentRepository = OpenAiPlaceIntentRepository()
  private val placesRepository = PlacesRepository()
  private val navigationEngine = NavigationEngine()
  private val locationTracker = AndroidLocationTracker(application.applicationContext)
  private val headingTracker = AndroidHeadingTracker(application.applicationContext)
  private var placeIntentJob: Job? = null
  private var placesJob: Job? = null
  private var latestLocationPose: UserPose? = null
  private var latestLocationQuality: TrackingQuality = TrackingQuality.UNAVAILABLE
  private var latestHeading: HeadingSample? = null

  private val speechController =
      SpeechController(
          context = application.applicationContext,
          onListeningStarted = ::handleListeningStarted,
          onListeningEnded = ::handleListeningEnded,
          onPartial = ::handlePartialResult,
          onFinal = ::handleFinalResult,
          onError = ::handleSpeechError,
      )

  private val ttsController =
      TtsController(
          context = application.applicationContext,
          onStateChanged = ::handleTtsState,
          onFinished = ::handleTtsFinished,
      )

  init {
    syncNavigationState()
    _uiState.update { it.copy(isRecognizerAvailable = speechController.isAvailable) }
    startTracking()
  }

  fun startListening() {
    placeIntentJob?.cancel()
    placesJob?.cancel()
    ttsController.stop()
    if (!navigationViewModel.transitionVoiceState(VoiceState.LISTENING)) return
    navigationViewModel.update {
      it.copy(
          voiceQuery = it.voiceQuery.copy(partialText = "", finalText = null),
          placeIntent = null,
          destinationCandidates = emptyList(),
          destinationSearchState = DestinationSearchState.Idle,
          errorMessage = null,
      )
    }
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage = "Listening for Korean speech",
    )
    speechController.startListening()
  }

  fun stopListening() {
    speechController.stop()
    navigationViewModel.transitionVoiceState(VoiceState.IDLE)
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage = "Recognition stopped",
    )
  }

  fun updateTtsInput(value: String) {
    _uiState.update { it.copy(ttsInput = value) }
  }

  fun speakTtsInput() {
    val text = _uiState.value.ttsInput.ifBlank { _uiState.value.navigationState.voiceQuery.finalText.orEmpty() }.trim()
    if (text.isBlank()) {
      navigationViewModel.transitionVoiceState(VoiceState.ERROR)
      navigationViewModel.update { it.copy(errorMessage = "Enter text or recognize a phrase first") }
      syncNavigationState(
          ttsState = TtsUiState.ERROR,
          eventMessage = "TTS was not started",
      )
      return
    }

    speechController.stop()
    navigationViewModel.transitionVoiceState(VoiceState.SPEAKING)
    navigationViewModel.update { it.copy(errorMessage = null) }
    syncNavigationState(
        ttsState = TtsUiState.STARTING,
        eventMessage = "Speaking \"$text\"",
    )
    if (!ttsController.speak(text)) {
      navigationViewModel.transitionVoiceState(VoiceState.ERROR)
      navigationViewModel.update { it.copy(errorMessage = "TTS is not ready yet") }
      syncNavigationState(
          ttsState = TtsUiState.ERROR,
          eventMessage = "TTS start failed",
      )
    }
  }

  fun analyzeTtsInputAsDestination() {
    val text = _uiState.value.ttsInput.trim()
    if (text.isBlank()) {
      navigationViewModel.transitionVoiceState(VoiceState.ERROR)
      navigationViewModel.update { it.copy(errorMessage = "Enter or recognize text first") }
      syncNavigationState(eventMessage = "Destination analysis was not started")
      return
    }

    navigationViewModel.transitionVoiceState(VoiceState.PROCESSING)
    navigationViewModel.update {
      it.copy(
          voiceQuery = it.voiceQuery.copy(finalText = text),
          placeIntent = null,
          destinationCandidates = emptyList(),
          destinationSearchState = DestinationSearchState.Idle,
          errorMessage = null,
      )
    }
    syncNavigationState(eventMessage = "Analyzing text as destination...")
    analyzePlaceIntent(text)
  }

  fun confirmDestinationCandidate(index: Int) {
    val destination = _uiState.value.navigationState.destinationCandidates.getOrNull(index) ?: return
    navigationViewModel.update {
      it.copy(
          destination = destination,
          destinationCandidates = emptyList(),
          destinationSearchState = DestinationSearchState.Confirmed(destination),
          errorMessage = null,
      )
    }
    updateNavigationForDestination(destination)
    syncNavigationState(eventMessage = "Destination candidate selected")
  }

  fun stopTts() {
    ttsController.stop()
    if (_uiState.value.navigationState.voiceState == VoiceState.SPEAKING) {
      navigationViewModel.transitionVoiceState(VoiceState.IDLE)
    }
    syncNavigationState(
        ttsState = if (_uiState.value.isTtsReady) TtsUiState.READY else TtsUiState.INITIALIZING,
        eventMessage = "TTS stopped",
    )
  }

  fun clearTranscript() {
    placeIntentJob?.cancel()
    placesJob?.cancel()
    navigationViewModel.transitionVoiceState(VoiceState.IDLE)
    navigationViewModel.update {
      it.copy(
          voiceQuery = VoiceQuery(),
          placeIntent = null,
          destination = null,
          destinationCandidates = emptyList(),
          destinationSearchState = DestinationSearchState.Idle,
          errorMessage = null,
      )
    }
    _uiState.update { it.copy(ttsInput = "", eventMessage = "Transcript cleared") }
    syncNavigationState(ttsState = _uiState.value.ttsState)
  }

  private fun handlePartialResult(text: String) {
    navigationViewModel.update {
      it.copy(
          voiceQuery = it.voiceQuery.copy(partialText = text),
          errorMessage = null,
      )
    }
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage = "Receiving partial speech",
    )
  }

  private fun handleListeningStarted() {
    navigationViewModel.transitionVoiceState(VoiceState.LISTENING)
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage = "Recognizer is ready. Speak now.",
    )
  }

  private fun handleListeningEnded() {
    if (_uiState.value.navigationState.voiceState == VoiceState.LISTENING) {
      syncNavigationState(
          ttsState = _uiState.value.ttsState,
          eventMessage = "Recognizer stopped listening",
      )
    }
  }

  private fun handleFinalResult(text: String) {
    navigationViewModel.transitionVoiceState(VoiceState.PROCESSING)
    navigationViewModel.update {
      it.copy(
          voiceQuery = it.voiceQuery.copy(partialText = "", finalText = text),
          errorMessage = null,
      )
    }
    _uiState.update { it.copy(ttsInput = text) }
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage = "Final speech recognized. Extracting place intent...",
    )
    analyzePlaceIntent(text)
  }

  private fun handleSpeechError(error: SpeechError) {
    val message =
        when (error) {
          SpeechError.BUSY -> "Speech recognizer is busy"
          SpeechError.TIMEOUT -> "No speech detected. Try speaking immediately after tapping."
          SpeechError.NO_MATCH -> "Speech was heard but no match was recognized."
          SpeechError.CLIENT -> "Recognizer stopped on the device."
          SpeechError.TRANSIENT -> "Speech recognition failed."
          SpeechError.UNAVAILABLE -> "Speech recognition is unavailable on this device"
        }
    val nextVoiceState =
        when (error) {
          SpeechError.TIMEOUT, SpeechError.NO_MATCH -> VoiceState.IDLE
          else -> VoiceState.ERROR
        }
    navigationViewModel.transitionVoiceState(nextVoiceState)
    navigationViewModel.update { it.copy(errorMessage = message) }
    syncNavigationState(
        ttsState = _uiState.value.ttsState,
        eventMessage =
            when (error) {
              SpeechError.TIMEOUT -> "Recognition timed out"
              SpeechError.NO_MATCH -> "Recognition produced no match"
              else -> "Recognition error: ${error.name}"
            },
    )
  }

  private fun handleTtsState(state: TtsControllerState) {
    val nextTtsState =
        when (state) {
          TtsControllerState.INITIALIZING -> TtsUiState.INITIALIZING
          TtsControllerState.READY -> TtsUiState.READY
          TtsControllerState.SPEAKING -> TtsUiState.SPEAKING
          TtsControllerState.ERROR -> TtsUiState.ERROR
        }
    syncNavigationState(ttsState = nextTtsState)
  }

  private fun handleTtsFinished(success: Boolean) {
    if (success) {
      navigationViewModel.transitionVoiceState(VoiceState.IDLE)
      navigationViewModel.update { it.copy(errorMessage = null) }
      syncNavigationState(
          ttsState = if (_uiState.value.isTtsReady) TtsUiState.READY else TtsUiState.INITIALIZING,
          eventMessage = "TTS playback completed",
      )
      return
    }

    navigationViewModel.transitionVoiceState(VoiceState.ERROR)
    navigationViewModel.update { it.copy(errorMessage = "TTS playback failed") }
    syncNavigationState(
        ttsState = TtsUiState.ERROR,
        eventMessage = "TTS playback failed",
    )
  }

  private fun syncNavigationState(
      ttsState: TtsUiState = _uiState.value.ttsState,
      eventMessage: String = _uiState.value.eventMessage,
  ) {
    val navigationState = navigationViewModel.uiState.value
    _uiState.update {
      it.copy(
          navigationState = navigationState,
          ttsState = ttsState,
          isTtsReady = ttsState == TtsUiState.READY || ttsState == TtsUiState.SPEAKING,
          eventMessage = eventMessage,
      )
    }
  }

  override fun onCleared() {
    placeIntentJob?.cancel()
    placesJob?.cancel()
    locationTracker.stop()
    headingTracker.stop()
    speechController.release()
    ttsController.release()
    super.onCleared()
  }

  private fun startTracking() {
    locationTracker.getCurrentPose(
        onPose = ::handlePoseSample,
        onError = ::handleLocationError,
    )
    locationTracker.startLocationUpdates(
        onPose = ::handlePoseSample,
        onError = ::handleLocationError,
    )
    headingTracker.start(
        onHeading = ::handleHeadingSample,
        onError = ::handleHeadingError,
    )
  }

  private fun handlePoseSample(sample: PoseSample) {
    latestLocationPose = sample.pose
    latestLocationQuality = sample.quality
    headingTracker.updateLocationForDeclination(sample.pose.latitude, sample.pose.longitude)
    headingTracker.useMovementBearingFallback(sample.movementBearingDeg)
    updatePoseAndNavigation()

    val state = _uiState.value.navigationState
    val intent = state.placeIntent
    if (intent != null &&
        state.destination == null &&
        state.destinationSearchState == DestinationSearchState.LocationUnavailable) {
      searchPlacesForIntent(intent)
    }
  }

  private fun handleHeadingSample(sample: HeadingSample) {
    latestHeading = sample
    updatePoseAndNavigation()
  }

  private fun handleLocationError(message: String) {
    latestLocationQuality = TrackingQuality.UNAVAILABLE
    navigationViewModel.update {
      it.copy(
          locationQuality = TrackingQuality.UNAVAILABLE,
          errorMessage = it.errorMessage ?: message,
      )
    }
    syncNavigationState(eventMessage = "Location unavailable")
  }

  private fun handleHeadingError(message: String) {
    navigationViewModel.update {
      it.copy(
          headingQuality = TrackingQuality.UNAVAILABLE,
          errorMessage = it.errorMessage ?: message,
      )
    }
    syncNavigationState(eventMessage = "Heading unavailable")
  }

  private fun updatePoseAndNavigation() {
    val locationPose = latestLocationPose ?: return
    val heading = latestHeading
    val pose =
        locationPose.copy(
            trueHeadingDeg = heading?.trueHeadingDeg,
            headingAccuracyDeg = heading?.accuracyDeg,
        )
    val destination = _uiState.value.navigationState.destination
    val snapshot = destination?.let { navigationEngine.update(pose, it, System.currentTimeMillis()) }
    navigationViewModel.update {
      it.copy(
          userPose = pose,
          locationQuality = latestLocationQuality,
          headingQuality = heading?.quality ?: TrackingQuality.UNAVAILABLE,
          navigation = snapshot ?: it.navigation,
      )
    }
    syncNavigationState()
  }

  private fun analyzePlaceIntent(finalText: String) {
    placeIntentJob?.cancel()
    placeIntentJob =
        viewModelScope.launch {
          when (val result = placeIntentRepository.analyzeFinalText(finalText)) {
            is PlaceIntentAnalysisResult.Success -> {
              navigationViewModel.update {
                it.copy(
                    placeIntent = result.intent,
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.Searching,
                    errorMessage = null,
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage =
                      if (result.intent.needsClarification) {
                        "Place intent needs clarification"
                      } else {
                        "Place intent extracted"
                      },
              )
              searchPlacesForIntent(result.intent)
            }
            is PlaceIntentAnalysisResult.Failure -> {
              navigationViewModel.transitionVoiceState(VoiceState.ERROR)
              navigationViewModel.update {
                it.copy(
                    placeIntent = null,
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.Failed(result.reason),
                    errorMessage = result.reason,
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Place intent extraction failed",
              )
            }
          }
        }
  }

  private fun searchPlacesForIntent(
      intent: com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent,
  ) {
    placesJob?.cancel()
    placesJob =
        viewModelScope.launch {
          when (val result = placesRepository.searchDestination(intent, _uiState.value.navigationState.userPose)) {
            is PlacesSearchResult.Confirmed -> {
              navigationViewModel.update {
                it.copy(
                    destination = result.destination,
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.Confirmed(result.destination),
                    errorMessage = null,
                )
              }
              updateNavigationForDestination(result.destination)
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Destination confirmed",
              )
            }
            is PlacesSearchResult.Candidates -> {
              navigationViewModel.update {
                it.copy(
                    destinationCandidates = result.destinations,
                    destinationSearchState = DestinationSearchState.Candidates(result.destinations),
                    errorMessage = null,
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Choose one of the destination candidates",
              )
            }
            PlacesSearchResult.NoResults -> {
              navigationViewModel.update {
                it.copy(
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.NoResults,
                    errorMessage = "No Places results found",
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Places returned no results",
              )
            }
            PlacesSearchResult.LocationUnavailable -> {
              navigationViewModel.update {
                it.copy(
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.LocationUnavailable,
                    errorMessage = "Current location is required before Places search",
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Location unavailable for Places search",
              )
            }
            is PlacesSearchResult.ApiError -> {
              navigationViewModel.update {
                it.copy(
                    destinationCandidates = emptyList(),
                    destinationSearchState = DestinationSearchState.Failed(result.reason),
                    errorMessage = result.reason,
                )
              }
              syncNavigationState(
                  ttsState = _uiState.value.ttsState,
                  eventMessage = "Places search failed",
              )
            }
          }
        }
  }

  private fun updateNavigationForDestination(destination: Destination) {
    val pose = _uiState.value.navigationState.userPose ?: return
    val snapshot = navigationEngine.update(pose, destination, System.currentTimeMillis())
    navigationViewModel.update { it.copy(navigation = snapshot) }
  }

  private class InternalNavigationState : NavigationViewModel()
}

data class SpeechTestUiState(
    val navigationState: NavigationUiState = NavigationUiState(),
    val ttsState: TtsUiState = TtsUiState.INITIALIZING,
    val ttsInput: String = "",
    val isRecognizerAvailable: Boolean = false,
    val isTtsReady: Boolean = false,
    val eventMessage: String = "Waiting for interaction",
)

enum class TtsUiState {
  INITIALIZING,
  READY,
  STARTING,
  SPEAKING,
  ERROR,
}

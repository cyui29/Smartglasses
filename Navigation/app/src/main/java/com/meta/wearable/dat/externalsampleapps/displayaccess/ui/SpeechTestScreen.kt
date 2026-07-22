package com.meta.wearable.dat.externalsampleapps.displayaccess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meta.wearable.dat.externalsampleapps.displayaccess.R
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.DestinationSearchState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.VoiceState
import com.meta.wearable.dat.externalsampleapps.displayaccess.speech.SpeechTestUiState
import com.meta.wearable.dat.externalsampleapps.displayaccess.speech.TtsUiState

private val VoiceScreenBackground = Color(0xFFF2F2F7)
private val VoiceCardColor = Color.White
private val VoiceMutedTextColor = Color(0xFF8E8E93)
private val VoiceSuccessColor = Color(0xFF34C759)
private val VoiceErrorColor = Color(0xFFFF5E57)
private val VoicePrimaryColor = Color(0xFF3478F6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechTestScreen(
    uiState: SpeechTestUiState,
    onBack: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onTtsInputChanged: (String) -> Unit,
    onAnalyzeDestination: () -> Unit,
    onSpeak: () -> Unit,
    onStopTts: () -> Unit,
    onClear: () -> Unit,
    onCandidateSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
  val navigationState = uiState.navigationState
  val voiceQuery = navigationState.voiceQuery
  val isListening = navigationState.voiceState == VoiceState.LISTENING
  val isSpeaking = navigationState.voiceState == VoiceState.SPEAKING

  Column(
      modifier =
          modifier
              .fillMaxSize()
              .background(VoiceScreenBackground),
  ) {
    TopAppBar(
        title = {
          Text(
              text = stringResource(R.string.voice_test_title),
              fontWeight = FontWeight.SemiBold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
          }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = VoiceScreenBackground,
                titleContentColor = Color.Black,
            ),
    )

    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      StatusCard(
          title = stringResource(R.string.voice_status_card_title),
          rows =
              listOf(
                  stringResource(R.string.voice_status_label) to navigationState.voiceState.name,
                  stringResource(R.string.tts_status_label) to uiState.ttsState.name,
                  stringResource(R.string.recognizer_status_label) to
                      if (uiState.isRecognizerAvailable) {
                        stringResource(R.string.recognizer_available)
                      } else {
                        stringResource(R.string.recognizer_unavailable)
                      },
              ),
          footer = uiState.eventMessage,
      )

      StatusCard(
          title = stringResource(R.string.voice_transcript_card_title),
          rows =
              listOf(
                  stringResource(R.string.partial_text_label) to
                      voiceQuery.partialText.ifBlank { stringResource(R.string.voice_empty_value) },
                  stringResource(R.string.final_text_label) to
                      voiceQuery.finalText.orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
              ),
          footer = navigationState.errorMessage,
          footerColor =
              if (navigationState.errorMessage == null) VoiceMutedTextColor else VoiceErrorColor,
      )

      StatusCard(
          title = stringResource(R.string.place_intent_card_title),
          rows =
              listOf(
                  stringResource(R.string.place_intent_search_text) to
                      navigationState.placeIntent?.searchText.orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
                  stringResource(R.string.place_intent_place_type) to
                      navigationState.placeIntent?.placeType.orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
                  stringResource(R.string.place_intent_locality_hint) to
                      navigationState.placeIntent?.localityHint.orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
                  stringResource(R.string.place_intent_qualifiers) to
                      navigationState.placeIntent?.qualifiers?.joinToString().orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
                  stringResource(R.string.place_intent_clarification) to
                      (navigationState.placeIntent?.needsClarification?.toString()
                          ?: stringResource(R.string.voice_empty_value)),
              ),
          footer = null,
      )

      StatusCard(
          title = stringResource(R.string.destination_search_card_title),
          rows =
              listOf(
                  stringResource(R.string.destination_search_state) to
                      destinationSearchLabel(navigationState.destinationSearchState),
                  stringResource(R.string.destination_selected) to
                      navigationState.destination?.name.orEmpty().ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
                  stringResource(R.string.destination_candidates) to
                      navigationState.destinationCandidates.joinToString { it.name }.ifBlank {
                        stringResource(R.string.voice_empty_value)
                      },
              ),
          footer =
              when (val state = navigationState.destinationSearchState) {
                is DestinationSearchState.Failed -> state.reason
                DestinationSearchState.LocationUnavailable ->
                    stringResource(R.string.destination_location_unavailable)
                DestinationSearchState.NoResults -> stringResource(R.string.destination_no_results)
                else -> null
              },
          footerColor =
              when (navigationState.destinationSearchState) {
                DestinationSearchState.NoResults,
                DestinationSearchState.LocationUnavailable,
                is DestinationSearchState.Failed -> VoiceErrorColor
                else -> VoiceSuccessColor
          },
      )

      navigationState.destinationCandidates.take(3).forEachIndexed { index, destination ->
        Button(
            onClick = { onCandidateSelected(index) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE5E5EA),
                    contentColor = Color.Black,
                ),
        ) {
          Text(destination.name)
        }
      }

      StatusCard(
          title = stringResource(R.string.navigation_status_card_title),
          rows =
              listOf(
                  stringResource(R.string.location_quality_label) to
                      navigationState.locationQuality.name,
                  stringResource(R.string.heading_quality_label) to
                      navigationState.headingQuality.name,
                  stringResource(R.string.navigation_distance_label) to
                      navigationState.navigation?.distanceM?.let { "%.1f m".format(it) }
                          .orEmpty()
                          .ifBlank { stringResource(R.string.voice_empty_value) },
                  stringResource(R.string.navigation_relative_bearing_label) to
                      navigationState.navigation?.relativeBearingDeg?.let { "%.1f°".format(it) }
                          .orEmpty()
                          .ifBlank { stringResource(R.string.voice_empty_value) },
                  stringResource(R.string.navigation_arrow_sector_label) to
                      (navigationState.navigation?.arrowSector?.name
                          ?: stringResource(R.string.voice_empty_value)),
                  stringResource(R.string.navigation_arrived_label) to
                      (navigationState.navigation?.arrived?.toString()
                          ?: stringResource(R.string.voice_empty_value)),
              ),
          footer = null,
      )

      Surface(
          modifier = Modifier.fillMaxWidth(),
          color = VoiceCardColor,
          shape = RoundedCornerShape(24.dp),
      ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
              text = stringResource(R.string.tts_input_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
          )
          OutlinedTextField(
              value = uiState.ttsInput,
              onValueChange = onTtsInputChanged,
              modifier = Modifier.fillMaxWidth(),
              minLines = 3,
              label = { Text(stringResource(R.string.tts_input_hint)) },
          )
        }
      }

      ActionCard(
          title = stringResource(R.string.destination_controls_title),
          primaryAction = {
            Button(
                onClick = onAnalyzeDestination,
                enabled =
                    uiState.ttsInput.isNotBlank() &&
                        navigationState.voiceState != VoiceState.PROCESSING,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = VoicePrimaryColor,
                        contentColor = Color.White,
                    ),
            ) {
              Text(stringResource(R.string.destination_analyze_button))
            }
          },
          secondaryAction = {
            Button(
                onClick = onClear,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE5E5EA),
                        contentColor = Color.Black,
                    ),
            ) {
              Text(stringResource(R.string.voice_clear_button))
            }
          },
      )

      ActionCard(
          title = stringResource(R.string.voice_controls_title),
          primaryAction = {
            Button(
                onClick = onStartListening,
                enabled = uiState.isRecognizerAvailable && !isListening && !isSpeaking,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
            ) {
              Text(stringResource(R.string.voice_start_listening))
            }
          },
          secondaryAction = {
            Button(
                onClick = onStopListening,
                enabled = isListening,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE5E5EA),
                        contentColor = Color.Black,
                    ),
            ) {
              Text(stringResource(R.string.voice_stop_listening))
            }
          },
      )

      ActionCard(
          title = stringResource(R.string.tts_controls_title),
          primaryAction = {
            Button(
                onClick = onSpeak,
                enabled = uiState.isTtsReady && uiState.ttsState != TtsUiState.SPEAKING,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = VoicePrimaryColor,
                        contentColor = Color.White,
                    ),
            ) {
              Text(stringResource(R.string.tts_play_button))
            }
          },
          secondaryAction = {
            Button(
                onClick = onStopTts,
                enabled = uiState.ttsState == TtsUiState.SPEAKING || isSpeaking,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE5E5EA),
                        contentColor = Color.Black,
                    ),
            ) {
              Text(stringResource(R.string.tts_stop_button))
            }
          },
      )
    }
  }
}

@Composable
private fun destinationSearchLabel(state: DestinationSearchState): String =
    when (state) {
      DestinationSearchState.Idle -> "IDLE"
      DestinationSearchState.Searching -> "SEARCHING"
      DestinationSearchState.LocationUnavailable -> "LOCATION_UNAVAILABLE"
      DestinationSearchState.NoResults -> "NO_RESULTS"
      is DestinationSearchState.Candidates -> "CANDIDATES"
      is DestinationSearchState.Confirmed -> "CONFIRMED"
      is DestinationSearchState.Failed -> "FAILED"
    }

@Composable
private fun StatusCard(
    title: String,
    rows: List<Pair<String, String>>,
    footer: String?,
    footerColor: Color = VoiceSuccessColor,
) {
  Surface(
      modifier = Modifier.fillMaxWidth(),
      color = VoiceCardColor,
      shape = RoundedCornerShape(24.dp),
  ) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
      )
      rows.forEachIndexed { index, row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(row.first, color = VoiceMutedTextColor)
          Spacer(modifier = Modifier.width(16.dp))
          Text(row.second, fontWeight = FontWeight.Medium)
        }
        if (index != rows.lastIndex) {
          HorizontalDivider()
        }
      }
      footer?.let {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(footerColor.copy(alpha = 0.12f))
                    .padding(14.dp),
        ) {
          Text(
              text = it,
              color = footerColor,
              style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }
  }
}

@Composable
private fun ActionCard(
    title: String,
    primaryAction: @Composable () -> Unit,
    secondaryAction: @Composable () -> Unit,
) {
  Surface(
      modifier = Modifier.fillMaxWidth(),
      color = VoiceCardColor,
      shape = RoundedCornerShape(24.dp),
  ) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
      )
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        primaryAction()
        secondaryAction()
      }
    }
  }
}

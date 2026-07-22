/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.NavigationUiState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.VoiceState
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.VoiceStateMachine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Owns navigation work for the screen and exposes only immutable state to UI callers. */
open class NavigationViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(NavigationUiState())
  val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()
  private val voiceStateMachine = VoiceStateMachine()

  fun transitionVoiceState(next: VoiceState): Boolean {
    if (!voiceStateMachine.transition(next)) return false
    _uiState.update { it.copy(voiceState = next) }
    return true
  }

  fun update(transform: (NavigationUiState) -> NavigationUiState) {
    _uiState.update(transform)
  }

  fun launchWork(block: suspend CoroutineScope.() -> Unit): Job = viewModelScope.launch(block = block)
}

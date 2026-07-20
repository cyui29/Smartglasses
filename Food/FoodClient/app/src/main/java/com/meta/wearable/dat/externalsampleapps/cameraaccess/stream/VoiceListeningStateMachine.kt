/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.cameraaccess.stream

internal data class VoiceListeningSnapshot(
    val isStreaming: Boolean,
    val hasAudioPermission: Boolean,
    val isTtsSpeaking: Boolean,
    val isScreenActive: Boolean = true,
)

internal fun shouldVoiceRecognitionBeActive(state: VoiceListeningSnapshot): Boolean =
    state.isStreaming && state.hasAudioPermission && state.isScreenActive && !state.isTtsSpeaking

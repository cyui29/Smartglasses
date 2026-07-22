/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AppConfigurationTest {
  @Test
  fun reportsEveryMissingConfigurationWithoutSecretValues() {
    val configuration = AppConfiguration.fromValues(openAiApiKey = "", googleMapsApiKey = " ")

    assertEquals(
        setOf(
            RequiredConfiguration.OPENAI_API_KEY,
            RequiredConfiguration.GOOGLE_MAPS_API_KEY,
        ),
        configuration.validationError?.missing,
    )
  }

  @Test
  fun acceptsConfiguredSecretsAndDoesNotExposeThemFromToString() {
    val openAiSecret = "openai-test-secret"
    val googleSecret = "google-test-secret"
    val configuration = AppConfiguration.fromValues(openAiSecret, googleSecret)

    assertNull(configuration.validationError)
    assertFalse(configuration.toString().contains(openAiSecret))
    assertFalse(configuration.toString().contains(googleSecret))
  }
}

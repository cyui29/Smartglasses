/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.config

import com.meta.wearable.dat.externalsampleapps.displayaccess.BuildConfig

enum class RequiredConfiguration(val propertyName: String) {
  OPENAI_API_KEY("OPENAI_API_KEY"),
  GOOGLE_MAPS_API_KEY("google_maps_api_key"),
}

data class AppConfigurationError(val missing: Set<RequiredConfiguration>) {
  val userMessage: String
    get() =
        "local.properties에 다음 설정을 추가해 주세요: " +
            missing.joinToString { it.propertyName }
}

/**
 * Runtime access to development credentials.
 *
 * Secret values are intentionally excluded from [toString]. Do not log this object or values returned
 * by [openAiApiKey] and [googleMapsApiKey]. Production OpenAI requests must move to an authenticated
 * backend proxy before release.
 */
class AppConfiguration private constructor(
    private val openAiKeyValue: String,
    private val googleMapsKeyValue: String,
) {
  val validationError: AppConfigurationError?
    get() {
      val missing =
          buildSet {
            if (openAiKeyValue.isBlank()) add(RequiredConfiguration.OPENAI_API_KEY)
            if (googleMapsKeyValue.isBlank()) add(RequiredConfiguration.GOOGLE_MAPS_API_KEY)
          }
      return missing.takeIf { it.isNotEmpty() }?.let(::AppConfigurationError)
    }

  fun openAiApiKey(): Result<String> =
      secretResult(RequiredConfiguration.OPENAI_API_KEY, openAiKeyValue)

  fun googleMapsApiKey(): Result<String> =
      secretResult(RequiredConfiguration.GOOGLE_MAPS_API_KEY, googleMapsKeyValue)

  override fun toString(): String =
      "AppConfiguration(isValid=${validationError == null}, missing=${validationError?.missing.orEmpty()})"

  private fun secretResult(configuration: RequiredConfiguration, value: String): Result<String> =
      if (value.isBlank()) {
        Result.failure(
            IllegalStateException(
                "Missing required local configuration: ${configuration.propertyName}",
            ),
        )
      } else {
        Result.success(value)
      }

  companion object {
    fun fromBuildConfig(): AppConfiguration =
        fromValues(
            openAiApiKey = BuildConfig.OPENAI_API_KEY,
            googleMapsApiKey = BuildConfig.GOOGLE_MAPS_API_KEY,
        )

    fun fromValues(openAiApiKey: String, googleMapsApiKey: String): AppConfiguration =
        AppConfiguration(
            openAiKeyValue = openAiApiKey.trim(),
            googleMapsKeyValue = googleMapsApiKey.trim(),
        )
  }
}

package com.meta.wearable.dat.externalsampleapps.displayaccess.openai

import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.data.PlaceIntentMapper
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent

internal data class OpenAiResponsesRequest(
    val model: String,
    val reasoning: ReasoningConfig,
    val instructions: String,
    val input: String,
    val text: TextConfig,
)

internal data class ReasoningConfig(val effort: String)

internal data class TextConfig(val format: JsonSchemaFormat)

internal data class JsonSchemaFormat(
    val type: String,
    val name: String,
    val strict: Boolean,
    val schema: Map<String, Any?>,
)

internal data class OpenAiResponsesResponse(
    val output: List<OpenAiOutputItem> = emptyList(),
)

internal data class OpenAiOutputItem(
    val type: String,
    val content: List<OpenAiContentItem> = emptyList(),
)

internal data class OpenAiContentItem(
    val type: String,
    val text: String? = null,
)

internal data class OpenAiPlaceIntentPayload(
    val searchText: String,
    val placeType: String?,
    val localityHint: String?,
    val qualifiers: List<String>,
    val needsClarification: Boolean,
)

internal object OpenAiPlaceIntentMapper : PlaceIntentMapper<OpenAiPlaceIntentPayload> {
  override fun toDomain(dto: OpenAiPlaceIntentPayload): PlaceIntent =
      PlaceIntent(
          searchText = dto.searchText.trim(),
          placeType = dto.placeType?.trim().takeUnless { it.isNullOrEmpty() },
          localityHint = dto.localityHint?.trim().takeUnless { it.isNullOrEmpty() },
          qualifiers = dto.qualifiers.map(String::trim).filter(String::isNotEmpty).toSet(),
          needsClarification = dto.needsClarification,
      )
}

sealed interface PlaceIntentAnalysisResult {
  data class Success(val intent: PlaceIntent) : PlaceIntentAnalysisResult

  data class Failure(val reason: String) : PlaceIntentAnalysisResult
}

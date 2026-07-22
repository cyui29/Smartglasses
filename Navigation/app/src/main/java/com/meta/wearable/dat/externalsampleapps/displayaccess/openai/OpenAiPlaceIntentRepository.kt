package com.meta.wearable.dat.externalsampleapps.displayaccess.openai

import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import android.util.Log
import java.io.InterruptedIOException
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.coroutineContext

internal class OpenAiPlaceIntentRepository(
    private val transport: OpenAiResponsesTransport = HttpOpenAiResponsesTransport(),
    moshi: Moshi =
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build(),
) {
  private companion object {
    private const val TAG = "OpenAiPlaceIntentRepo"
  }

  private val payloadAdapter: JsonAdapter<OpenAiPlaceIntentPayload> =
      moshi.adapter(OpenAiPlaceIntentPayload::class.java).failOnUnknown()

  suspend fun analyzeFinalText(finalText: String): PlaceIntentAnalysisResult {
    if (finalText.isBlank()) return PlaceIntentAnalysisResult.Failure("Final text was blank")

    val request = buildRequest(finalText.trim())
    val maxAttempts = 3
    var lastError: Throwable? = null

    for (index in 0 until maxAttempts) {
      coroutineContext.ensureActive()
      try {
        runCatching { Log.d(TAG, "Requesting place intent analysis") }
        val response = withTimeout(10_000L) { transport.createResponse(request) }
        val payload = parsePayload(response)
        val validationError = OpenAiPlaceIntentSchema.validationError(payload)
        if (validationError != null) {
          runCatching { Log.w(TAG, "Place intent validation failed: $validationError") }
          return PlaceIntentAnalysisResult.Failure(validationError)
        }
        runCatching { Log.d(TAG, "Place intent analysis succeeded") }
        return PlaceIntentAnalysisResult.Success(OpenAiPlaceIntentMapper.toDomain(payload))
      } catch (error: Throwable) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        runCatching {
          Log.w(TAG, "Place intent analysis failed: ${error.javaClass.simpleName}: ${error.message}")
        }
        lastError = error
        if (!shouldRetry(error) || index == maxAttempts - 1) {
          break
        }
        delay(min(1_500L, 300L * (index + 1)))
      }
    }

    return PlaceIntentAnalysisResult.Failure(lastError?.message ?: "Unknown OpenAI failure")
  }

  internal fun buildRequest(finalText: String): OpenAiResponsesRequest =
      OpenAiResponsesRequest(
          model = "gpt-5.6",
          reasoning = ReasoningConfig(effort = "low"),
          instructions =
              """
              Extract only a place-search intent from the final user utterance.
              Return JSON only and follow the schema exactly.
              Do not infer coordinates, addresses, phone numbers, or specific real-world business existence.
              Do not invent destinations or venues.
              If the user says "nearby", "near me", or "근처", treat that as a current-GPS search condition for later processing.
              In that case, do not fabricate a localityHint or named area from model knowledge.
              If the utterance is not clearly asking to find a place, or if key place details are too ambiguous, set needsClarification to true.
              Use only these fields: searchText, placeType, localityHint, qualifiers, needsClarification.
              Keep text concise and safe for later place search.
              """.trimIndent(),
          input = finalText,
          text =
              TextConfig(
                  format =
                      JsonSchemaFormat(
                          type = "json_schema",
                          name = OpenAiPlaceIntentSchema.schemaName,
                          strict = true,
                          schema = OpenAiPlaceIntentSchema.responseSchema,
                      ),
              ),
      )

  private fun parsePayload(response: OpenAiResponsesResponse): OpenAiPlaceIntentPayload {
    val text =
        response.output
            .firstOrNull { it.type == "message" }
            ?.content
            ?.firstOrNull { it.type == "output_text" }
            ?.text
            ?.trim()
            ?: throw IllegalStateException("OpenAI response did not contain output_text")

    return payloadAdapter.fromJson(text)
        ?: throw IllegalStateException("Structured place intent payload was empty")
  }

  private fun shouldRetry(error: Throwable): Boolean =
      when (error) {
        is InterruptedIOException -> true
        is OpenAiHttpException -> error.code == 429 || error.code in 500..599
        else -> false
      }
}

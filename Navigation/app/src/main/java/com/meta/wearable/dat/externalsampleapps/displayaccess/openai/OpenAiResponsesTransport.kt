package com.meta.wearable.dat.externalsampleapps.displayaccess.openai

import com.meta.wearable.dat.externalsampleapps.displayaccess.config.AppConfiguration
import com.meta.wearable.dat.externalsampleapps.displayaccess.network.SecureHttpClientFactory
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import android.util.Log
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.internal.closeQuietly

internal interface OpenAiResponsesTransport {
  suspend fun createResponse(request: OpenAiResponsesRequest): OpenAiResponsesResponse
}

internal class HttpOpenAiResponsesTransport(
    configuration: AppConfiguration = AppConfiguration.fromBuildConfig(),
    moshi: Moshi =
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build(),
) : OpenAiResponsesTransport {
  private companion object {
    private const val TAG = "OpenAiTransport"
  }

  private val client = SecureHttpClientFactory.create()
  private val requestAdapter: JsonAdapter<OpenAiResponsesRequest> = moshi.adapter(OpenAiResponsesRequest::class.java)
  private val responseAdapter: JsonAdapter<OpenAiResponsesResponse> =
      moshi.adapter(OpenAiResponsesResponse::class.java).failOnUnknown()
  private val apiKey: String = configuration.openAiApiKey().getOrThrow()

  override suspend fun createResponse(request: OpenAiResponsesRequest): OpenAiResponsesResponse =
      suspendCancellableCoroutine { continuation ->
        val body =
            requestAdapter.toJson(request)
                .toRequestBody("application/json; charset=utf-8".toMediaType())
        val call =
            client.newCall(
                Request.Builder()
                    .url("https://api.openai.com/v1/responses")
                    .header("Authorization", "Bearer $apiKey")
                    .header("Content-Type", "application/json")
                    .post(body)
                    .build(),
            )

        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : okhttp3.Callback {
              override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                if (continuation.isCancelled) return
                runCatching { Log.w(TAG, "OpenAI HTTP call failed: ${e.javaClass.simpleName}") }
                continuation.resumeWithException(e)
              }

              override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use { httpResponse ->
                  runCatching { Log.d(TAG, "OpenAI HTTP response code: ${httpResponse.code}") }
                  if (!httpResponse.isSuccessful) {
                    continuation.resumeWithException(
                        OpenAiHttpException(
                            code = httpResponse.code,
                            message = "OpenAI request failed with ${httpResponse.code}",
                        ),
                    )
                    return
                  }

                  val responseBody = httpResponse.body?.string()
                  if (responseBody.isNullOrBlank()) {
                    continuation.resumeWithException(
                        IllegalStateException("OpenAI response body was empty"),
                    )
                    return
                  }

                  try {
                    val parsed = responseAdapter.fromJson(responseBody)
                    if (parsed == null) {
                      continuation.resumeWithException(
                          IllegalStateException("OpenAI response could not be parsed"),
                      )
                    } else {
                      continuation.resume(parsed)
                    }
                  } catch (error: Throwable) {
                    continuation.resumeWithException(error)
                  }
                }
              }
            },
        )
      }
}

internal class OpenAiHttpException(
    val code: Int,
    override val message: String,
) : RuntimeException(message)

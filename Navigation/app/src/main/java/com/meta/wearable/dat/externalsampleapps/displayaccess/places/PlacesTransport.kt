package com.meta.wearable.dat.externalsampleapps.displayaccess.places

import com.meta.wearable.dat.externalsampleapps.displayaccess.config.AppConfiguration
import com.meta.wearable.dat.externalsampleapps.displayaccess.network.SecureHttpClientFactory
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal interface PlacesTextSearchTransport {
  suspend fun searchText(request: PlacesTextSearchRequest): PlacesTextSearchResponse
}

internal class HttpPlacesTextSearchTransport(
    configuration: AppConfiguration = AppConfiguration.fromBuildConfig(),
    moshi: Moshi =
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build(),
) : PlacesTextSearchTransport {
  private val client = SecureHttpClientFactory.create()
  private val requestAdapter: JsonAdapter<PlacesTextSearchRequest> =
      moshi.adapter(PlacesTextSearchRequest::class.java)
  private val responseAdapter: JsonAdapter<PlacesTextSearchResponse> =
      moshi.adapter(PlacesTextSearchResponse::class.java).failOnUnknown()
  private val apiKey: String = configuration.googleMapsApiKey().getOrThrow()

  override suspend fun searchText(request: PlacesTextSearchRequest): PlacesTextSearchResponse =
      suspendCancellableCoroutine { continuation ->
        val body =
            requestAdapter.toJson(request)
                .toRequestBody("application/json; charset=utf-8".toMediaType())
        val call =
            client.newCall(
                Request.Builder()
                    .url("https://places.googleapis.com/v1/places:searchText")
                    .header("Content-Type", "application/json")
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", PLACES_TEXT_SEARCH_FIELD_MASK)
                    .post(body)
                    .build(),
            )

        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : okhttp3.Callback {
              override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
              }

              override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use { httpResponse ->
                  if (!httpResponse.isSuccessful) {
                    continuation.resumeWithException(
                        PlacesHttpException(
                            code = httpResponse.code,
                            message = "Places request failed with ${httpResponse.code}",
                        ),
                    )
                    return
                  }

                  val responseBody = httpResponse.body?.string()
                  if (responseBody.isNullOrBlank()) {
                    continuation.resumeWithException(
                        IllegalStateException("Places response body was empty"),
                    )
                    return
                  }

                  try {
                    val parsed = responseAdapter.fromJson(responseBody)
                    if (parsed == null) {
                      continuation.resumeWithException(
                          IllegalStateException("Places response could not be parsed"),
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

internal class PlacesHttpException(
    val code: Int,
    override val message: String,
) : RuntimeException(message)

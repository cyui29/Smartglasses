package com.meta.wearable.dat.externalsampleapps.cameraaccess.analysis

import android.os.SystemClock
import android.util.Log
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject

data class FoodAnalysis(
    val foodName: String,
    val recipe: String,
    val ttsText: String,
)

sealed interface FoodAnalysisResult {
  data class Success(val analysis: FoodAnalysis) : FoodAnalysisResult

  data class Failure(val reason: FoodAnalysisFailure) : FoodAnalysisResult
}

sealed interface FoodAnalysisFailure {
  data object Network : FoodAnalysisFailure

  data object Timeout : FoodAnalysisFailure

  data class Http(val statusCode: Int) : FoodAnalysisFailure

  data object InvalidResponse : FoodAnalysisFailure

  data object NotFood : FoodAnalysisFailure

  data object ServerAnalysisFailed : FoodAnalysisFailure
}

fun interface FoodAnalysisClient {
  suspend fun analyze(jpegBytes: ByteArray, traceId: String?): FoodAnalysisResult

  suspend fun analyze(jpegBytes: ByteArray): FoodAnalysisResult = analyze(jpegBytes, null)
}

class HttpFoodAnalysisClient(private val serverUrl: String) : FoodAnalysisClient {
  companion object {
    private const val TAG = "CameraAccess:FoodAnalysis"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_RECIPE_LENGTH = 500
  }

  init {
    require(isPrivateHttpUrl(serverUrl)) { "Analysis server must be a private-IP http URL" }
  }

  override suspend fun analyze(jpegBytes: ByteArray, traceId: String?): FoodAnalysisResult {
    val requestId = traceId ?: UUID.randomUUID().toString()
    val endpoint = serverUrl.trimEnd('/') + "/v1/food/analyze"
    val startedAtMs = SystemClock.elapsedRealtime()
    val url = URL(endpoint)
    Log.i(
        TAG,
        "AnalysisFlow traceId=$requestId stage=HTTP_REQUEST_START host=${url.host} port=${url.effectivePort()} jpegBytes=${jpegBytes.size}",
    )
    return try {
      Log.d(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_OPEN_CONNECTION")
      val connection = (url.openConnection() as HttpURLConnection)
      connection.requestMethod = "POST"
      connection.connectTimeout = CONNECT_TIMEOUT_MS
      connection.readTimeout = READ_TIMEOUT_MS
      connection.doOutput = true
      connection.setRequestProperty("Accept", "application/json")
      val boundary = "FoodAnalysis-$requestId"
      connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
      Log.d(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_UPLOAD_START")
      BufferedOutputStream(connection.outputStream).use { output ->
        output.write("--$boundary\r\n".toByteArray())
        output.write("Content-Disposition: form-data; name=\"image\"; filename=\"capture.jpg\"\r\n".toByteArray())
        output.write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
        output.write(jpegBytes)
        output.write("\r\n--$boundary--\r\n".toByteArray())
      }
      Log.d(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_UPLOAD_COMPLETE")
      val status = connection.responseCode
      Log.i(
          TAG,
          "AnalysisFlow traceId=$requestId stage=HTTP_RESPONSE status=$status elapsedMs=${SystemClock.elapsedRealtime() - startedAtMs}",
      )
      if (status !in 200..299) {
        Log.e(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_FAILURE status=$status")
        connection.disconnect()
        return FoodAnalysisResult.Failure(FoodAnalysisFailure.Http(status))
      }
      val body = connection.inputStream.bufferedReader().use { it.readText() }
      connection.disconnect()
      Log.d(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_BODY_READ bodyLength=${body.length}")
      parseResponse(body, requestId)
    } catch (error: SocketTimeoutException) {
      Log.e(
          TAG,
          "AnalysisFlow traceId=$requestId stage=HTTP_TIMEOUT elapsedMs=${SystemClock.elapsedRealtime() - startedAtMs}",
          error,
      )
      FoodAnalysisResult.Failure(FoodAnalysisFailure.Timeout)
    } catch (error: IOException) {
      Log.e(
          TAG,
          "AnalysisFlow traceId=$requestId stage=HTTP_NETWORK_FAILURE type=${error.javaClass.simpleName} message=${error.message} elapsedMs=${SystemClock.elapsedRealtime() - startedAtMs}",
          error,
      )
      FoodAnalysisResult.Failure(FoodAnalysisFailure.Network)
    } catch (error: JSONException) {
      Log.e(TAG, "AnalysisFlow traceId=$requestId stage=HTTP_JSON_FAILURE", error)
      FoodAnalysisResult.Failure(FoodAnalysisFailure.InvalidResponse)
    }
  }

  private fun parseResponse(body: String, requestId: String): FoodAnalysisResult {
    val json = JSONObject(body)
    if (!json.optBoolean("isFood", true) || json.optString("status") == "not_food") {
      Log.w(TAG, "AnalysisFlow traceId=$requestId stage=PARSE_NOT_FOOD")
      return FoodAnalysisResult.Failure(FoodAnalysisFailure.NotFood)
    }
    if (json.optString("status") == "failed") {
      Log.e(TAG, "AnalysisFlow traceId=$requestId stage=PARSE_SERVER_FAILED_STATUS")
      return FoodAnalysisResult.Failure(FoodAnalysisFailure.ServerAnalysisFailed)
    }
    val foodName = json.optString("foodName").trim()
    val recipe = json.optString("recipe").trim()
    val ttsText = json.optString("ttsText").trim()
    if (foodName.isBlank() || recipe.isBlank() || ttsText.isBlank() || recipe.length > MAX_RECIPE_LENGTH) {
      Log.e(TAG, "AnalysisFlow traceId=$requestId stage=PARSE_INVALID_RESPONSE requiredFieldsValid=false")
      return FoodAnalysisResult.Failure(FoodAnalysisFailure.InvalidResponse)
    }
    Log.i(TAG, "AnalysisFlow traceId=$requestId stage=PARSE_SUCCESS foodNameReceived=true recipeLength=${recipe.length} ttsTextReceived=true")
    return FoodAnalysisResult.Success(FoodAnalysis(foodName, recipe, ttsText))
  }

  private fun URL.effectivePort(): Int = if (port == -1) defaultPort else port

  private fun isPrivateHttpUrl(value: String): Boolean =
      runCatching {
            val url = URL(value)
            if (url.protocol != "http") return@runCatching false
            val octets = url.host.split('.').map(String::toInt)
            octets.size == 4 &&
                ((octets[0] == 10) ||
                    (octets[0] == 172 && octets[1] in 16..31) ||
                    (octets[0] == 192 && octets[1] == 168))
          }
          .getOrDefault(false)
}

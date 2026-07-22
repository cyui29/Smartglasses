package com.meta.wearable.dat.externalsampleapps.displayaccess.openai

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OpenAiPlaceIntentRepositoryTest {
  @Test
  fun requestContainsOnlyFinalTextAsInput() = runTest {
    val repository = OpenAiPlaceIntentRepository(transport = FakeTransport(successResponse()))

    val request = repository.buildRequest("강남역 근처 스타벅스 찾아줘")

    assertEquals("강남역 근처 스타벅스 찾아줘", request.input)
    assertEquals("json_schema", request.text.format.type)
    assertTrue(request.instructions.contains("Do not infer coordinates"))
    assertTrue(request.instructions.contains("current-GPS search condition"))
    assertEquals(false, request.text.format.schema["additionalProperties"])
  }

  @Test
  fun validatesUnknownFieldsFromStructuredPayload() = runTest {
    val transport =
        FakeTransport(
            OpenAiResponsesResponse(
                output =
                    listOf(
                        OpenAiOutputItem(
                            type = "message",
                            content =
                                listOf(
                                    OpenAiContentItem(
                                        type = "output_text",
                                        text =
                                            """
                                            {
                                              "searchText":"스타벅스",
                                              "placeType":"cafe",
                                              "localityHint":"강남",
                                              "qualifiers":["open_now"],
                                              "needsClarification":false,
                                              "unexpected":"boom"
                                            }
                                            """.trimIndent(),
                                    ),
                                ),
                        ),
                    ),
            ),
        )
    val repository = OpenAiPlaceIntentRepository(transport = transport)

    val result = repository.analyzeFinalText("강남 스타벅스 찾아줘")

    val failure = assertIs<PlaceIntentAnalysisResult.Failure>(result)
    assertTrue(failure.reason.contains("unexpected"))
  }

  @Test
  fun rejectsMissingRequiredFieldFromStructuredPayload() = runTest {
    val repository =
        OpenAiPlaceIntentRepository(
            transport =
                FakeTransport(
                    successResponse(
                        """
                        {
                          "searchText":"스타벅스",
                          "placeType":"cafe",
                          "localityHint":"강남",
                          "needsClarification":false
                        }
                        """.trimIndent(),
                    ),
                ),
        )

    val result = repository.analyzeFinalText("강남 스타벅스 찾아줘")

    val failure = assertIs<PlaceIntentAnalysisResult.Failure>(result)
    assertTrue(failure.reason.contains("qualifiers") || failure.reason.contains("Required"))
  }

  @Test
  fun rejectsWrongTypeFromStructuredPayload() = runTest {
    val repository =
        OpenAiPlaceIntentRepository(
            transport =
                FakeTransport(
                    successResponse(
                        """
                        {
                          "searchText":"스타벅스",
                          "placeType":"cafe",
                          "localityHint":"강남",
                          "qualifiers":[],
                          "needsClarification":"false"
                        }
                        """.trimIndent(),
                    ),
                ),
        )

    val result = repository.analyzeFinalText("강남 스타벅스 찾아줘")

    val failure = assertIs<PlaceIntentAnalysisResult.Failure>(result)
    assertTrue(failure.reason.contains("Expected a boolean") || failure.reason.contains("BOOLEAN"))
  }

  @Test
  fun retriesOnRateLimitAndThenSucceeds() = runTest {
    val transport =
        FakeTransport(
            OpenAiHttpException(429, "rate limited"),
            successResponse(),
        )
    val repository = OpenAiPlaceIntentRepository(transport = transport)

    val result = repository.analyzeFinalText("성수동 카페 찾아줘")

    val success = assertIs<PlaceIntentAnalysisResult.Success>(result)
    assertEquals("성수동 카페", success.intent.searchText)
    assertEquals(2, transport.invocationCount)
  }

  @Test
  fun limitsRetriesForServerFailures() = runTest {
    val transport =
        FakeTransport(
            OpenAiHttpException(500, "server error"),
            OpenAiHttpException(503, "server error"),
            OpenAiHttpException(502, "server error"),
        )
    val repository = OpenAiPlaceIntentRepository(transport = transport)

    val result = repository.analyzeFinalText("성수동 카페 찾아줘")

    assertIs<PlaceIntentAnalysisResult.Failure>(result)
    assertEquals(3, transport.invocationCount)
  }

  @Test
  fun returnsClarificationIntentWhenModelMarksAmbiguous() = runTest {
    val repository =
        OpenAiPlaceIntentRepository(
            transport =
                FakeTransport(
                    successResponse(
                        """
                        {
                          "searchText":"",
                          "placeType":null,
                          "localityHint":null,
                          "qualifiers":[],
                          "needsClarification":true
                        }
                        """.trimIndent(),
                    ),
                ),
        )

    val result = repository.analyzeFinalText("거기 찾아줘")

    val success = assertIs<PlaceIntentAnalysisResult.Success>(result)
    assertTrue(success.intent.needsClarification)
  }

  private fun successResponse(
      payload: String =
          """
          {
            "searchText":"성수동 카페",
            "placeType":"cafe",
            "localityHint":"성수동",
            "qualifiers":["quiet"],
            "needsClarification":false
          }
          """.trimIndent(),
  ): OpenAiResponsesResponse =
      OpenAiResponsesResponse(
          output =
              listOf(
                  OpenAiOutputItem(
                      type = "message",
                      content = listOf(OpenAiContentItem(type = "output_text", text = payload)),
                  ),
              ),
      )

  private class FakeTransport(vararg results: Any) : OpenAiResponsesTransport {
    private val queue = ArrayDeque(results.toList())
    var invocationCount: Int = 0
      private set

    override suspend fun createResponse(request: OpenAiResponsesRequest): OpenAiResponsesResponse {
      invocationCount += 1
      val next = queue.removeFirst()
      return when (next) {
        is Throwable -> throw next
        is OpenAiResponsesResponse -> next
        else -> error("Unsupported fake result: $next")
      }
    }
  }
}

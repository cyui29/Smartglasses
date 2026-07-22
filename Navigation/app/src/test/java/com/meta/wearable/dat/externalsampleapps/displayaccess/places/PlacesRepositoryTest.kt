package com.meta.wearable.dat.externalsampleapps.displayaccess.places

import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.UserPose
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlacesRepositoryTest {
  private val pose =
      UserPose(
          latitude = 37.5665,
          longitude = 126.9780,
          locationAccuracyM = 12f,
          trueHeadingDeg = null,
          headingAccuracyDeg = null,
      )

  @Test
  fun buildsTextSearchRequestWithKoreanLocationBiasAndSmallPageSize() {
    val repository = PlacesRepository(transport = FakeTransport(PlacesTextSearchResponse()))

    val request =
        repository.buildRequest(
            PlaceIntent(searchText = "스타벅스", placeType = "cafe", localityHint = "시청"),
            pose,
        )

    assertEquals("스타벅스 cafe 시청", request.textQuery)
    assertEquals("ko", request.languageCode)
    assertEquals(5, request.pageSize)
    assertEquals(37.5665, request.locationBias.circle.center.latitude)
    assertEquals(126.9780, request.locationBias.circle.center.longitude)
    assertEquals(3_000.0, request.locationBias.circle.radius)
    assertEquals(
        "places.id,places.displayName,places.formattedAddress,places.location",
        PLACES_TEXT_SEARCH_FIELD_MASK,
    )
  }

  @Test
  fun returnsLocationUnavailableWithoutCallingPlaces() = runTest {
    val transport = FakeTransport(PlacesTextSearchResponse())
    val repository = PlacesRepository(transport = transport)

    val result = repository.searchDestination(PlaceIntent(searchText = "스타벅스"), null)

    assertIs<PlacesSearchResult.LocationUnavailable>(result)
    assertEquals(0, transport.invocationCount)
  }

  @Test
  fun filtersInvalidCoordinatesAndConfirmsSingleValidDestination() = runTest {
    val repository =
        PlacesRepository(
            transport =
                FakeTransport(
                    PlacesTextSearchResponse(
                        places =
                            listOf(
                                place(id = "missing-location", latitude = null, longitude = null),
                                place(id = "valid", latitude = 37.565, longitude = 126.979),
                            ),
                    ),
                ),
        )

    val result = repository.searchDestination(PlaceIntent(searchText = "카페"), pose)

    val confirmed = assertIs<PlacesSearchResult.Confirmed>(result)
    assertEquals("valid", confirmed.destination.placeId)
  }

  @Test
  fun returnsNoResultsWhenAllPlacesAreInvalid() = runTest {
    val repository =
        PlacesRepository(
            transport =
                FakeTransport(
                    PlacesTextSearchResponse(
                        places = listOf(place(id = "bad", latitude = 91.0, longitude = 126.0)),
                    ),
                ),
        )

    val result = repository.searchDestination(PlaceIntent(searchText = "카페"), pose)

    assertIs<PlacesSearchResult.NoResults>(result)
  }

  @Test
  fun sortsMultipleCandidatesByDistanceAndCapsAtThree() = runTest {
    val repository =
        PlacesRepository(
            transport =
                FakeTransport(
                    PlacesTextSearchResponse(
                        places =
                            listOf(
                                place(id = "far", latitude = 37.7, longitude = 127.0),
                                place(id = "near", latitude = 37.5666, longitude = 126.9781),
                                place(id = "mid", latitude = 37.57, longitude = 126.98),
                                place(id = "extra", latitude = 37.58, longitude = 126.99),
                            ),
                    ),
                ),
        )

    val result = repository.searchDestination(PlaceIntent(searchText = "근처 카페"), pose)

    val candidates = assertIs<PlacesSearchResult.Candidates>(result)
    assertEquals(listOf("near", "mid", "extra"), candidates.destinations.map { it.placeId })
  }

  @Test
  fun distinguishesApiErrorsAndLimitsRetries() = runTest {
    val transport =
        FakeTransport(
            PlacesHttpException(500, "server error"),
            PlacesHttpException(503, "server error"),
            PlacesHttpException(502, "server error"),
        )
    val repository = PlacesRepository(transport = transport)

    val result = repository.searchDestination(PlaceIntent(searchText = "카페"), pose)

    assertIs<PlacesSearchResult.ApiError>(result)
    assertEquals(3, transport.invocationCount)
  }

  @Test
  fun returnsNoResultsForEmptyPlacesResponse() = runTest {
    val repository = PlacesRepository(transport = FakeTransport(PlacesTextSearchResponse()))

    val result = repository.searchDestination(PlaceIntent(searchText = "없는 장소"), pose)

    assertIs<PlacesSearchResult.NoResults>(result)
  }

  @Test
  fun fieldMaskDoesNotRequestExtraPlaceFields() {
    val fields = PLACES_TEXT_SEARCH_FIELD_MASK.split(",")

    assertEquals(
        listOf("places.id", "places.displayName", "places.formattedAddress", "places.location"),
        fields,
    )
    assertTrue("places.rating" !in fields)
  }

  private fun place(
      id: String,
      latitude: Double?,
      longitude: Double?,
      name: String = id,
      address: String = "$id address",
  ): PlaceDto =
      PlaceDto(
          id = id,
          displayName = PlaceDisplayNameDto(name),
          formattedAddress = address,
          location =
              if (latitude == null || longitude == null) {
                null
              } else {
                PlacesLatLng(latitude = latitude, longitude = longitude)
              },
      )

  private class FakeTransport(vararg results: Any) : PlacesTextSearchTransport {
    private val queue = ArrayDeque(results.toList())
    var invocationCount: Int = 0
      private set

    override suspend fun searchText(request: PlacesTextSearchRequest): PlacesTextSearchResponse {
      invocationCount += 1
      val next = queue.removeFirst()
      return when (next) {
        is Throwable -> throw next
        is PlacesTextSearchResponse -> next
        else -> error("Unsupported fake result: $next")
      }
    }
  }
}

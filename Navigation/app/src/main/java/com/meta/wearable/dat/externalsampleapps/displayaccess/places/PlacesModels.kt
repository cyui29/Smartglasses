package com.meta.wearable.dat.externalsampleapps.displayaccess.places

import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.data.DestinationMapper
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.Destination

internal const val PLACES_TEXT_SEARCH_FIELD_MASK: String =
    "places.id,places.displayName,places.formattedAddress,places.location"

internal data class PlacesTextSearchRequest(
    val textQuery: String,
    val languageCode: String = "ko",
    val pageSize: Int = 5,
    val locationBias: PlacesLocationBias,
)

internal data class PlacesLocationBias(val circle: PlacesCircle)

internal data class PlacesCircle(
    val center: PlacesLatLng,
    val radius: Double,
)

internal data class PlacesLatLng(
    val latitude: Double,
    val longitude: Double,
)

internal data class PlacesTextSearchResponse(
    val places: List<PlaceDto> = emptyList(),
)

internal data class PlaceDto(
    val id: String? = null,
    val displayName: PlaceDisplayNameDto? = null,
    val formattedAddress: String? = null,
    val location: PlacesLatLng? = null,
)

internal data class PlaceDisplayNameDto(val text: String? = null)

internal object PlacesDestinationMapper : DestinationMapper<PlaceDto> {
  override fun toDomain(dto: PlaceDto): Destination {
    val location = requireNotNull(dto.location) { "place location is required" }
    val id = requireNotNull(dto.id?.takeIf { it.isNotBlank() }) { "place id is required" }
    val name =
        dto.displayName?.text?.takeIf { it.isNotBlank() }
            ?: dto.formattedAddress?.takeIf { it.isNotBlank() }
            ?: id
    return Destination(
        placeId = id,
        name = name,
        address = dto.formattedAddress?.takeIf { it.isNotBlank() },
        latitude = location.latitude,
        longitude = location.longitude,
    )
  }
}

sealed interface PlacesSearchResult {
  data class Confirmed(val destination: Destination) : PlacesSearchResult

  data class Candidates(val destinations: List<Destination>) : PlacesSearchResult

  data object NoResults : PlacesSearchResult

  data object LocationUnavailable : PlacesSearchResult

  data class ApiError(val reason: String) : PlacesSearchResult
}

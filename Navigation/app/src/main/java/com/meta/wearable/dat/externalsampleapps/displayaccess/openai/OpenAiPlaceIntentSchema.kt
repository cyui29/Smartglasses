package com.meta.wearable.dat.externalsampleapps.displayaccess.openai

private val allowedTextPattern =
    Regex("""^[\p{L}\p{N}\s\-'&/.,()#+:]+$""")

internal object OpenAiPlaceIntentSchema {
  const val schemaName: String = "place_intent"

  val responseSchema: Map<String, Any?> =
      mapOf(
          "type" to "object",
          "properties" to
              mapOf(
                  "searchText" to
                      mapOf(
                          "type" to "string",
                          "minLength" to 0,
                          "maxLength" to 120,
                      ),
                  "placeType" to
                      mapOf(
                          "anyOf" to
                              listOf(
                                  mapOf("type" to "string", "maxLength" to 60),
                                  mapOf("type" to "null"),
                              ),
                      ),
                  "localityHint" to
                      mapOf(
                          "anyOf" to
                              listOf(
                                  mapOf("type" to "string", "maxLength" to 60),
                                  mapOf("type" to "null"),
                              ),
                      ),
                  "qualifiers" to
                      mapOf(
                          "type" to "array",
                          "maxItems" to 8,
                          "items" to
                              mapOf(
                                  "type" to "string",
                                  "maxLength" to 40,
                              ),
                      ),
                  "needsClarification" to mapOf("type" to "boolean"),
              ),
          "required" to
              listOf(
                  "searchText",
                  "placeType",
                  "localityHint",
                  "qualifiers",
                  "needsClarification",
              ),
          "additionalProperties" to false,
      )

  fun validationError(payload: OpenAiPlaceIntentPayload): String? {
    val searchText = payload.searchText.trim()
    val placeType = payload.placeType?.trim().orEmpty()
    val localityHint = payload.localityHint?.trim().orEmpty()
    val qualifiers = payload.qualifiers.map(String::trim)

    if (!payload.needsClarification && searchText.isBlank()) {
      return "searchText is required when clarification is not needed"
    }
    if (searchText.length > 120) return "searchText exceeds 120 characters"
    if (searchText.isNotBlank() && !allowedTextPattern.matches(searchText)) {
      return "searchText contains unsupported characters"
    }
    if (placeType.length > 60) return "placeType exceeds 60 characters"
    if (placeType.isNotBlank() && !allowedTextPattern.matches(placeType)) {
      return "placeType contains unsupported characters"
    }
    if (localityHint.length > 60) return "localityHint exceeds 60 characters"
    if (localityHint.isNotBlank() && !allowedTextPattern.matches(localityHint)) {
      return "localityHint contains unsupported characters"
    }
    if (qualifiers.size > 8) return "qualifiers exceed 8 items"
    qualifiers.forEach { qualifier ->
      if (qualifier.length > 40) return "qualifier exceeds 40 characters"
      if (qualifier.isNotBlank() && !allowedTextPattern.matches(qualifier)) {
        return "qualifier contains unsupported characters"
      }
    }
    return null
  }
}

package no.niva.cvpartner.nva.model.Nva

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
data class NvaSearchResponse(
  val id: String?,
  val totalHits: Int?,
  val hits: List<NvaResult>?,
  val nextResults: String?,
  val previousResults: String?,
)

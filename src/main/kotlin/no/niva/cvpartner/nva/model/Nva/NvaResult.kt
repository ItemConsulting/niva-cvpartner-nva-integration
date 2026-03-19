package no.niva.cvpartner.nva.model.Nva

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class NvaResult(
  val id: String?,
  val identifier: String?,
  val type: String?,
  val status: String?,
  val entityDescription: EntityDescription?,
  val publishedDate: String?,
  val additionalIdentifiers: List<AdditionalIdentifier>?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class EntityDescription(
  val mainTitle: String?,
  val language: String?,
  val publicationDate: PublicationDate?,
  val reference: Reference?,
  val contributorsPreview: List<ContributorPreview>?,
  val contributors: List<ContributorPreview>?,
  @JsonProperty("abstract")
  val abstractText: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PublicationDate(
  val year: String?,
  val month: String?,
  val day: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class Reference(
  val doi: String?,
  val publicationInstance: PublicationInstance?,
  val publicationContext: PublicationContext?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PublicationInstance(
  val type: String?,
  val volume: String?,
  val issue: String?,
  val articleNumber: String?,
  val pages: NvaPages?,
  val peerReviewed: Boolean?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class NvaPages(
  val begin: String?,
  val end: String?,
  val numberOfPages: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PublicationContext(
  val type: String?,
  val name: String?,
  val id: String?,
  val series: NvaSeries?,
  val seriesNumber: String?,
  val publisher: NvaPublisher?,
  val isbnList: List<String>?,
  // For Anthology type: contains the parent book's entity description
  val entityDescription: EntityDescription?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class NvaSeries(
  val id: String?,
  val name: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class NvaPublisher(
  val id: String?,
  val name: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ContributorPreview(
  val identity: ContributorIdentity?,
  val role: ContributorRole?,
  val sequence: Int?,
  val affiliations: List<ContributorAffiliation>?,
  val correspondingAuthor: Boolean?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ContributorIdentity(
  val id: String?,
  val name: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ContributorRole(
  val type: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ContributorAffiliation(
  val id: String?,
  val type: String?,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class AdditionalIdentifier(
  val sourceName: String?,
  val type: String?,
  val value: String?,
)

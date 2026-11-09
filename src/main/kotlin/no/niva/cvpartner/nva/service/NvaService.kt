package no.niva.cvpartner.nva.service

import Env
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.github.kittinunf.fuel.Fuel
import com.github.kittinunf.fuel.jackson.responseObject
import getLogger
import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.NvaSearchResponse
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.model.Publication.Article
import no.niva.cvpartner.nva.model.Publication.Book
import no.niva.cvpartner.nva.model.Publication.Chapter
import no.niva.cvpartner.nva.model.Publication.Publication
import no.niva.cvpartner.nva.model.Publication.Report
import no.niva.cvpartner.nva.model.Publication.getCategoryTypeOrNull
import no.niva.cvpartner.nva.model.Publication.getPublicationTypeGroups
import no.niva.cvpartner.nva.model.Publication.isArticleType
import no.niva.cvpartner.nva.model.Publication.isBookType
import no.niva.cvpartner.nva.model.Publication.isChapterType
import no.niva.cvpartner.nva.model.Publication.isReportType

object NvaService {
  private val NVA_BASE_URL = System.getenv("NVA_BASE_URL") ?: "https://api.nva.unit.no"
  private val NVA_SEARCH_URL = "$NVA_BASE_URL/search/resources"
  private val NVA_PUBLICATION_URL = "$NVA_BASE_URL/publication"

  private val logger = getLogger()
  private val mapper = jacksonObjectMapper()
    .registerKotlinModule()
    .registerModule(JavaTimeModule())
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

  /**
   * Get all publications for a contributor, fetching per publication type group
   * (like the original Cristin integration fetched per category).
   * Fetches up to 20 per type group to ensure balanced coverage.
   */
  fun getPublications(nvaPersonId: String): List<Publication> {
    logger.info { "Getting NVA results for person: $nvaPersonId" }

    val allPublications = mutableListOf<Publication>()

    for ((groupName, nvaTypes) in getPublicationTypeGroups()) {
      val typeFilter = nvaTypes.joinToString(",")
      val parameters = listOf(
        Pair("contributor", nvaPersonId),
        Pair("unit", Env.getNvaInstitution()),
        Pair("categoryShould", typeFilter),
        Pair("sort", "publicationDate"),
        Pair("order", "desc"),
        Pair("size", "20"),
      )

      val (_, _, result) = Fuel.get(NVA_SEARCH_URL, parameters)
        .header("Accept", "application/json")
        .responseObject<NvaSearchResponse>(mapper)

      result.fold(
        success = { response ->
          val hits = response.hits ?: emptyList()
          logger.info { "Found ${hits.size} $groupName results from NVA for $nvaPersonId" }
          allPublications.addAll(hits.mapNotNull { convertToPublication(it) })
        },
        failure = { error ->
          logger.severe { "NVA search for $groupName failed: ${error.message}" }
        },
      )
    }

    logger.info { "Total ${allPublications.size} publications from NVA for $nvaPersonId" }
    return allPublications
  }

  /**
   * Get a single publication by its NVA identifier (UUID).
   */
  fun getPublication(nvaId: String): Publication? {
    logger.info { "Getting single NVA publication: $nvaId" }

    val url = "$NVA_PUBLICATION_URL/$nvaId"
    val (_, _, result) = Fuel.get(url)
      .header("Accept", "application/json")
      .responseObject<NvaResult>(mapper)

    return result.fold(
      success = { convertToPublication(it) },
      failure = { error ->
        logger.severe { "Failed to get NVA publication $nvaId: ${error.message}" }
        null
      },
    )
  }

  private fun convertToPublication(result: NvaResult): Publication? {
    val instanceType = result.entityDescription?.reference?.publicationInstance?.type
    val category = getCategoryTypeOrNull(instanceType)

    if (category == null) {
      logger.info { "Skipping NVA result ${result.identifier}: unknown type '$instanceType'" }
      return null
    }

    val contributors = extractContributors(result)

    return when {
      isArticleType(category) -> Article(result, category, contributors)
      isBookType(category) -> Book(result, category, contributors)
      isChapterType(category) -> {
        val bookContext = extractChapterBookContext(result)
        Chapter(result, category, contributors, bookContext.first, bookContext.second)
      }
      isReportType(category) -> Report(result, category, contributors)
      else -> null
    }
  }

  private fun extractContributors(result: NvaResult): List<Person> {
    val previews = result.entityDescription?.contributorsPreview ?: return emptyList()
    return previews.mapNotNull { Person.fromNvaContributor(it) }
  }

  /**
   * Extract parent book data from the chapter's publicationContext.
   * NVA chapters have an Anthology-type publicationContext with an inline entityDescription
   * containing the parent book's title, contributors, publisher, and DOI.
   */
  private fun extractChapterBookContext(result: NvaResult): Pair<NvaResult?, List<Person>> {
    val pubContext = result.entityDescription?.reference?.publicationContext ?: return Pair(null, emptyList())

    // The publicationContext for chapters contains an entityDescription with the book info
    val bookEntityDesc = pubContext.entityDescription ?: return Pair(null, emptyList())

    // Build a synthetic NvaResult for the book so Chapter's constructor can extract fields
    val bookResult = NvaResult(
      id = pubContext.id,
      identifier = null,
      type = pubContext.type,
      status = null,
      entityDescription = bookEntityDesc,
      publishedDate = null,
      additionalIdentifiers = null,
    )

    // Extract book contributors (editors/authors)
    val bookContributors = (bookEntityDesc.contributors ?: bookEntityDesc.contributorsPreview ?: emptyList())
      .mapNotNull { Person.fromNvaContributor(it) }

    return Pair(bookResult, bookContributors)
  }
}

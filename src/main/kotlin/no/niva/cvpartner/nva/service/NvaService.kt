package no.niva.cvpartner.nva.service

import Env
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.github.kittinunf.fuel.Fuel
import com.github.kittinunf.fuel.jackson.responseObject
import getLogger
import no.niva.cvpartner.nva.model.Nva.EntityDescription
import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.NvaSearchResponse
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.model.Nva.PersonRole
import no.niva.cvpartner.nva.model.NvaError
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
  private val USER_AGENT = userAgent(Env.getNvaContactEmail())

  private val logger = getLogger()
  internal val mapper = jacksonObjectMapper()
    .registerKotlinModule()
    .registerModule(JavaTimeModule())
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

  /**
   * Get all publications for a contributor, fetching per publication type group
   * (like the original Cristin integration fetched per category).
   * Fetches up to 20 per type group to ensure balanced coverage.
   *
   * Throws [NvaError] if any search fails, so the caller can skip the user
   * instead of treating the missing publications as removed.
   */
  fun getPublications(nvaPersonId: String): List<Publication> {
    logger.info { "Getting NVA results for person: $nvaPersonId" }

    val allPublications = getPublicationTypeGroups().flatMap { (groupName, nvaTypes) ->
      val parameters = listOf(
        Pair("contributor", nvaPersonId),
        Pair("category_should", nvaTypes.joinToString(",")),
        Pair("sort", "publication_date:desc"),
        Pair("size", "20"),
      )

      val hits = search(parameters, "NVA search for $groupName failed for $nvaPersonId")
      logger.info { "Found ${hits.size} $groupName results from NVA for $nvaPersonId" }
      hits.mapNotNull { convertToPublication(it) }
    }

    logger.info { "Total ${allPublications.size} publications from NVA for $nvaPersonId" }
    return allPublications
  }

  /**
   * Get a single publication by its NVA identifier.
   *
   * Uses the search API rather than `/publication/{id}`, because only search results
   * include the contributors and the journal or book details the citations need.
   * Returns null if NVA has no such publication, and throws [NvaError] if the request fails.
   */
  fun getPublication(nvaId: String): Publication? {
    logger.info { "Getting single NVA publication: $nvaId" }

    val hits = search(listOf(Pair("id", nvaId)), "Failed to get NVA publication $nvaId")
    val result = hits.find { it.identifier == nvaId }
    if (result == null) logger.warning { "NVA publication $nvaId was not found" }

    return result?.let { convertToPublication(it) }
  }

  private fun search(parameters: List<Pair<String, String>>, errorMessage: String): List<NvaResult> {
    val (_, _, result) = Fuel.get(NVA_SEARCH_URL, parameters)
      .header("Accept", "application/json")
      .header("User-Agent", USER_AGENT)
      .responseObject<NvaSearchResponse>(mapper)

    return result.fold(
      success = { it.hits ?: emptyList() },
      failure = { error ->
        logger.severe { "$errorMessage: ${error.message}" }
        throw NvaError(error, errorMessage)
      },
    )
  }

  /** Sikt's API README asks every client to identify itself with a contact email in the User-Agent. */
  internal fun userAgent(contactEmail: String?) = if (contactEmail == null) {
    "niva-cvpartner-nva-integration"
  } else {
    "niva-cvpartner-nva-integration ($contactEmail)"
  }

  internal fun convertToPublication(result: NvaResult): Publication? {
    val instanceType = result.entityDescription?.reference?.publicationInstance?.type
    val category = getCategoryTypeOrNull(instanceType)

    if (category == null) {
      logger.info { "Skipping NVA result ${result.identifier}: unknown type '$instanceType'" }
      return null
    }

    val contributors = extractContributors(result.entityDescription)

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

  /**
   * `contributorsPreview` is cut off at 10 people, so prefer the full `contributors` list,
   * in author order.
   */
  private fun extractContributors(entityDescription: EntityDescription?): List<Person> {
    val contributors = entityDescription?.contributors ?: entityDescription?.contributorsPreview ?: return emptyList()
    return contributors
      .sortedBy { it.sequence ?: Int.MAX_VALUE }
      .mapNotNull { Person.fromNvaContributor(it) }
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

    // The embedded book contributors have no role. The people listed for an anthology are its editors.
    val isAnthology = bookEntityDesc.reference?.publicationInstance?.type == ANTHOLOGY_TYPE
    val bookContributors = extractContributors(bookEntityDesc)
      .map { if (isAnthology && it.role == null) it.copy(role = PersonRole.EDITOR) else it }

    return Pair(bookResult, bookContributors)
  }

  private const val ANTHOLOGY_TYPE = "BookAnthology"
}

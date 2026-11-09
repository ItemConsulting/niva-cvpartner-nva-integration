package no.niva.cvpartner.nva.model.Publication

import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.utils.Utils
import java.time.LocalDateTime

data class Report(
  override val category: CategoryType,
  override val id: String,
  override val title: String?,
  override val contributors: List<Person>,
  override val publishYear: String,
  override val publisher: String?,
  override val created: LocalDateTime?,
  val series: String?,
  val reportNumber: String?,
  val urls: List<String>?,
) : Publication {

  constructor(result: NvaResult, category: CategoryType, contributors: List<Person>) : this(
    category,
    result.identifier ?: "",
    result.entityDescription?.mainTitle?.let { Utils.trimString(it) },
    contributors,
    result.entityDescription?.publicationDate?.year ?: "",
    result.entityDescription?.reference?.publicationContext?.publisher?.name
      ?: result.entityDescription?.reference?.publicationContext?.name,
    Utils.parseDate(result.publishedDate),
    result.entityDescription?.reference?.publicationContext?.series?.name,
    result.entityDescription?.reference?.publicationContext?.seriesNumber,
    extractArchiveUrls(result),
  )

  override fun toString(): String {
    val data = listOfNotNull(
      Person.formatPersons(contributors),
      "($publishYear)",
      getTitleOrDefault(),
      formatSeries(),
      publisher,
    ).joinToString(". ", postfix = ".") { it.trim().removeSuffix(".") }

    val urlsCombined = urls?.joinToString(separator = " ")
    return if (urlsCombined != null) "$data $urlsCombined" else data
  }

  override fun getCvPartnerTitle(): String = "Rapport: ${getTitleOrDefault()}"

  private fun getTitleOrDefault() = title ?: Utils.defaultTitleText()

  private fun formatSeries() = if (series != null && reportNumber != null) "($series $reportNumber)" else null

  companion object {
    private const val NIVA_ARCHIVE_SOURCE = "brage@niva"

    private fun extractArchiveUrls(result: NvaResult): List<String>? {
      // Prefer one HandleIdentifier URL (archive links like hdl.handle.net). Reports archived
      // by several institutions have one handle each, so prefer NIVA's own archive.
      val handles = result.additionalIdentifiers
        ?.filter { it.type == "HandleIdentifier" && it.value != null }
        ?: emptyList()
      val handle = handles.find { it.sourceName == NIVA_ARCHIVE_SOURCE } ?: handles.firstOrNull()

      if (handle != null) return listOf(handle.value!!)

      // Fall back to NVA publication URL
      return result.id?.let { listOf(it) }
    }
  }
}

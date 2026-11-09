package no.niva.cvpartner.nva.model.Publication

import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.utils.Utils
import java.time.LocalDateTime

data class Article(
  override val category: CategoryType,
  override val id: String,
  override val title: String?,
  override val contributors: List<Person>,
  override val publishYear: String,
  override val publisher: String?,
  override val created: LocalDateTime?,
  val articleNumber: String?,
  val volume: String?,
  val doi: String?,
  val issue: String?,
  val pagesFrom: String?,
  val pagesTo: String?,
  val pagesCount: String?,
) : Publication {

  constructor(result: NvaResult, category: CategoryType, contributors: List<Person>) : this(
    category,
    result.identifier ?: "",
    result.entityDescription?.mainTitle?.let { Utils.trimString(it) },
    contributors,
    result.entityDescription?.publicationDate?.year ?: "",
    result.entityDescription?.reference?.publicationContext?.name,
    Utils.parseDate(result.publishedDate),
    result.entityDescription?.reference?.publicationInstance?.articleNumber,
    result.entityDescription?.reference?.publicationInstance?.volume,
    result.entityDescription?.reference?.doi,
    result.entityDescription?.reference?.publicationInstance?.issue,
    result.entityDescription?.reference?.publicationInstance?.pages?.begin,
    result.entityDescription?.reference?.publicationInstance?.pages?.end,
    result.entityDescription?.reference?.publicationInstance?.pages?.numberOfPages,
  )

  override fun toString(): String {
    val data = listOfNotNull(
      Person.formatPersons(contributors),
      "($publishYear)",
      getTitleOrDefault(),
      formatPublisher(),
    ).joinToString(". ", postfix = ".") { it.trim().removeSuffix(".") }

    return if (doi != null) "$data $doi" else data
  }

  override fun getCvPartnerTitle(): String = "Artikkel: ${getTitleOrDefault()}"

  private fun getTitleOrDefault() = title ?: Utils.defaultTitleText()

  private fun formatPublisher() = listOfNotNull(
    publisher,
    formatVolume(),
    formatNumbers(),
  ).joinToString(separator = ", ")

  private fun formatVolume() = if (issue != null && volume != null) "$volume($issue)" else volume

  private fun formatNumbers(): String? {
    if (articleNumber != null) {
      return "Article $articleNumber"
    } else if (pagesFrom != null && pagesTo != null) {
      return "$pagesFrom-$pagesTo"
    } else {
      return if (issue != null || volume != null) return pagesCount else null
    }
  }
}

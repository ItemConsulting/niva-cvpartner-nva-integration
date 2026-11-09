package no.niva.cvpartner.nva.model.Publication

import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.model.Nva.PersonRole
import no.niva.cvpartner.nva.utils.Utils
import java.time.LocalDateTime

data class Chapter(
  override val category: CategoryType,
  override val id: String,
  override val title: String?,
  override val contributors: List<Person>,
  override val publishYear: String,
  override val publisher: String?,
  override val created: LocalDateTime?,
  val bookEditors: List<Person>,
  val bookAuthors: List<Person>,
  val titleBook: String?,
  val pagesFrom: String?,
  val pagesTo: String?,
  val doi: String?,
) : Publication {

  constructor(
    result: NvaResult,
    category: CategoryType,
    chapterContributors: List<Person>,
    bookResult: NvaResult?,
    bookContributors: List<Person>,
  ) : this(
    category,
    result.identifier ?: "",
    result.entityDescription?.mainTitle?.let { Utils.trimString(it) },
    chapterContributors.filter { it.role == PersonRole.AUTHOR || it.role == null },
    result.entityDescription?.publicationDate?.year ?: "",
    bookResult?.entityDescription?.reference?.publicationContext?.publisher?.name
      ?: bookResult?.entityDescription?.reference?.publicationContext?.name,
    Utils.parseDate(result.publishedDate),
    bookContributors.filter { it.role == PersonRole.EDITOR || it.role == PersonRole.EDITORIALBOARD },
    bookContributors.filter { it.role == PersonRole.AUTHOR || it.role == null },
    bookResult?.entityDescription?.mainTitle?.let { Utils.trimString(it) },
    result.entityDescription?.reference?.publicationInstance?.pages?.begin,
    result.entityDescription?.reference?.publicationInstance?.pages?.end,
    bookResult?.entityDescription?.reference?.doi,
  )

  override fun toString(): String {
    val data = listOfNotNull(
      Person.formatPersons(contributors),
      "($publishYear)",
      title,
      formatBook(),
      publisher,
    ).joinToString(". ", postfix = ".") { it.trim().removeSuffix(".") }

    return if (doi != null) "$data $doi" else data
  }

  override fun getCvPartnerTitle(): String = "Bokkapittel: ${getTitleOrDefault()}"

  private fun getTitleOrDefault() = title ?: Utils.defaultTitleText()

  private fun formatBook(): String {
    val bookNames = Person.formatPersons(bookEditors, true) ?: Person.formatPersons(bookAuthors, true)
    val chapterPages = if (pagesFrom != null && pagesTo != null) "(pp. $pagesFrom-$pagesTo)" else null
    val titleAndPages = listOfNotNull(titleBook ?: Utils.defaultTitleText(), chapterPages).joinToString(" ")

    val namesSuffix = when (bookEditors.size) {
      0 -> ""
      1 -> " (Ed.)"
      else -> " (Eds.)"
    }

    return listOfNotNull(
      bookNames?.let { "${it}$namesSuffix" },
      titleAndPages,
    ).joinToString(separator = ", ", prefix = "In ") { it.trim().removeSuffix(".") }
  }
}

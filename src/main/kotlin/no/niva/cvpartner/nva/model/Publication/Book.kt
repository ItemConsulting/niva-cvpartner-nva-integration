package no.niva.cvpartner.nva.model.Publication

import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.model.Nva.PersonRole
import no.niva.cvpartner.nva.utils.Utils
import java.time.LocalDateTime

data class Book(
  override val category: CategoryType,
  override val id: String,
  override val title: String?,
  override val contributors: List<Person>,
  override val publishYear: String,
  override val publisher: String?,
  override val created: LocalDateTime?,
  val doi: String?,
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
    result.entityDescription?.reference?.doi,
  )

  override fun toString(): String {
    val data = listOfNotNull(
      formatContributors(contributors),
      "($publishYear)",
      getTitleOrDefault(),
      publisher,
    ).joinToString(". ", postfix = ".") { it.trim().removeSuffix(".") }

    return if (doi != null) "$data $doi" else data
  }

  override fun getCvPartnerTitle(): String = "Bok: ${getTitleOrDefault()}"

  private fun formatContributors(contributors: List<Person>): String? {
    val editorTypesCount = contributors.count { it.role == PersonRole.EDITOR || it.role == PersonRole.EDITORIALBOARD }

    return when (editorTypesCount) {
      0 -> Person.formatPersons(contributors)
      1 -> "${Person.formatPersons(contributors)} (Ed.)"
      else -> "${Person.formatPersons(contributors)} (Eds.)"
    }
  }

  private fun getTitleOrDefault() = title ?: Utils.defaultTitleText()
}

package no.niva.cvpartner.nva.model.Nva

import kotlin.math.min

data class Person(val firstName: String, val lastName: String, val role: PersonRole?) {

  override fun toString(): String {
    val firstAndMiddles = firstNamesInitials()
    return "$lastName, $firstAndMiddles"
  }

  fun stringify(reversed: Boolean = false): String {
    return if (reversed) this.toStringReversed() else this.toString()
  }

  private fun firstNamesInitials() = firstName
    .trim()
    .split(" ")
    .joinToString(separator = " ") { "${it.trim().take(1)}." }

  private fun toStringReversed() = "${firstNamesInitials()} $lastName"

  companion object {
    fun formatPersons(persons: List<Person>, reversNames: Boolean = false): String? {

      return when (val numberOfPersons = persons.size) {
        0 -> null
        1 -> persons.first().stringify(reversNames)
        else -> formatManyPersons(persons, numberOfPersons, reversNames)
      }
    }

    private fun formatManyPersons(persons: List<Person>, numberOfPersons: Int, reversNames: Boolean): String {
      val maxNumFirst = min(numberOfPersons - 1, 19)
      val firstPersons = persons.take(maxNumFirst).joinToString(separator = ", ") { it.stringify(reversNames) }
      val lastPerson = persons.last().stringify(reversNames)
      return when {
        numberOfPersons > 20 -> "$firstPersons ... $lastPerson"
        else -> "$firstPersons & $lastPerson"
      }
    }

    /**
     * Parse an NVA contributor into a Person.
     * NVA provides first_name and last_name separately when available via the person API,
     * but in search results only provides a single "name" string.
     */
    fun fromNvaContributor(contributor: ContributorPreview): Person? {
      val name = contributor.identity?.name ?: return null
      val parts = name.trim().split(" ")
      if (parts.size < 2) return Person(name, "", roleFromNva(contributor.role?.type))

      // Use only the last word as surname - this matches the original Cristin behavior
      // where first_name and surname were separate fields
      val firstName = parts.dropLast(1).joinToString(" ")
      val lastName = parts.last()
      return Person(firstName, lastName, roleFromNva(contributor.role?.type))
    }

    private fun roleFromNva(roleType: String?): PersonRole? = when (roleType) {
      "Creator" -> PersonRole.AUTHOR
      "Editor" -> PersonRole.EDITOR
      "EditorialBoardMember" -> PersonRole.EDITORIALBOARD
      else -> null
    }
  }
}

enum class PersonRole {
  AUTHOR,
  EDITOR,
  EDITORIALBOARD;
}

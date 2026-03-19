package no.niva.cvpartner.nva.model.Publication

import no.niva.cvpartner.nva.model.Nva.Person
import java.time.LocalDateTime

sealed interface Publication {
  val category: CategoryType
  val id: String
  val title: String?
  val contributors: List<Person>
  val publishYear: String
  val publisher: String?
  val created: LocalDateTime?
  fun getCvPartnerTitle(): String
}

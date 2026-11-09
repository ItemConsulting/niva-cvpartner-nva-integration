package no.niva.cvpartner.nva.model

import no.niva.cvpartner.nva.model.CVPartner.Blog
import no.niva.cvpartner.nva.model.Publication.Publication

data class GroupedByAction(
  val forDeleting: List<Blog>,
  val forUpdating: List<Pair<Blog, Publication>>,
  val forCreating: List<Publication>,
)

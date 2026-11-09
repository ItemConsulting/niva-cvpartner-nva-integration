package no.niva.cvpartner.nva.model.CVPartner

import no.niva.cvpartner.nva.model.Publication.Publication

data class Blog(
  val _id: String?,
  val external_unique_id: String?,
  val long_description: Map<String, String>?,
  val name: Map<String, String>?,
  val order: Int?,
  val starred: Boolean?,
  val disabled: Boolean?,
) {
  constructor(publication: Publication, blogId: String? = null, order: Int? = null, starred: Boolean? = null, disabled: Boolean? = null) : this(
    blogId,
    publication.id,
    mapOf("no" to publication.toString(), "int" to publication.toString()),
    mapOf("no" to publication.getCvPartnerTitle(), "int" to publication.getCvPartnerTitle()),
    order,
    starred,
    disabled,
  )
}

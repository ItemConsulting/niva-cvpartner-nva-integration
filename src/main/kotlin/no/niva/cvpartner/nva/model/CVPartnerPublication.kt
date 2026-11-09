package no.niva.cvpartner.nva.model

import no.niva.cvpartner.nva.model.CVPartner.Blog
import no.niva.cvpartner.nva.model.Publication.Publication

data class CVPartnerPublication(val blog: Blog) {
  constructor(publication: Publication, blogId: String? = null, order: Int? = null, stared: Boolean? = null, disabled: Boolean? = null) : this(
    Blog(publication, blogId, order, stared, disabled),
  )
}

package no.niva.cvpartner.nva.model.CVPartner

import Env

data class CV(
  val blogs: List<Blog>?,
  val custom_tags: List<CustomTag>?,
) {
  fun getNvaId(): String? {
    val tagId = Env.getTagIdForNva()
    return custom_tags?.find { it.custom_tag_category_id == tagId }?.values?.get("no")
  }
}

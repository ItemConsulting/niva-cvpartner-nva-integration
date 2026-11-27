package no.niva.cvpartner.nva.service

import Env
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.github.kittinunf.fuel.Fuel
import com.github.kittinunf.fuel.core.FuelError
import com.github.kittinunf.fuel.core.Headers
import com.github.kittinunf.fuel.core.Parameters
import com.github.kittinunf.fuel.core.Request
import com.github.kittinunf.fuel.core.extensions.jsonBody
import com.github.kittinunf.fuel.jackson.responseObject
import getLogger
import no.niva.cvpartner.nva.model.CVPartner.Blog
import no.niva.cvpartner.nva.model.CVPartner.CV
import no.niva.cvpartner.nva.model.CVPartner.User
import no.niva.cvpartner.nva.model.CVPartnerPublication
import no.niva.cvpartner.nva.model.Publication.Publication
import no.niva.cvpartner.nva.utils.Utils

object CVService {

  private val logger = getLogger()
  private val TOKEN = Env.getCVPartnerToken()

  private val CVPARTNER_URL = Env.getCVPartnerUrl()
  private val CVPARTNER_URL_V1 = "$CVPARTNER_URL/api/v1"
  private val CVPARTNER_URL_V3 = "$CVPARTNER_URL/api/v3"

  /**
   * Minimum time between Flowcase requests: 400 ms is at most 150 a minute, half of Flowcase's documented
   * limit of 300 a minute per API key (docs.flowcase.com/rate-limits), which leaves room for other clients
   * on the same key. Every request is built through the private builders below, which wait first.
   */
  internal var minRequestIntervalMs = 400L
  private var lastRequestAt = 0L

  @Synchronized
  private fun throttle() {
    val wait = lastRequestAt + minRequestIntervalMs - System.currentTimeMillis()
    if (wait > 0) Thread.sleep(wait)
    lastRequestAt = System.currentTimeMillis()
  }

  /** Returned instead of a response by the write functions in a dry run, so they count as planned, not failed. */
  const val DRY_RUN_RESULT = "dry-run"

  fun getUsers(offset: Int? = 0): List<User> {
    val (_, _, result) = getCvPartner("$CVPARTNER_URL_V1/users", listOf(Pair("offset", offset))).responseObject<List<User>>()

    return result.fold(
      success = { it },
      failure = { logError(it, "GetUser failed with error: ${it.message}") ?: emptyList() },
    )
  }

  fun getUserCV(user: User): CV? {
    val (_, _, result) = getCvPartner("$CVPARTNER_URL_V3/cvs/${user.id}/${user.default_cv_id}").responseObject<CV>()

    return result.fold(
      success = { it },
      failure = { logError(it, "GetUserCV failed with error: ${it.message}") },
    )
  }

  fun postPublications(userId: String, cvId: String, post: CVPartnerPublication): String? {
    if (Env.isDryRun()) {
      logger.info { "DRY RUN: would create in CV $cvId: ${describe(post)}" }
      return DRY_RUN_RESULT
    }
    val (_, _, result) = postCvPartner("$CVPARTNER_URL_V3/cvs/$userId/$cvId/blogs", post).responseString()

    return result.fold(
      success = { it },
      failure = { logError(it, "postPublications failed with error: ${it.message}") },
    )
  }

  fun updatePublication(userId: String, cvId: String, request: CVPartnerPublication): String? {
    val blogId = request.blog._id
    if (Env.isDryRun()) {
      logger.info { "DRY RUN: would update blog $blogId in CV $cvId: ${describe(request)}" }
      return DRY_RUN_RESULT
    }
    val (_, _, result) = putCvPartner("$CVPARTNER_URL_V3/cvs/$userId/$cvId/blogs/$blogId", request).responseString()

    return result.fold(
      success = { it },
      failure = { logError(it, "updatePublication failed with error: ${it.message}") },
    )
  }

  fun deletePublication(userId: String, cvId: String, blogId: String): String? {
    if (Env.isDryRun()) {
      logger.info { "DRY RUN: would delete blog $blogId in CV $cvId" }
      return DRY_RUN_RESULT
    }
    val (_, _, result) = deleteCvPartner("$CVPARTNER_URL_V3/cvs/$userId/$cvId/blogs/$blogId").responseString()

    return result.fold(
      success = { it },
      failure = { logError(it, "deletePublication failed with error: ${it.message}") },
    )
  }

  fun shouldBeDisabled(publication: Publication, blog: Blog? = null): Boolean = if (blog == null && publication.title == null) {
    true
  } else if (blog != null && hasRegainedTitle(blog, publication)) {
    false
  } else {
    blog?.disabled ?: false
  }

  private fun getCvPartner(path: String, parameters: Parameters? = null): Request {
    throttle()
    return Fuel.get(path, parameters)
      .header(Headers.AUTHORIZATION, listOf("Token token=$TOKEN"))
      .header(Headers.CONTENT_TYPE, listOf("application/json"))
  }

  // Second guard: even if a write function skipped its dry-run check, no write request can be built.
  private fun checkNotDryRun() = check(!Env.isDryRun()) { "Refusing to write to CVPartner in a dry run" }

  private fun postCvPartner(path: String, post: CVPartnerPublication, parameters: Parameters? = null): Request {
    checkNotDryRun()
    throttle()
    val mapper = jacksonObjectMapper()
    val json = mapper.writeValueAsString(post)

    return Fuel.post(path, parameters)
      .header(Headers.AUTHORIZATION, listOf("Token token=$TOKEN"))
      .header(Headers.CONTENT_TYPE, listOf("application/json"))
      .jsonBody(json)
  }

  private fun putCvPartner(path: String, request: CVPartnerPublication, parameters: Parameters? = null): Request {
    checkNotDryRun()
    throttle()
    val mapper = jacksonObjectMapper()
    val json = mapper.writeValueAsString(request)

    return Fuel.put(path, parameters)
      .header(Headers.AUTHORIZATION, listOf("Token token=$TOKEN"))
      .header(Headers.CONTENT_TYPE, listOf("application/json"))
      .jsonBody(json)
  }

  private fun deleteCvPartner(path: String, parameters: Parameters? = null): Request {
    checkNotDryRun()
    throttle()
    return Fuel.delete(path, parameters)
      .header(Headers.AUTHORIZATION, listOf("Token token=$TOKEN"))
      .header(Headers.CONTENT_TYPE, listOf("application/json"))
  }

  private fun describe(publication: CVPartnerPublication): String {
    val blog = publication.blog
    return "NVA ${blog.external_unique_id}, disabled=${blog.disabled}: ${blog.long_description?.get("no")}"
  }

  private fun <T> logError(error: FuelError, message: String): T? {
    logger.severe { message }
    return null
  }

  private fun hasRegainedTitle(blog: Blog, publication: Publication) = hasDefaultTitle(blog) && publication.title != null

  private fun hasDefaultTitle(blog: Blog): Boolean {
    val title = blog.name?.get("no")
    val splitted = title?.split(':', limit = 2)
    val titleText = splitted?.getOrNull(1)?.trimIndent()

    return if (titleText == null) false else titleText.trim() == Utils.defaultTitleText()
  }
}

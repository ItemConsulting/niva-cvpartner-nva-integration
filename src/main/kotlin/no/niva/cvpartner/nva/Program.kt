package no.niva.cvpartner.nva

import Env
import getLogger
import no.niva.cvpartner.nva.model.CVPartner.Blog
import no.niva.cvpartner.nva.model.CVPartner.User
import no.niva.cvpartner.nva.model.CVPartnerAction
import no.niva.cvpartner.nva.model.CVPartnerNoAction
import no.niva.cvpartner.nva.model.CVPartnerPublication
import no.niva.cvpartner.nva.model.CVPartnerResult
import no.niva.cvpartner.nva.model.CVPartnerSkipped
import no.niva.cvpartner.nva.model.CVUser
import no.niva.cvpartner.nva.model.GroupedByAction
import no.niva.cvpartner.nva.model.NvaError
import no.niva.cvpartner.nva.model.Publication.Publication
import no.niva.cvpartner.nva.service.CVService
import no.niva.cvpartner.nva.service.NvaService

private val logger = getLogger()

/*
  Main program
  Getting cvs for all users
  Then it will update each user by getting all publications from NVA

  NAME INFORMATION:
  Publications stored in CVPartner is called Blog
  Publications from NVA is called Publication
  So whenever you see Blog -> its CVPartner
*/
fun runProgram(users: List<User>): List<CVPartnerResult> {
  logger.info { "Running program" }

  logger.info { "Found ${users.size} users in CVPartner" }
  val allowlist = Env.getUserAllowlist()
  val selectedUsers = selectCvUsers(users, allowlist) { user -> CVService.getUserCV(user)?.let { cv -> CVUser(user, cv) } }

  if (allowlist.isEmpty()) {
    logger.info { "Found ${selectedUsers.size} users with CV's in CVPartner" }
  } else {
    logger.info { "Allowlist: running for ${selectedUsers.size} of ${allowlist.size} listed users (NVA person IDs: ${allowlist.joinToString()})" }
  }

  return selectedUsers.map { runProgramForSingleUser(it) }
}

/**
 * Reads the users' CVs. With an allowlist, keeps only the listed users and stops reading
 * once all of them are found. The NVA person ID is only on the CV, so CVs must be read to find them.
 */
fun selectCvUsers(users: List<User>, allowlist: Set<String>, readCv: (User) -> CVUser?): List<CVUser> {
  if (allowlist.isEmpty()) return users.mapNotNull(readCv)

  val found = mutableListOf<CVUser>()
  for (user in users) {
    val cvUser = readCv(user) ?: continue
    if (cvUser.cv.getNvaId() in allowlist) found.add(cvUser)
    if (found.size == allowlist.size) break
  }
  return found
}

/*
  Main function per user

  This function handles a single user.
  Getting the NVA person ID and getting all the data from NVA
  and compare that to the data in CVPartner.

  Then it updates CVPartner with the data from NVA when there are differences
 */
fun runProgramForSingleUser(cvUser: CVUser): CVPartnerResult {
  val userId = cvUser.user.id
  val cvId = cvUser.user.default_cv_id
  val nvaId = cvUser.cv.getNvaId() ?: return CVPartnerNoAction(userId, cvId)

  logger.info { "Starting for user with CVPartnerId: $userId and NVA person ID: $nvaId, working in CV: $cvId" }

  val existingBlogs = cvUser.cv.blogs ?: emptyList()

  val starredBlogs = existingBlogs.filter { it.starred == true }
  val normalBlogs = existingBlogs.filter { it.starred != true }

  logger.info { "User $userId has ${normalBlogs.size} normal blogs in CVPartner" }
  logger.info { "User $userId has ${starredBlogs.size} starred blogs in CVPartner. These will not be deleted." }
  starredBlogs.forEach { logger.info { "Starred blog ${it._id} (external ID ${it.external_unique_id}): ${it.name?.get("no")}" } }
  existingBlogs.filter { it.external_unique_id == null }
    .forEach { logger.info { "Manual blog ${it._id}, never deleted: ${it.name?.get("no")}" } }

  // If NVA fails, change nothing for this user: missing publications would otherwise look removed and be deleted.
  val (allPublications, starredPublications) = try {
    val all = NvaService.getPublications(nvaId)
    val starred = starredBlogs.mapNotNull { it.external_unique_id }.mapNotNull { NvaService.getPublication(it) }
    Pair(all, starred)
  } catch (e: NvaError) {
    logger.severe { "Skipping user $userId (NVA person ID $nvaId): ${e.customMessage}. Nothing was changed in CVPartner." }
    return CVPartnerSkipped(userId, cvId, nvaId, e.customMessage)
  }
  logger.info { "Found ${allPublications.size} normal publications in NVA for $nvaId" }
  logger.info { "Found ${starredPublications.size} starred publications in NVA for $nvaId" }

  val normalPublications = takeTotal20PerPublicationType(allPublications, starredPublications)
  logger.info { "There are ${normalPublications.size} normal publications from NVA that will be handled" }
  logger.info { "There are ${starredPublications.size} starred publications from NVA that will be handled" }

  val (deleteResult, updateResult, createResult) = updatePublicationsInCVPartner(
    userId,
    cvId,
    normalBlogs,
    starredBlogs,
    normalPublications,
    starredPublications,
  )

  return CVPartnerAction(userId, cvId, nvaId, deleteResult.toList(), updateResult.toList(), createResult.toList())
}

fun takeTotal20PerPublicationType(allPublications: List<Publication>, starredPublication: List<Publication>): List<Publication> {
  val starredGroupedAndCounted = starredPublication.groupingBy { it.javaClass }.eachCount()
  val starredIds = starredPublication.map { it.id }

  val allPublicationGrouped = allPublications.groupBy { it.javaClass }

  val allNormalPublications = allPublicationGrouped
    .mapValues { (_, publications) -> publications.filter { !starredIds.contains(it.id) } }
    .mapValues { (_, publications) -> publications.sortedByDescending { it.created }.sortedByDescending { it.publishYear } }
    .mapValues { (key, publications) -> starredGroupedAndCounted[key]?.let { publications.take(20 - it) } ?: publications.take(20) }
    .values
    .flatten()

  return allNormalPublications
    .sortedByDescending { it.created }
    .sortedByDescending { it.publishYear }
}

fun updatePublicationsInCVPartner(
  userId: String,
  cvId: String,
  normalBlogs: List<Blog>,
  starredBlogs: List<Blog>,
  normalPublications: List<Publication>,
  starredPublication: List<Publication>,
): Triple<List<String?>, List<String?>, List<String?>> {
  val (forDeleting, forUpdating, forCreating) = groupByActionInCVPartner(normalPublications, normalBlogs)
  val starredPairedForUpdating = combineBlogAndPublicationForUpdating(
    starredBlogs,
    starredPublication,
    starredPublication.map { it.id }.toSet(),
  )

  val deleteResult = deleteFromCVPartner(userId, cvId, forDeleting)

  val cvPartnerToUpdate = formatUpdateBlogsToCVPartner(forUpdating, starredPairedForUpdating)
  val updateResult = updateInCvPartner(userId, cvId, cvPartnerToUpdate)

  val cvPartnerToCreate = formatCreateBlogsToCVPartner(forCreating)
  val createResult = createInCvPartner(userId, cvId, cvPartnerToCreate)

  return Triple(deleteResult, updateResult, createResult)
}

fun groupByActionInCVPartner(publication: List<Publication>, blogs: List<Blog>): GroupedByAction {
  val publicationIds = publication.map { it.id }.toSet()
  val blogIds = blogs.mapNotNull { it.external_unique_id }.toSet()

  val idsForDeleting = blogIds.subtract(publicationIds)
  val idsForUpdating = blogIds.intersect(publicationIds)
  val idsForCreating = publicationIds.subtract(blogIds)

  val blogsToDelete = blogs.filter { idsForDeleting.contains(it.external_unique_id) }
  val combinedForUpdating = combineBlogAndPublicationForUpdating(blogs, publication, idsForUpdating)
  val publicationToCreate = publication.filter { idsForCreating.contains(it.id) }

  return GroupedByAction(blogsToDelete, combinedForUpdating, publicationToCreate)
}

fun combineBlogAndPublicationForUpdating(blogs: List<Blog>, publications: List<Publication>, idsForUpdating: Set<String>): List<Pair<Blog, Publication>> {
  val blogsForUpdating = blogs.filter { idsForUpdating.contains(it.external_unique_id) }
  val publicationForUpdating = publications.filter { idsForUpdating.contains(it.id) }

  return blogsForUpdating.mapNotNull { blog ->
    publicationForUpdating.find { pub -> pub.id == blog.external_unique_id }?.let { publication ->
      Pair(blog, publication)
    }
  }
}

fun formatUpdateBlogsToCVPartner(
  normalPaired: List<Pair<Blog, Publication>>,
  starredPaired: List<Pair<Blog, Publication>>,
): List<CVPartnerPublication> {
  val normalAndStarredCombinedForUpdating = normalPaired.toSet().union(starredPaired.toSet()).toList()
  val updatedPublications = removeWhenBlogAndPublicationIsIdentical(normalAndStarredCombinedForUpdating)
  logRemovedDueToIdentical(normalAndStarredCombinedForUpdating, updatedPublications)

  val publicationsThatNeedUpdate = removePublicationsWithoutTitle(updatedPublications)
  logRemovedWithoutTitle(updatedPublications, publicationsThatNeedUpdate)

  return publicationsThatNeedUpdate
    .map { (blog, publication) ->
      CVPartnerPublication(
        publication,
        blog._id,
        blog.order,
        blog.starred,
        CVService.shouldBeDisabled(publication, blog),
      )
    }
}

fun formatCreateBlogsToCVPartner(publications: List<Publication>) = publications.mapIndexed { index, publication ->
  CVPartnerPublication(
    publication,
    null,
    index + 1,
    false,
    CVService.shouldBeDisabled(publication),
  )
}

fun removeWhenBlogAndPublicationIsIdentical(combinedBlogPub: List<Pair<Blog, Publication>>): List<Pair<Blog, Publication>> = combinedBlogPub.filter { (blog, pub) -> blog.long_description?.get("no") != pub.toString() }

fun logRemovedDueToIdentical(allCombined: List<Pair<Blog, Publication>>, thoseThatShouldBeUpdated: List<Pair<Blog, Publication>>) {
  allCombined.toSet().subtract(thoseThatShouldBeUpdated.toSet()).toList()
    .forEach { (blog, pub) -> logger.info { "Blog with id: ${blog._id}, and nvaId: ${pub.id} was not updated since it has not changed" } }
}

fun removePublicationsWithoutTitle(combinedBlogPub: List<Pair<Blog, Publication>>): List<Pair<Blog, Publication>> = combinedBlogPub.filter { (_, pub) -> pub.title != null }

fun logRemovedWithoutTitle(allCombined: List<Pair<Blog, Publication>>, thoseThatShouldBeUpdated: List<Pair<Blog, Publication>>) {
  allCombined.toSet().subtract(thoseThatShouldBeUpdated.toSet())
    .forEach { logger.warning { "Missing title for publication with nvaId: ${it.second.id}. No update." } }
}

fun deleteFromCVPartner(userId: String, cvId: String, blogIds: List<Blog>): List<String?> {
  logger.info { "Will delete ${blogIds.size} from CVPartner" }
  return blogIds.map { it._id?.let { id -> CVService.deletePublication(userId, cvId, id) } }
}

fun updateInCvPartner(userId: String, cvId: String, cvPartnerPub: List<CVPartnerPublication>): List<String?> {
  logger.info { "Will update ${cvPartnerPub.size} in CVPartner" }
  return cvPartnerPub.map { CVService.updatePublication(userId, cvId, it) }
}

fun createInCvPartner(userId: String, cvId: String, cvPartnerPub: List<CVPartnerPublication>): List<String?> {
  logger.info { "Will create ${cvPartnerPub.size} in CVPartner" }
  return cvPartnerPub.map { CVService.postPublications(userId, cvId, it) }
}

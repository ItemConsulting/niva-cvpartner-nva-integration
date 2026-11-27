import java.util.logging.Logger

private var logger: Logger = Logger.getAnonymousLogger()
fun setLogger(applicationLogger: Logger) {
  logger = applicationLogger
}
fun getLogger() = logger

object Env {

  private val token = System.getenv("cvtoken") ?: throw Error("The 'cvtoken' env-var is not set.")

  private val nvaTagIdCvPartner = System.getenv("tagIdNva") ?: throw Error("The 'tagIdNva' env-var is not set")

  private val cvPartnerUrl = System.getenv("cvPartnerUrl") ?: throw Error("The 'cvPartnerUrl' env-var is not set")

  // On unless set to exactly "false": a missing or mistyped setting must never turn on writes.
  private val dryRun = System.getenv("dryRun")?.trim()?.lowercase() != "false"

  // NVA person IDs, comma separated. Empty means every user.
  private val userAllowlist = System.getenv("userAllowlist")
    ?.split(',')
    ?.map { it.trim() }
    ?.filter { it.isNotEmpty() }
    ?.toSet()
    ?: emptySet()

  // Contact email sent to NVA in the User-Agent header, as Sikt's API README asks.
  private val nvaContactEmail = System.getenv("nvaContactEmail")?.trim()?.takeIf { it.isNotEmpty() }

  fun getCVPartnerToken() = token
  fun getTagIdForNva() = nvaTagIdCvPartner
  fun getCVPartnerUrl() = cvPartnerUrl
  fun isDryRun() = dryRun
  fun getUserAllowlist() = userAllowlist
  fun getNvaContactEmail() = nvaContactEmail
}

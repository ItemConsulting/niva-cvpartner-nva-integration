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

  // NVA institution ID for NIVA (used for search filtering)
  private val nvaInstitution = System.getenv("nvaInstitution") ?: "https://api.nva.unit.no/cristin/organization/7464.0.0.0"

  fun getCVPartnerToken() = token
  fun getTagIdForNva() = nvaTagIdCvPartner
  fun getCVPartnerUrl() = cvPartnerUrl
  fun getNvaInstitution() = nvaInstitution
}

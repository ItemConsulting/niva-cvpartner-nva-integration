package no.niva.cvpartner.nva

import Env
import no.niva.cvpartner.nva.model.CVPartnerAction
import no.niva.cvpartner.nva.model.CVPartnerPublication
import no.niva.cvpartner.nva.service.CVService
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import setLogger
import java.util.logging.Logger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The test task leaves dryRun unset and points cvPartnerUrl at a closed local port. A write that
// reached CVPartner would fail and return null, so getting the dry-run result back proves no request was sent.
class DryRunTest {
  companion object {
    @BeforeAll
    @JvmStatic
    fun before() {
      setLogger(Logger.getAnonymousLogger())
    }
  }

  @Test
  fun `dry run is on when the setting is missing`() {
    assertTrue(Env.isDryRun())
  }

  @Test
  fun `writes return the dry-run result without calling CVPartner`() {
    val publication = CVPartnerPublication(articleMock(), "blog")

    assertEquals(CVService.DRY_RUN_RESULT, CVService.postPublications("user", "cv", publication))
    assertEquals(CVService.DRY_RUN_RESULT, CVService.updatePublication("user", "cv", publication))
    assertEquals(CVService.DRY_RUN_RESULT, CVService.deletePublication("user", "cv", "blog"))
  }

  @Test
  fun `planned writes count as successful, not failed`() {
    val deletes = deleteFromCVPartner("user", "cv", listOf(blogMock(), blogMock()))
    val result = CVPartnerAction("user", "cv", "nva", deletes, emptyList(), emptyList())

    assertEquals(2, result.deleteResult.numberSuccessful)
    assertEquals(0, result.deleteResult.numberFailed)
  }

  @Test
  fun `allowlist is empty when the setting is missing`() {
    assertTrue(Env.getUserAllowlist().isEmpty())
  }
}

package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.model.CVPartner.CV
import no.niva.cvpartner.nva.model.CVPartner.CustomTag
import no.niva.cvpartner.nva.model.CVPartner.User
import no.niva.cvpartner.nva.model.CVPartnerSkipped
import no.niva.cvpartner.nva.model.CVUser
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import setLogger
import java.util.logging.Logger
import kotlin.test.assertIs

// The test task points NVA_BASE_URL at a closed local port, so every NVA request fails.
// CVPartner is never called: a failure must be caught before anything is deleted, updated or created.
class SkipUserOnNvaFailureTest {
  companion object {
    @BeforeAll
    @JvmStatic
    fun before() {
      setLogger(Logger.getAnonymousLogger())
    }
  }

  @Test
  fun `user is skipped and nothing changed when NVA fails`() {
    val cv = CV(
      blogs = listOf(blogMock(), blogMock(starred = true)),
      custom_tags = listOf(CustomTag("test", mapOf("no" to "12345"))),
    )

    val result = runProgramForSingleUser(CVUser(User("user", "cv"), cv))

    assertIs<CVPartnerSkipped>(result)
  }
}

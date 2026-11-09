package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.service.CVService
import no.niva.cvpartner.nva.utils.Utils
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import setLogger
import java.util.logging.Logger
import kotlin.test.assertEquals

class ShouldBeDisabledTest {
  companion object {
    @BeforeAll
    @JvmStatic
    fun before() {
      setLogger(Logger.getAnonymousLogger())
    }
  }

  @Test
  fun `publication with title, blog with title should not be disabled`() {
    val response = CVService.shouldBeDisabled(bookMock(title = "Test"), blogMock(title = "Test"))

    assertEquals(false, response)
  }

  @Test
  fun `publication with no title, blog with default should return original value`() {
    val blog = blogMock(title = Utils.defaultTitleText(), disabled = true)

    val response = CVService.shouldBeDisabled(bookMock(title = null), blog)

    assertEquals(true, response)
  }

  @Test
  fun `publication with title, blog with default should not be disabled`() {
    val blog = blogMock(title = Utils.defaultTitleText(), disabled = true)

    val response = CVService.shouldBeDisabled(reportMock(), blog)

    assertEquals(false, response)
  }

  @Test
  fun `publication with no title and no blog should be disabled`() {
    val response = CVService.shouldBeDisabled(reportMock(title = null))

    assertEquals(true, response)
  }
}

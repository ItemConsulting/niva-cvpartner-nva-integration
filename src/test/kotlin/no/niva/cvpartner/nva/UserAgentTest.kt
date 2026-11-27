package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.service.NvaService
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class UserAgentTest {
  @Test
  fun `includes the contact email when it is set`() {
    assertEquals("niva-cvpartner-nva-integration (someone@example.org)", NvaService.userAgent("someone@example.org"))
  }

  @Test
  fun `names the app when no contact email is set`() {
    assertEquals("niva-cvpartner-nva-integration", NvaService.userAgent(null))
  }
}

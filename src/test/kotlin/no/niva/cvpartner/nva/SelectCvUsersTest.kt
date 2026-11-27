package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.model.CVPartner.CV
import no.niva.cvpartner.nva.model.CVPartner.CustomTag
import no.niva.cvpartner.nva.model.CVPartner.User
import no.niva.cvpartner.nva.model.CVUser
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

// The test task sets tagIdNva to "test", so a tag with that category ID holds the NVA person ID.
class SelectCvUsersTest {
  private val users = (1..10).map { User("user$it", "cv$it") }

  private fun cvUser(user: User) = CVUser(user, CV(emptyList(), listOf(CustomTag("test", mapOf("no" to "nva-${user.id}")))))

  @Test
  fun `stops reading CVs once every listed user is found`() {
    val read = mutableListOf<String>()
    val selected = selectCvUsers(users, setOf("nva-user2", "nva-user4")) { user ->
      read.add(user.id)
      cvUser(user)
    }

    assertEquals(listOf("user2", "user4"), selected.map { it.user.id })
    assertEquals(listOf("user1", "user2", "user3", "user4"), read)
  }

  @Test
  fun `reads every CV when a listed user is never found`() {
    val read = mutableListOf<String>()
    val selected = selectCvUsers(users, setOf("nva-user2", "nva-unknown")) { user ->
      read.add(user.id)
      cvUser(user)
    }

    assertEquals(listOf("user2"), selected.map { it.user.id })
    assertEquals(10, read.size)
  }

  @Test
  fun `keeps every user with a CV when there is no allowlist`() {
    val selected = selectCvUsers(users, emptySet()) { user -> if (user.id == "user3") null else cvUser(user) }

    assertEquals(9, selected.size)
  }
}

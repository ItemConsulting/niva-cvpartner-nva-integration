package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.model.Publication.Article
import no.niva.cvpartner.nva.model.Publication.Book
import no.niva.cvpartner.nva.model.Publication.Chapter
import no.niva.cvpartner.nva.model.Publication.Report
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import setLogger
import java.util.logging.Logger
import kotlin.test.assertEquals

class TakeTotal20PerPublicationTypeTest {
  companion object {
    @BeforeAll
    @JvmStatic
    fun before() {
      setLogger(Logger.getAnonymousLogger())
    }
  }

  @Test
  fun `No starred, none removed`() {
    val all = (1..20).flatMap { listOf(articleMock(), bookMock(), chapterMock(), reportMock()) }

    val result = takeTotal20PerPublicationType(all, listOf())

    assertEquals(all.size, result.size)
  }

  @Test
  fun `Take only 20 per type`() {
    val all = (1..40).flatMap { listOf(articleMock(), bookMock(), chapterMock(), reportMock()) }

    val result = takeTotal20PerPublicationType(all, listOf())

    assertEquals(80, result.size)
    assertEquals(20, result.count { it is Article })
    assertEquals(20, result.count { it is Book })
    assertEquals(20, result.count { it is Chapter })
    assertEquals(20, result.count { it is Report })
  }

  @Test
  fun `When starred exists, remove that many from normals`() {
    val starred = (1..3).map { articleMock() }
    val normal = (1..20).map { articleMock() }

    val result = takeTotal20PerPublicationType(starred + normal, starred)

    assertEquals(17, result.size)
  }

  @Test
  fun `Starred included in allPublications - remove starred and from the correct type`() {
    val starredBook = listOf(bookMock())
    val all = (1..20).map { articleMock() } + (1..20).map { bookMock() } + starredBook

    val result = takeTotal20PerPublicationType(all, starredBook)

    assertEquals(19, result.count { it is Book })
    assertEquals(20, result.count { it is Article })
  }
}

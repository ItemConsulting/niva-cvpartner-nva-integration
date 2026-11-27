package no.niva.cvpartner.nva

import com.fasterxml.jackson.module.kotlin.readValue
import no.niva.cvpartner.nva.model.Nva.NvaResult
import no.niva.cvpartner.nva.model.Publication.Article
import no.niva.cvpartner.nva.model.Publication.Book
import no.niva.cvpartner.nva.model.Publication.Chapter
import no.niva.cvpartner.nva.model.Publication.Report
import no.niva.cvpartner.nva.service.NvaService
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import setLogger
import java.util.logging.Logger
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// The JSON below is trimmed from real NVA search hits (November 2026).
class NvaConversionTest {
  companion object {
    @BeforeAll
    @JvmStatic
    fun before() {
      setLogger(Logger.getAnonymousLogger())
    }
  }

  private fun convert(json: String) = NvaService.convertToPublication(NvaService.mapper.readValue<NvaResult>(json))

  private fun contributor(name: String, sequence: Int, role: String? = "Creator") = """
    {"identity": {"name": "$name"}, ${role?.let { "\"role\": {\"type\": \"$it\"}," } ?: ""} "sequence": "$sequence"}
  """

  @Test
  fun `uses the full contributor list in sequence order, not the 10-person preview`() {
    val names = (1..12).map { "Person$it Author$it" }
    val contributors = names.withIndex().reversed().joinToString(",") { (i, name) -> contributor(name, i + 1) }
    val preview = names.take(10).withIndex().joinToString(",") { (i, name) -> contributor(name, i + 1) }

    val article = convert(
      """
      {"identifier": "a1", "entityDescription": {
        "mainTitle": "Title", "publicationDate": {"year": "2024"},
        "contributors": [$contributors], "contributorsPreview": [$preview],
        "reference": {"publicationInstance": {"type": "AcademicArticle"}, "publicationContext": {"name": "Journal"}}
      }}
      """,
    )

    assertIs<Article>(article)
    assertEquals(names.map { it.split(" ").last() }, article.contributors.map { it.lastName })
  }

  @Test
  fun `falls back to the preview when the full list is missing`() {
    val article = convert(
      """
      {"identifier": "a2", "entityDescription": {
        "mainTitle": "Title", "publicationDate": {"year": "2024"},
        "contributorsPreview": [${contributor("Ola Nordmann", 2)}, ${contributor("Kari Nordkvinne", 1)}],
        "reference": {"publicationInstance": {"type": "AcademicArticle"}}
      }}
      """,
    )

    assertEquals(listOf("Nordkvinne", "Nordmann"), article!!.contributors.map { it.lastName })
  }

  @Test
  fun `AcademicCommentary is converted to a book`() {
    val book = convert(
      """
      {"identifier": "b1", "entityDescription": {
        "mainTitle": "Edited book", "publicationDate": {"year": "2020"},
        "contributors": [${contributor("Ola Nordmann", 1, "Editor")}],
        "reference": {"publicationInstance": {"type": "AcademicCommentary"}, "publicationContext": {"publisher": {"name": "Routledge"}}}
      }}
      """,
    )

    assertIs<Book>(book)
    assertEquals("Nordmann, O. (Ed.). (2020). Edited book. Routledge.", book.toString())
  }

  @Test
  fun `BookAnthology is not synced`() {
    val book = convert(
      """
      {"identifier": "b2", "entityDescription": {
        "mainTitle": "Edited book", "publicationDate": {"year": "2020"},
        "reference": {"publicationInstance": {"type": "BookAnthology"}}
      }}
      """,
    )

    assertEquals(null, book)
  }

  @Test
  fun `chapter in an anthology lists the book's people as editors`() {
    val chapter = convert(
      """
      {"identifier": "c1", "entityDescription": {
        "mainTitle": "Chapter title", "publicationDate": {"year": "2016"},
        "contributors": [${contributor("Kari Nordkvinne", 1)}],
        "reference": {
          "publicationInstance": {"type": "AcademicChapter", "pages": {"begin": "10", "end": "20"}},
          "publicationContext": {"type": "Anthology", "entityDescription": {
            "mainTitle": "Book title",
            "contributors": [{"identity": {"name": "Anne B. Nordmann"}}, {"identity": {"name": "Ola Nordmann"}}],
            "reference": {
              "publicationInstance": {"type": "BookAnthology"},
              "publicationContext": {"publisher": {"name": "Routledge"}}
            }
          }}
        }
      }}
      """,
    )

    assertIs<Chapter>(chapter)
    assertEquals(
      "Nordkvinne, K. (2016). Chapter title. In A. B. Nordmann & O. Nordmann (Eds.), Book title (pp. 10-20). Routledge.",
      chapter.toString(),
    )
  }

  @Test
  fun `chapter in a monograph keeps the book's people as authors`() {
    val chapter = convert(
      """
      {"identifier": "c2", "entityDescription": {
        "mainTitle": "Chapter title", "publicationDate": {"year": "2016"},
        "contributors": [${contributor("Kari Nordkvinne", 1)}],
        "reference": {
          "publicationInstance": {"type": "AcademicChapter"},
          "publicationContext": {"type": "Anthology", "entityDescription": {
            "mainTitle": "Book title",
            "contributors": [{"identity": {"name": "Ola Nordmann"}}],
            "reference": {"publicationInstance": {"type": "NonFictionMonograph"}}
          }}
        }
      }}
      """,
    )

    assertIs<Chapter>(chapter)
    assertTrue(chapter.bookEditors.isEmpty())
    assertEquals(listOf("Nordmann"), chapter.bookAuthors.map { it.lastName })
  }

  @Test
  fun `report with several handles prints only NIVA's`() {
    val report = convert(
      """
      {"identifier": "r1", "id": "https://api.nva.unit.no/publication/r1",
       "additionalIdentifiers": [
         {"sourceName": "brage@nmbu", "type": "HandleIdentifier", "value": "https://hdl.handle.net/11250/1"},
         {"sourceName": "brage@niva", "type": "HandleIdentifier", "value": "https://hdl.handle.net/11250/2"}
       ],
       "entityDescription": {
        "mainTitle": "Report title", "publicationDate": {"year": "2023"},
        "contributors": [${contributor("Kari Nordkvinne", 1)}],
        "reference": {"publicationInstance": {"type": "ReportResearch"}}
      }}
      """,
    )

    assertIs<Report>(report)
    assertEquals(listOf("https://hdl.handle.net/11250/2"), report.urls)
  }

  @Test
  fun `report with handles from other archives prints the first`() {
    val report = convert(
      """
      {"identifier": "r2", "additionalIdentifiers": [
         {"sourceName": "brage@uio", "type": "HandleIdentifier", "value": "https://hdl.handle.net/10852/1"},
         {"sourceName": "nva@sikt", "type": "HandleIdentifier", "value": "https://hdl.handle.net/11250/3"}
       ],
       "entityDescription": {"mainTitle": "Report title", "reference": {"publicationInstance": {"type": "ReportResearch"}}}}
      """,
    )

    assertEquals(listOf("https://hdl.handle.net/10852/1"), (report as Report).urls)
  }
}

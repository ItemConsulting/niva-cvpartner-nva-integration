package no.niva.cvpartner.nva

import no.niva.cvpartner.nva.model.CVPartner.Blog
import no.niva.cvpartner.nva.model.Nva.Person
import no.niva.cvpartner.nva.model.Nva.PersonRole
import no.niva.cvpartner.nva.model.Publication.Article
import no.niva.cvpartner.nva.model.Publication.Book
import no.niva.cvpartner.nva.model.Publication.CategoryType
import no.niva.cvpartner.nva.model.Publication.Chapter
import no.niva.cvpartner.nva.model.Publication.Report
import java.time.LocalDateTime
import java.util.UUID

fun randomId() = UUID.randomUUID().toString()

fun personMock(index: Int = 1, role: PersonRole? = PersonRole.AUTHOR) = Person("First$index", "Last$index", role)

fun articleMock(title: String? = "Article title", id: String = randomId()) = Article(
  category = CategoryType.ACADEMIC_ARTICLE,
  id = id,
  title = title,
  contributors = listOf(personMock()),
  publishYear = "2024",
  publisher = "Journal",
  created = LocalDateTime.now(),
  articleNumber = null,
  volume = "1",
  doi = null,
  issue = "2",
  pagesFrom = "3",
  pagesTo = "4",
  pagesCount = null,
)

fun bookMock(title: String? = "Book title", id: String = randomId()) = Book(
  category = CategoryType.ACADEMIC_MONOGRAPH,
  id = id,
  title = title,
  contributors = listOf(personMock()),
  publishYear = "2024",
  publisher = "Publisher",
  created = LocalDateTime.now(),
  doi = null,
)

fun chapterMock(title: String? = "Chapter title", id: String = randomId()) = Chapter(
  category = CategoryType.ACADEMIC_CHAPTER,
  id = id,
  title = title,
  contributors = listOf(personMock()),
  publishYear = "2024",
  publisher = "Publisher",
  created = LocalDateTime.now(),
  bookEditors = listOf(personMock(2, PersonRole.EDITOR)),
  bookAuthors = emptyList(),
  titleBook = "Book title",
  pagesFrom = "1",
  pagesTo = "2",
  doi = null,
)

fun reportMock(title: String? = "Report title", id: String = randomId()) = Report(
  category = CategoryType.REPORT_RESEARCH,
  id = id,
  title = title,
  contributors = listOf(personMock()),
  publishYear = "2024",
  publisher = "NIVA",
  created = LocalDateTime.now(),
  series = "NIVA-rapport",
  reportNumber = "1",
  urls = null,
)

fun blogMock(
  title: String = "Title",
  externalId: String? = randomId(),
  starred: Boolean = false,
  disabled: Boolean = false,
) = Blog(
  _id = randomId(),
  external_unique_id = externalId,
  long_description = mapOf("no" to "Description"),
  name = mapOf("no" to "Artikkel: $title"),
  order = 1,
  starred = starred,
  disabled = disabled,
)

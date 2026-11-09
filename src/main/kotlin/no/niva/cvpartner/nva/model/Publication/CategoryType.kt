package no.niva.cvpartner.nva.model.Publication

/**
 * The publication types to sync, matching the Cristin categories the old integration used.
 * Checked on 9 Nov 2026 by looking up NIVA's Cristin results in NVA by Cristin ID: each category
 * became exactly one NVA type, with the same count at NIVA.
 */
enum class CategoryType(val nvaTypes: List<String>) {
  ACADEMIC_ARTICLE(listOf("AcademicArticle")), // Cristin ARTICLE
  ACADEMIC_LITERATURE_REVIEW(listOf("AcademicLiteratureReview")), // Cristin ACADEMICREVIEW
  ANTHOLOGY(listOf("BookAnthology")), // Cristin ANTHOLOGYACA
  ACADEMIC_MONOGRAPH(listOf("AcademicMonograph")), // Cristin MONOGRAPHACA
  NON_FICTION_MONOGRAPH(listOf("NonFictionMonograph")), // Cristin NONFICTIONBOOK
  ACADEMIC_CHAPTER(listOf("AcademicChapter")), // Cristin CHAPTERACADEMIC
  NON_FICTION_CHAPTER(listOf("NonFictionChapter")), // Cristin CHAPTER
  REPORT_RESEARCH(listOf("ReportResearch")), // Cristin REPORT
}

private val NVA_TYPE_MAP = mapOf(
  "AcademicArticle" to CategoryType.ACADEMIC_ARTICLE,
  "AcademicLiteratureReview" to CategoryType.ACADEMIC_LITERATURE_REVIEW,
  "BookAnthology" to CategoryType.ANTHOLOGY,
  "AcademicMonograph" to CategoryType.ACADEMIC_MONOGRAPH,
  "NonFictionMonograph" to CategoryType.NON_FICTION_MONOGRAPH,
  "AcademicChapter" to CategoryType.ACADEMIC_CHAPTER,
  "NonFictionChapter" to CategoryType.NON_FICTION_CHAPTER,
  "ReportResearch" to CategoryType.REPORT_RESEARCH,
)

fun getCategoryTypeOrNull(nvaType: String?): CategoryType? = nvaType?.let { NVA_TYPE_MAP[it] }

fun isArticleType(category: CategoryType) = category == CategoryType.ACADEMIC_ARTICLE || category == CategoryType.ACADEMIC_LITERATURE_REVIEW

fun isBookType(category: CategoryType) = category in listOf(
  CategoryType.ANTHOLOGY,
  CategoryType.ACADEMIC_MONOGRAPH,
  CategoryType.NON_FICTION_MONOGRAPH,
)

fun isChapterType(category: CategoryType) = category in listOf(
  CategoryType.ACADEMIC_CHAPTER,
  CategoryType.NON_FICTION_CHAPTER,
)

fun isReportType(category: CategoryType) = category == CategoryType.REPORT_RESEARCH

/**
 * Get all NVA instance type names for search filtering, grouped by publication kind.
 * Each group corresponds to one "type" in CVPartner (Article, Book, Chapter, Report).
 */
fun getPublicationTypeGroups(): Map<String, List<String>> = mapOf(
  "article" to listOf("AcademicArticle", "AcademicLiteratureReview"),
  "book" to listOf("AcademicMonograph", "NonFictionMonograph", "BookAnthology"),
  "chapter" to listOf("AcademicChapter", "NonFictionChapter"),
  "report" to listOf("ReportResearch"),
)

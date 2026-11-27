package no.niva.cvpartner.nva.model.Publication

/**
 * The publication types to sync, matching the Cristin categories the old integration used.
 * Checked on 9 Nov 2026 by looking up NIVA's Cristin results in NVA by Cristin ID: each category
 * became exactly one NVA type, with the same count at NIVA. On 11 Nov 2026 NIVA dropped
 * `NonFictionMonograph` (Cristin NONFICTIONBOOK) and `NonFictionChapter` (Cristin CHAPTER).
 * On 12 Nov 2026 NIVA asked for the scientific (publication point) types plus research reports:
 * `AcademicCommentary` was added and `BookAnthology` (Cristin ANTHOLOGYACA) dropped.
 */
enum class CategoryType(val nvaTypes: List<String>) {
  ACADEMIC_ARTICLE(listOf("AcademicArticle")), // Cristin ARTICLE
  ACADEMIC_LITERATURE_REVIEW(listOf("AcademicLiteratureReview")), // Cristin ACADEMICREVIEW
  ACADEMIC_MONOGRAPH(listOf("AcademicMonograph")), // Cristin MONOGRAPHACA
  ACADEMIC_COMMENTARY(listOf("AcademicCommentary")), // vitenskapelig kommentarutgave
  ACADEMIC_CHAPTER(listOf("AcademicChapter")), // Cristin CHAPTERACADEMIC
  REPORT_RESEARCH(listOf("ReportResearch")), // Cristin REPORT
}

private val NVA_TYPE_MAP = mapOf(
  "AcademicArticle" to CategoryType.ACADEMIC_ARTICLE,
  "AcademicLiteratureReview" to CategoryType.ACADEMIC_LITERATURE_REVIEW,
  "AcademicMonograph" to CategoryType.ACADEMIC_MONOGRAPH,
  "AcademicCommentary" to CategoryType.ACADEMIC_COMMENTARY,
  "AcademicChapter" to CategoryType.ACADEMIC_CHAPTER,
  "ReportResearch" to CategoryType.REPORT_RESEARCH,
)

fun getCategoryTypeOrNull(nvaType: String?): CategoryType? = nvaType?.let { NVA_TYPE_MAP[it] }

fun isArticleType(category: CategoryType) = category == CategoryType.ACADEMIC_ARTICLE || category == CategoryType.ACADEMIC_LITERATURE_REVIEW

fun isBookType(category: CategoryType) = category in listOf(
  CategoryType.ACADEMIC_MONOGRAPH,
  CategoryType.ACADEMIC_COMMENTARY,
)

fun isChapterType(category: CategoryType) = category == CategoryType.ACADEMIC_CHAPTER

fun isReportType(category: CategoryType) = category == CategoryType.REPORT_RESEARCH

/**
 * Get all NVA instance type names for search filtering, grouped by publication kind.
 * Each group corresponds to one "type" in CVPartner (Article, Book, Chapter, Report).
 */
fun getPublicationTypeGroups(): Map<String, List<String>> = mapOf(
  "article" to listOf("AcademicArticle", "AcademicLiteratureReview"),
  "book" to listOf("AcademicMonograph", "AcademicCommentary"),
  "chapter" to listOf("AcademicChapter"),
  "report" to listOf("ReportResearch"),
)

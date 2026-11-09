package no.niva.cvpartner.nva.model.Publication

enum class CategoryType(val nvaTypes: List<String>) {
  ACADEMIC_ARTICLE(listOf("AcademicArticle")),
  ACADEMIC_LITERATURE_REVIEW(listOf("AcademicLiteratureReview")),
  ANTHOLOGY(listOf("Anthology")),
  ACADEMIC_MONOGRAPH(listOf("AcademicMonograph")),
  NON_FICTION_MONOGRAPH(listOf("NonFictionMonograph")),
  POPULAR_SCIENCE_MONOGRAPH(listOf("PopularScienceMonograph")),
  ACADEMIC_CHAPTER(listOf("AcademicChapter")),
  NON_FICTION_CHAPTER(listOf("NonFictionChapter")),
  POPULAR_SCIENCE_CHAPTER(listOf("PopularScienceChapter")),
  REPORT_RESEARCH(listOf("ReportResearch")),
  REPORT_POLICY(listOf("ReportPolicy")),
  REPORT_WORKING_PAPER(listOf("ReportWorkingPaper")),
}

private val NVA_TYPE_MAP = mapOf(
  "AcademicArticle" to CategoryType.ACADEMIC_ARTICLE,
  "AcademicLiteratureReview" to CategoryType.ACADEMIC_LITERATURE_REVIEW,
  "Anthology" to CategoryType.ANTHOLOGY,
  "AcademicMonograph" to CategoryType.ACADEMIC_MONOGRAPH,
  "NonFictionMonograph" to CategoryType.NON_FICTION_MONOGRAPH,
  "PopularScienceMonograph" to CategoryType.POPULAR_SCIENCE_MONOGRAPH,
  "AcademicChapter" to CategoryType.ACADEMIC_CHAPTER,
  "NonFictionChapter" to CategoryType.NON_FICTION_CHAPTER,
  "PopularScienceChapter" to CategoryType.POPULAR_SCIENCE_CHAPTER,
  "ReportResearch" to CategoryType.REPORT_RESEARCH,
  "ReportPolicy" to CategoryType.REPORT_POLICY,
  "ReportWorkingPaper" to CategoryType.REPORT_WORKING_PAPER,
)

fun getCategoryTypeOrNull(nvaType: String?): CategoryType? = nvaType?.let { NVA_TYPE_MAP[it] }

fun isArticleType(category: CategoryType) = category == CategoryType.ACADEMIC_ARTICLE || category == CategoryType.ACADEMIC_LITERATURE_REVIEW

fun isBookType(category: CategoryType) = category in listOf(
  CategoryType.ANTHOLOGY,
  CategoryType.ACADEMIC_MONOGRAPH,
  CategoryType.NON_FICTION_MONOGRAPH,
  CategoryType.POPULAR_SCIENCE_MONOGRAPH,
)

fun isChapterType(category: CategoryType) = category in listOf(
  CategoryType.ACADEMIC_CHAPTER,
  CategoryType.NON_FICTION_CHAPTER,
  CategoryType.POPULAR_SCIENCE_CHAPTER,
)

fun isReportType(category: CategoryType) = category in listOf(
  CategoryType.REPORT_RESEARCH,
  CategoryType.REPORT_POLICY,
  CategoryType.REPORT_WORKING_PAPER,
)

/**
 * Get all NVA instance type names for search filtering, grouped by publication kind.
 * Each group corresponds to one "type" in CVPartner (Article, Book, Chapter, Report).
 */
fun getPublicationTypeGroups(): Map<String, List<String>> = mapOf(
  "article" to listOf("AcademicArticle", "AcademicLiteratureReview"),
  "book" to listOf("AcademicMonograph", "NonFictionMonograph", "PopularScienceMonograph", "Anthology"),
  "chapter" to listOf("AcademicChapter", "NonFictionChapter", "PopularScienceChapter"),
  "report" to listOf("ReportResearch", "ReportPolicy", "ReportWorkingPaper"),
)

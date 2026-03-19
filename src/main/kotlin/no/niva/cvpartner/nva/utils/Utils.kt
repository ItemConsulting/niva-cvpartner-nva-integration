package no.niva.cvpartner.nva.utils

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object Utils {

  fun trimString(text: String): String = text.trimIndent().replace(Regex("[\\n\\r]"), " ")

  fun defaultTitleText() = "Title is missing. Please enter title manually!"

  fun parseDate(dateString: String?): LocalDateTime? {
    if (dateString == null) return null
    return try {
      LocalDateTime.parse(dateString, DateTimeFormatter.ISO_DATE_TIME)
    } catch (e: DateTimeParseException) {
      try {
        LocalDateTime.parse(dateString.take(19), DateTimeFormatter.ISO_LOCAL_DATE_TIME)
      } catch (e2: DateTimeParseException) {
        null
      }
    }
  }
}

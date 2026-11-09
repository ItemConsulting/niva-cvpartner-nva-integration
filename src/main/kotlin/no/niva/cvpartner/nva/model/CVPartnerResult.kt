package no.niva.cvpartner.nva.model

sealed class CVPartnerResult {
  abstract val userId: String
  abstract val cvId: String
}

data class CVPartnerAction(
  override val userId: String,
  override val cvId: String,
  val nvaId: String,
  val deleteResult: RequestResult,
  val updateResult: RequestResult,
  val createResult: RequestResult,
) : CVPartnerResult() {
  constructor(
    userId: String,
    cvId: String,
    nvaId: String,
    deleteResult: List<String?>,
    updateResult: List<String?>,
    createResult: List<String?>,
  ) : this (
    userId,
    cvId,
    nvaId,
    RequestResult(deleteResult.filterNotNull().size, deleteResult.filter { it == null }.size),
    RequestResult(updateResult.filterNotNull().size, updateResult.filter { it == null }.size),
    RequestResult(createResult.filterNotNull().size, createResult.filter { it == null }.size),
  )
}

data class CVPartnerNoAction(override val userId: String, override val cvId: String) : CVPartnerResult()

data class CVPartnerSkipped(
  override val userId: String,
  override val cvId: String,
  val nvaId: String,
  val reason: String,
) : CVPartnerResult()

data class RequestResult(val numberSuccessful: Int, val numberFailed: Int)

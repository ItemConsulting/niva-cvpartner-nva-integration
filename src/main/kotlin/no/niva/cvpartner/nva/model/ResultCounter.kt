package no.niva.cvpartner.nva.model

data class ResultCounter(
  val delete: Int,
  val deleteFail: Int,
  val update: Int,
  val updateFail: Int,
  val created: Int,
  val createdFail: Int,
  val skippedUsers: Int = 0,
) {
  fun addFromCvPartnerAction(cvPartner: CVPartnerResult): ResultCounter = when (cvPartner) {
    is CVPartnerAction -> ResultCounter(
      delete + cvPartner.deleteResult.numberSuccessful,
      deleteFail + cvPartner.deleteResult.numberFailed,
      update + cvPartner.updateResult.numberSuccessful,
      updateFail + cvPartner.updateResult.numberFailed,
      created + cvPartner.createResult.numberSuccessful,
      createdFail + cvPartner.createResult.numberFailed,
      skippedUsers,
    )
    is CVPartnerNoAction -> this
    is CVPartnerSkipped -> copy(skippedUsers = skippedUsers + 1)
  }
}

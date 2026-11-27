package no.niva.cvpartner.nva

import Env
import com.microsoft.azure.functions.ExecutionContext
import com.microsoft.azure.functions.annotation.FunctionName
import com.microsoft.azure.functions.annotation.TimerTrigger
import getLogger
import no.niva.cvpartner.nva.model.CVPartner.User
import no.niva.cvpartner.nva.model.CVPartnerAction
import no.niva.cvpartner.nva.model.CVPartnerNoAction
import no.niva.cvpartner.nva.model.CVPartnerSkipped
import no.niva.cvpartner.nva.model.ResultCounter
import no.niva.cvpartner.nva.service.CVService
import setLogger
import java.util.logging.Logger

@FunctionName("NvaCVPartner")
fun function(@TimerTrigger(name = "NvaCVPartnerTimer", schedule = "0 0 1 * * *") timer: String, context: ExecutionContext) {
  val startTime = System.currentTimeMillis()
  val logger = context.logger ?: Logger.getAnonymousLogger()
  setLogger(logger)
  val allUsers = getAllUsers()
  val userSize = allUsers.size
  logger.info { "Total users $userSize" }

  runFunction(allUsers)

  val endTime = System.currentTimeMillis()
  logger.info { "The program took: ${(endTime - startTime) / 1000} sec" }
}

fun runFunction(users: List<User> = listOf()) {
  val logger = getLogger()

  logger.info { "Application started" }
  if (Env.isDryRun()) {
    logger.info { "DRY RUN: nothing is written to CVPartner. The counts below are planned changes, set dryRun=false to write." }
  }
  val result = runProgram(users)

  logger.info { "Program finished" }
  result.forEach {
    when (it) {
      is CVPartnerNoAction -> logger.warning {
        """
        Result for userId: ${it.userId}, cvId: ${it.cvId}:

        No NVA person ID found.

        No action taken.

        """.trimIndent()
      }
      is CVPartnerAction -> logger.info {
        """
        Result for userId: ${it.userId}, cvId: ${it.cvId}, nvaId: ${it.nvaId}:

        Delete:
          Successfully deleted: ${it.deleteResult.numberSuccessful} from CVPartner
          Failed to delete: ${it.deleteResult.numberFailed} from CVPartner

        Update:
          Successfully updated: ${it.updateResult.numberSuccessful} in CVPartner
          Failed to update: ${it.updateResult.numberFailed} in CVPartner

        Create:
          Successfully created: ${it.createResult.numberSuccessful} in CVPartner
          Failed to create: ${it.createResult.numberFailed} in CVPartner

        """.trimIndent()
      }
      is CVPartnerSkipped -> logger.severe {
        "Result for userId: ${it.userId}, cvId: ${it.cvId}, nvaId: ${it.nvaId}: skipped, nothing changed. ${it.reason}"
      }
    }
  }

  val validResult = result.fold(
    ResultCounter(0, 0, 0, 0, 0, 0),
  ) { counter, cvPartner -> counter.addFromCvPartnerAction(cvPartner) }

  if (validResult.createdFail > 0) {
    logger.severe { "Failed creating ${validResult.createdFail} publication in this run!" }
  }
  if (validResult.updateFail > 0) {
    logger.severe { "Failed update ${validResult.updateFail} publication in this run!" }
  }
  if (validResult.deleteFail > 0) {
    logger.severe { "Failed delete ${validResult.deleteFail} publication in this run!" }
  }
  if (validResult.skippedUsers > 0) {
    logger.severe { "Skipped ${validResult.skippedUsers} users in this run because NVA failed!" }
  }

  logger.info {
    """
      Total result:

      Number publication deleted: ${validResult.delete}
      Number publication deleted that Failed: ${validResult.deleteFail}

      Number publication updated: ${validResult.update}
      Number publication updated that Failed: ${validResult.updateFail}

      Number publication created: ${validResult.created}
      Number publication created that Failed: ${validResult.createdFail}

    """.trimIndent()
  }
}

tailrec fun getAllUsers(offset: Int = 0, result: List<User> = emptyList()): List<User> {
  val users = CVService.getUsers(offset)
  if (users.isEmpty()) return result
  val fullResult = result + users

  return getAllUsers(offset + 100, fullResult)
}

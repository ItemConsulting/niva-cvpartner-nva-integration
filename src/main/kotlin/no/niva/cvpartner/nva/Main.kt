package no.niva.cvpartner.nva

import setLogger
import java.util.logging.Logger

/**
 * Local entry point for testing without Azure Functions runtime.
 * Simulates what the Azure timer trigger does.
 */
fun main() {
  val logger = Logger.getLogger("LocalMain")
  setLogger(logger)

  val startTime = System.currentTimeMillis()
  logger.info("Starting local run...")

  val allUsers = getAllUsers()
  logger.info("Total users: ${allUsers.size}")

  runFunction(allUsers)

  val endTime = System.currentTimeMillis()
  logger.info("Done in ${(endTime - startTime) / 1000} sec")
}

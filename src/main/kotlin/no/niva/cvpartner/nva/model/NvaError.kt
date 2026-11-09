package no.niva.cvpartner.nva.model

import com.github.kittinunf.fuel.core.FuelError

data class NvaError(val error: FuelError?, val customMessage: String = "") : Exception(customMessage, error)

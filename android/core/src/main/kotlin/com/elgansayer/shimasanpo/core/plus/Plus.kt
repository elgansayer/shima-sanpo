package com.elgansayer.shimasanpo.core.plus

import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import com.elgansayer.shimasanpo.core.providers.UrlConnectionTransport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.IOException

/** How much of this month's allowance is used, in characters. */
data class PlusAllowance(val textUsed: Long, val textLimit: Long, val speechUsed: Long, val speechLimit: Long) {
    companion object {
        /** Whole percent, never 100 while something is left; null when the server does not offer this kind. */
        fun percent(used: Long, limit: Long): Int? = if (limit <= 0) null else if (used >= limit) 100 else (used * 100 / limit).toInt()
    }
}

/** Shima Sanpo Plus, the subscription server (`server/` in the repository), as the app sees it. */
object Plus {
    private val PERIOD = Regex("^P(\\d+)([DWMY])$")
    private val UNITS = mapOf("D" to "day", "W" to "week", "M" to "month", "Y" to "year")

    /** Google Play's billing period in words: `P1M` is "month", `P3M` is "3 months". */
    fun period(iso: String): String = length(iso).removePrefix("1 ")

    /** The same with its number: `P1W` is "1 week". */
    fun length(iso: String): String {
        val (count, unit) = PERIOD.find(iso)?.destructured ?: return iso
        return "$count ${UNITS.getValue(unit)}${if (count == "1") "" else "s"}"
    }

    /** What the server's refusals mean for a subscriber; null for a status that every service uses alike. */
    fun refusal(status: Int): String? = when (status) {
        401 -> "Your ${AiService.PLUS.label} subscription could not be confirmed. Open it in the AI helper settings and tap Check again."
        402 -> "You have used this month's ${AiService.PLUS.label} allowance. It starts again next month. The phone's own translator and voice still work."
        // The answer was lost after the service had worked on it, so asking again by itself would use more of the allowance.
        504 -> "${AiService.PLUS.label} did not get a complete answer. Please try again."
        else -> null
    }

    /** Asks the server how much of this month's allowance is used. */
    suspend fun allowance(url: String, token: String, transport: HttpTransport = UrlConnectionTransport(maxResponseBytes = 64 * 1024)): PlusAllowance {
        val response = try {
            transport.execute(HttpRequest("GET", "$url/v1/allowance", mapOf("Authorization" to "Bearer $token"), timeoutMs = 20_000))
        } catch (_: IOException) {
            throw AiFailure("Could not connect to ${AiService.PLUS.label}. Check your internet connection, then try again.", AiFailure.Kind.PROVIDER, true)
        }
        if (response.status != 200) throw AiFailure(refusal(response.status) ?: "${AiService.PLUS.label} is having problems (error ${response.status}). Please try again later.")
        return try {
            val reply = Json.parseToJsonElement(response.body.decodeToString()).jsonObject
            fun count(part: String, kind: String) = (reply.getValue(part) as JsonObject).getValue(kind).jsonPrimitive.long
            PlusAllowance(count("used", "text"), count("limit", "text"), count("used", "speech"), count("limit", "speech"))
        } catch (_: RuntimeException) {
            throw AiFailure("${AiService.PLUS.label} sent an answer this app could not read. Please try again later.")
        }
    }
}
